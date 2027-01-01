package core.bots;

import core.*;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

public class BotV21 implements DepthReportingBot {

    private final int maxSearchDepth;
    private final int OPENING_LIMIT = 8;
    private final TranspositionTableZobristKey tt = new TranspositionTableZobristKey();
    private final Random rng = new Random();
    private final int MAX_DEPTH = 128;
    private Move[][] killerMovesCache = new Move[MAX_DEPTH][2]; // store 2 quiet too-good moves for each depth from 1 to 64
    private final List<Move>[] moveBuffers = new ArrayList[MAX_DEPTH];
    private final int[][] scoreBuffers = new int[MAX_DEPTH][256];

    private long deadlineNanos;
    private boolean timeUp = false;
    private long nodes;

    private int depthsSum = 0;
    private int numOfSearches = 0;

    private double currEval = 0;

    private EvalListener evalListener;

    @Override
    public void setEvalListener(EvalListener evalListener) {this.evalListener = evalListener;}

    public BotV21(int depth) {
        this.maxSearchDepth = depth;
        for (int i = 0; i < MAX_DEPTH; i++) {
            moveBuffers[i] = new ArrayList<>(128);
        }
        clearKillerMovesCache();
    }

    @Override
    public String getName() {
        return "BotV21_BishopPairAndDoubledPawns(d=" + maxSearchDepth + ")";
    }

    public double getAverageDepthReport() {
        return numOfSearches == 0 ? 0.0 : (double) depthsSum / numOfSearches;
    }
    public boolean hasDepthReport() {
        return numOfSearches > 0;
    }
    public int getDepthsSum() {
        return depthsSum;
    }
    public int getNumOfSearches() {
        return numOfSearches;
    }

    public static long calcMoveTimeThinking(long remainingNanos, long incrementNanos, int ply) {
        final long MS = 1_000_000L;
        final long SEC = 1_000_000_000L;

        final long SAFETY_BUFFER = 50 * MS;
        final long MIN_BUDGET = 20 * MS;
        final long MAX_BUDGET = 45 * SEC;

        long usableRemaining = Math.max(0L, remainingNanos - SAFETY_BUFFER);
        if (usableRemaining <= MIN_BUDGET) {
            return usableRemaining;
        }

        int movesToGo = Math.max(15, 30 - (ply / 6));
        long baseBudget = usableRemaining / movesToGo;

        double timeFactor = Math.min(1.0, (double) usableRemaining / (120.0 * SEC));
        double incWeight = 0.85 - 0.25 * timeFactor;
        long incBonus = (long) (incrementNanos * incWeight);

        long budget = baseBudget + incBonus;

        if (usableRemaining < 2 * SEC) {
            budget = Math.min(budget, Math.max(200 * MS, incBonus));
        } else if (usableRemaining < 5 * SEC) {
            budget = Math.min(budget, Math.max(500 * MS, incBonus));
        }

        long hardCap = Math.min(MAX_BUDGET, usableRemaining / 2);
        budget = Math.min(budget, hardCap);

        return Math.max(MIN_BUDGET, budget);
    }

    private boolean isTimeUp() {
        if (timeUp) return true;
        if ((++nodes & 2047) == 0 && System.nanoTime() >= deadlineNanos) {
            timeUp = true;
        }
        return timeUp;
    }

    @Override
    public Move chooseMove(BoardState boardState) {
        long startNanos = System.nanoTime();
        long timeToThink = calcMoveTimeThinking(
                boardState.isWhiteTurn() ? boardState.getWhiteNanos() : boardState.getBlackNanos(),
                boardState.isWhiteTurn() ? boardState.getWhiteIncrementNanos() : boardState.getBlackIncrementNanos(),
                boardState.getMoveHistory().size()
        );
        deadlineNanos = startNanos + timeToThink;
        timeUp = false;
        nodes = 0;

        List<Move> legalMoves = boardState.getLegalMoves();
        if (legalMoves.isEmpty()) {
            throw new RuntimeException("Bot " + getName() + " does not have any moves to play");
        }
        if (legalMoves.size() == 1)
            return legalMoves.getFirst();

        clearKillerMovesCache();

        List<Move> moveHistory = boardState.getMoveHistory();
        if (moveHistory.size() <= OPENING_LIMIT) {
            Move bookMove = OpeningBook.getBookMove(moveHistory, boardState, rng);
            if (bookMove != null) {
                return bookMove;
            }
        }

        long rootKey = boardState.getCurrentPositionKey();
        Move bestMove = legalMoves.getFirst();
        Move lastMove = moveHistory.isEmpty() ? null : moveHistory.getLast();

        int completedDepth = 0;
        for (int IDdepth = 1; IDdepth <= maxSearchDepth; ++IDdepth) {

            if (IDdepth > 1 && (System.nanoTime() - startNanos) >= 0.6 * timeToThink) {
                break;
            }

            TranspositionTableZobristKey.Entry rootEntry = tt.get(rootKey);
            Move bestMovePrevIteration = (rootEntry != null) ? rootEntry.bestMove : null;

            PieceType[] board = boardState.getBoardNoCopy();
            orderMoves(legalMoves, board, bestMovePrevIteration, 0, lastMove);

            Move bestMoveID = legalMoves.getFirst();
            double bestEvalID = Double.NEGATIVE_INFINITY;
            double alpha = Double.NEGATIVE_INFINITY;
            double beta = Double.POSITIVE_INFINITY;

            for (Move move : legalMoves) {
                boardState.simulateMove(move);
                double currEval = -negamax(IDdepth - 1, boardState, -beta, -alpha, 1, move);
                boardState.unsimulateMove();

                if (timeUp) {
                    break;
                }

                if (currEval > bestEvalID) {
                    bestEvalID = currEval;
                    bestMoveID = move;
                }
                if (currEval > alpha) {
                    alpha = currEval;
                }
            }

            if (timeUp) {
                break;
            }

            bestMove = bestMoveID;
            completedDepth = IDdepth;
            tt.put(rootKey, new TranspositionTableZobristKey.Entry(
                    bestEvalID, IDdepth, TranspositionTableZobristKey.EXACT, bestMove));

            if (evalListener != null) {
                evalListener.onEvalUpdate(boardState.isWhiteTurn(),
                        boardState.isWhiteTurn() ? bestEvalID : -bestEvalID,
                        IDdepth);
            }
        }

        if (completedDepth > 0) {
            depthsSum += completedDepth;
            ++numOfSearches;
        }

        return bestMove;
    }

    private double negamax(int remainingDepth, BoardState boardState, double alpha, double beta, int ply,
                            Move lastMove) {
        if (isTimeUp()) {
            return 0.0;
        }

        if (remainingDepth == 0) {
            return quiescenceSearch(boardState, alpha, beta, ply, lastMove);
        }

        double alphaOrig = alpha;
        long key = boardState.getCurrentPositionKey();
        TranspositionTableZobristKey.Entry entry = tt.get(key);
        Move ttMove = (entry != null) ? entry.bestMove : null;

        if (entry != null && entry.depthSearched >= remainingDepth && Math.abs(entry.eval) < 90_000.0) {
            if (entry.flag == TranspositionTableZobristKey.EXACT) {
                return entry.eval;
            }
            if (entry.flag == TranspositionTableZobristKey.LOWERBOUND && entry.eval >= beta) {
                return entry.eval;
            }
            if (entry.flag == TranspositionTableZobristKey.UPPERBOUND && entry.eval <= alpha) {
                return entry.eval;
            }
        }

        PieceType[] board = boardState.getBoardNoCopy();

        List<Move> moves = moveBuffers[ply];
        MoveGenerator.generateLegalMoves(boardState, MoveGenerator.Mode.PSEUDO_LEGAL_ONLY, moves);

        int n = moves.size();
        int[] moveScores = scoreBuffers[ply];

        GameRules.Outcome outcome = GameRules.evaluateOutcome(boardState, moves);

        /*if (outcome == GameRules.Outcome.CHECKMATE) {
            return -100_000.0 - remainingDepth;
        }*/

        if (outcome == GameRules.Outcome.INSUFFICIENT_MATERIAL
                || outcome == GameRules.Outcome.THREEFOLD_REPETITION
                || outcome == GameRules.Outcome.FIFTY_MOVE_RULE) {
            return 0.0;
        }

        double bestEval = Double.NEGATIVE_INFINITY;
        Move bestMove = null;
        int legalMovesPlayed = 0;

        for (int i = 0; i < n; i++) {
            moveScores[i] = getMoveScore(moves.get(i), board, ttMove, ply, lastMove);
        }

        for (int i = 0; i < n; ++i) {
            pickNextMove(moves, moveScores, i, n);
            Move move = moves.get(i);
            boardState.simulateMove(move);

            int kingIdx = boardState.isWhiteTurn() ? boardState.getBlackKingIdx() : boardState.getWhiteKingIdx();
            if (GameRules.isSquareAttacked(boardState, kingIdx, boardState.isWhiteTurn())) {
                boardState.unsimulateMove();
                continue;
            }
            ++legalMovesPlayed;

            double currEval = -negamax(remainingDepth - 1, boardState, -beta, -alpha, ply + 1, move);

            boardState.unsimulateMove();

            if (timeUp) {
                return 0.0;
            }

            if (currEval > bestEval) {
                bestEval = currEval;
                bestMove = move;
            }
            if (currEval > alpha) {
                alpha = currEval;
            }

            if (alpha >= beta) {
                if (!move.isNoisy()){
                    storeKillerMove(move, ply);
                }
                break;
            }
        }

        if (legalMovesPlayed == 0) {
            if (GameRules.isKingInCheck(boardState)) {
                return -100_000.0 - remainingDepth;
            }
            return 0.0;
        }

        byte flag;
        if (bestEval <= alphaOrig) {
            flag = TranspositionTableZobristKey.UPPERBOUND;
        } else if (bestEval >= beta) {
            flag = TranspositionTableZobristKey.LOWERBOUND;
        } else {
            flag = TranspositionTableZobristKey.EXACT;
        }

        tt.put(key, new TranspositionTableZobristKey.Entry(bestEval, remainingDepth, flag, bestMove));
        return bestEval;
    }

    private void storeKillerMove(Move move, int ply){
        if (ply >= MAX_DEPTH) return;
        if (!move.equals(killerMovesCache[ply][0])) {
            killerMovesCache[ply][1] = killerMovesCache[ply][0];
            killerMovesCache[ply][0] = move;
        }
    }

    private void clearKillerMovesCache() {
        for (int i = 0; i < MAX_DEPTH; ++i) {
            killerMovesCache[i][0] = null;
            killerMovesCache[i][1] = null;
        }
    }

    private double quiescenceSearch(BoardState boardState, double alpha, double beta, int ply,
                                    Move lastMove) {
        if (ply >= MAX_DEPTH - 1) {
            return evaluate(boardState);
        }

        if (isTimeUp()) {
            return 0.0;
        }

        boolean inCheck = GameRules.isKingInCheck(boardState);
        double bestEval = Double.NEGATIVE_INFINITY;

        if (!inCheck) {
            double staticEval = evaluate(boardState);
            bestEval = staticEval;

            if (bestEval >= beta) return bestEval;
            if (bestEval > alpha) alpha = bestEval;
        }

        List<Move> movesToSearch = moveBuffers[ply];
        if (inCheck) {
            MoveGenerator.generateLegalMoves(boardState, MoveGenerator.Mode.OFFICIAL, movesToSearch);
            if (movesToSearch.isEmpty()) {
                return -100_000.0;
            }
        }
        else {
            MoveGenerator.generateLegalMoves(boardState, MoveGenerator.Mode.NOISY_ONLY, movesToSearch);
            if (movesToSearch.isEmpty()) {
                return bestEval;
            }
        }

        int n = movesToSearch.size();
        int[] moveScores = scoreBuffers[ply];
        for (int i = 0; i < n; i++) {
            moveScores[i] = getMoveScore(movesToSearch.get(i), boardState.getBoardNoCopy(), null, ply, lastMove);
        }

        for (int i = 0; i < n; ++i) {
            pickNextMove(movesToSearch, moveScores, i, n);
            Move move = movesToSearch.get(i);

            boardState.simulateMove(move);
            double eval = -quiescenceSearch(boardState, -beta, -alpha, ply + 1, move);
            boardState.unsimulateMove();

            if (timeUp) {
                return 0.0;
            }

            if (eval > bestEval) {
                bestEval = eval;
            }
            if (eval > alpha) {
                alpha = eval;
            }
            if (alpha >= beta) {
                break;
            }
        }

        return bestEval;
    }

    private void pickNextMove(List<Move> moves, int[] scores, int startIdx, int n) {
        int bestIdx = startIdx;
        int bestScore = scores[startIdx];
        for (int j = startIdx + 1; j < n; j++) {
            if (scores[j] > bestScore) {
                bestScore = scores[j];
                bestIdx = j;
            }
        }
        if (bestIdx != startIdx) {
            // swap score
            scores[bestIdx] = scores[startIdx];
            scores[startIdx] = bestScore;
            // swap move
            Move tmp = moves.get(startIdx);
            moves.set(startIdx, moves.get(bestIdx));
            moves.set(bestIdx, tmp);
        }
    }

    private void orderMoves(List<Move> moves, PieceType[] board, Move ttMove, int ply,
                            Move lastMove) {
        moves.sort(Comparator.comparingInt((Move m) -> getMoveScore(m, board, ttMove, ply, lastMove)).reversed());
    }

    private int getMoveScore(Move move, PieceType[] board, Move ttMove, int ply,
                             Move lastMove) {
        if (ttMove != null && move.equals(ttMove)) {
            return 1_000_000;
        }

        int score = 0;

        MoveType type = move.moveType();
        if (type == MoveType.PROMOTION || type == MoveType.CAPTURE_AND_PROMOTION) {
            int promoVal = move.pieceTypePromotion() != null
                    ? Math.abs(move.pieceTypePromotion().getBaseValue())
                    : 900;
            score += 10_000 + promoVal;
        }

        PieceType attacker = board[move.from()];
        int attackerVal = attacker != null ? Math.abs(attacker.getBaseValue()) : 100;

        PieceType victim = null;
        if (type == MoveType.EN_PASSANT_CAPTURE) {
            victim = PieceType.WHITE_PAWN;
        } else if (board[move.to()] != null) {
            victim = board[move.to()];
        }

        if (victim != null) {
            int victimVal = Math.abs(victim.getBaseValue());
            score += 1_000 + 10 * victimVal - attackerVal;

            if (lastMove != null && lastMove.isNoisy() && move.to() == lastMove.to()) {
                score += 150;
            }
        }

        if (ply < MAX_DEPTH){
            if (move.equals(killerMovesCache[ply][0])) score += 900;
            else if (move.equals(killerMovesCache[ply][1])) score += 800;
        }


        return score;
    }

    public double evaluate(BoardState boardState) {
        PieceType[] board = boardState.getBoardNoCopy();

        double score = 0.0;
        double whiteMaterial = 0.0, blackMaterial = 0.0;

        int whiteKingIdx = boardState.getWhiteKingIdx(), blackKingIdx = boardState.getBlackKingIdx();

        long piecesNoKings = boardState.occBB[BoardState.COMBINED_OCC_BB_IDX]
                & ~(boardState.piecesBB[BoardState.WHITE_KINGS_BB_IDX] | boardState.piecesBB[BoardState.BLACK_KINGS_BB_IDX]);

        long whitePawns = boardState.piecesBB[BoardState.WHITE_PAWNS_BB_IDX];
        long blackPawns = boardState.piecesBB[BoardState.BLACK_PAWNS_BB_IDX];

        while (piecesNoKings != 0L) {
            int i = Long.numberOfTrailingZeros(piecesNoKings);
            piecesNoKings &= (piecesNoKings - 1); // delete least significant bit

            PieceType piece = board[i];

            double pst = PieceSquareTables.getValue(piece, i);
            double base = piece.getBaseValue() / 100.0;
            score += piece.isWhite() ? (base + pst) : (base - pst);

            if (piece.isWhite()) whiteMaterial += base;
            else blackMaterial += -base;

            // check passed pawn
            if (piece == PieceType.WHITE_PAWN) {
                if ((BitBoardMasks.WHITE_PASSED_EXCLUSION_MASK[i] & blackPawns) == 0L) {
                    score += PieceSquareTables.getValuePassPawn(true, i / 8);
                }
            }
            else if (piece == PieceType.BLACK_PAWN) {
                if ((BitBoardMasks.BLACK_PASSED_EXCLUSION_MASK[i] & whitePawns) == 0L) {
                    score -= PieceSquareTables.getValuePassPawn(false, i / 8);
                }
            }
        }

        boolean whiteQueenPresent = boardState.piecesBB[BoardState.WHITE_QUEENS_BB_IDX] != 0L;
        boolean blackQueenPresent = boardState.piecesBB[BoardState.BLACK_QUEENS_BB_IDX] != 0L;
        boolean queensPresent = whiteQueenPresent || blackQueenPresent;

        // bishop pair bonus
        if (Long.bitCount(boardState.piecesBB[BoardState.WHITE_BISHOPS_BB_IDX]) >= 2) score += 0.35;
        if (Long.bitCount(boardState.piecesBB[BoardState.BLACK_BISHOPS_BB_IDX]) >= 2) score -= 0.35;

        // doubled pawns penalty
        for (int file = 0; file < 8; ++file) {
            int wPawnFileCount = Long.bitCount(whitePawns & (BitBoardMasks.A_FILE_MASK << file));
            if (wPawnFileCount > 1) score -= 0.15 * (wPawnFileCount - 1);

            int bPawnFileCount = Long.bitCount(blackPawns & (BitBoardMasks.A_FILE_MASK << file));
            if (bPawnFileCount > 1) score += 0.15 * (bPawnFileCount - 1);
        }


        // rook open files bonus
        long whiteRooks = boardState.piecesBB[BoardState.WHITE_ROOKS_BB_IDX];
        long blackRooks = boardState.piecesBB[BoardState.BLACK_ROOKS_BB_IDX];
        score += evaluateRookOpenFiles(whiteRooks, boardState, true);
        score -= evaluateRookOpenFiles(blackRooks, boardState, false);

        // king safety
        if (blackQueenPresent) {
            score += evaluateKingShield(whitePawns, whiteKingIdx, true);
        }
        if (whiteQueenPresent) {
            score -= evaluateKingShield(blackPawns, blackKingIdx, false);
        }

        // endgame
        if (!queensPresent || (whiteMaterial < 13.0 && blackMaterial < 13.0)) {
            score += PieceSquareTables.getValueKingEndgame(true, whiteKingIdx);
            score -= PieceSquareTables.getValueKingEndgame(false, blackKingIdx);
        } else {
            score += PieceSquareTables.getValue(PieceType.WHITE_KING, whiteKingIdx);
            score -= PieceSquareTables.getValue(PieceType.BLACK_KING, blackKingIdx);
        }
        if (whiteMaterial > blackMaterial + 2.0 && blackMaterial < 1.0) {
            double endgameBonus = PieceSquareTables.OPPONENT_KING_ENDGAME[blackKingIdx]
                    + 0.0714 * (14 - kingsDistance(whiteKingIdx, blackKingIdx));
            score += endgameBonus;
        }
        else if (blackMaterial > whiteMaterial + 2.0 && whiteMaterial < 1.0) {
            double endgameBonus = PieceSquareTables.OPPONENT_KING_ENDGAME[whiteKingIdx]
                    + 0.0714 * (14 - kingsDistance(whiteKingIdx, blackKingIdx));
            score -= endgameBonus;
        }

        return boardState.isWhiteTurn() ? score : -score;
    }

    private double evaluateRookOpenFiles(long rooks, BoardState boardState, boolean isWhite) {
        long myPawns = boardState.piecesBB[isWhite ? BoardState.WHITE_PAWNS_BB_IDX : BoardState.BLACK_PAWNS_BB_IDX];
        long enemyPawns = boardState.piecesBB[isWhite ? BoardState.BLACK_PAWNS_BB_IDX : BoardState.WHITE_PAWNS_BB_IDX];

        double score = 0.0;

        while (rooks != 0L) {
            int sq = Long.numberOfTrailingZeros(rooks);
            rooks &= (rooks - 1);

            long fileMask = BitBoardMasks.A_FILE_MASK << (sq % 8);

            if ((myPawns & fileMask) == 0L) {
                if ((enemyPawns & fileMask) == 0L) {
                    score += 0.25;
                }
                else {
                    score += 0.12;
                }
            }
        }
        return score;
    }

    private static double evaluateKingShield(long pawns, int kingIdx, boolean isWhite) {
        int kingCol = kingIdx % 8;
        if (kingCol > 2 && kingCol < 5) {
            return 0.0; // king is in the center
        }

        int middlePawnCol = (kingCol <= 2) ? 1 : 6;
        double safety = 0.0;

        if ((pawns & (BitBoardMasks.A_FILE_MASK << middlePawnCol)) == 0L) safety -= 0.4;
        if ((pawns & (BitBoardMasks.A_FILE_MASK << (middlePawnCol - 1))) == 0L) safety -= 0.2;
        if ((pawns & (BitBoardMasks.A_FILE_MASK << (middlePawnCol + 1))) == 0L) safety -= 0.2;

        int shieldStartSq = isWhite
                ? (middlePawnCol == 1 ? 48 : 53)
                : (middlePawnCol == 1 ? 8 : 13);

        long shieldMask = 0b111L << shieldStartSq;
        if ((pawns & shieldMask) == shieldMask) {
            safety += 0.3;
        }

        return safety;
    }

    private static int kingsDistance(int whiteKingIdx, int blackKingIdx) {
        return Math.abs((whiteKingIdx / 8) - (blackKingIdx / 8)) + Math.abs((whiteKingIdx % 8) - (blackKingIdx % 8));
    }
}