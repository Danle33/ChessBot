package core.bots;

import core.*;

import java.util.Comparator;
import java.util.List;
import java.util.Random;

public class BotV11 implements ChessBot {

    private final int depth;
    private final int OPENING_LIMIT = 8;
    private final TranspositionTableZobristKey tt = new TranspositionTableZobristKey();
    private final Random rng = new Random();

    public BotV11(int depth) {
        this.depth = depth;
    }

    @Override
    public String getName() {
        return "BotV11_IterativeDeepening(d=" + depth + ")";
    }

    @Override
    public Move chooseMove(BoardState boardState) {
        List<Move> legalMoves = boardState.getLegalMoves();

        if (legalMoves.isEmpty()) {
            throw new RuntimeException("Bot " + getName() + " does not have any moves to play");
        }

        List<Move> moveHistory = boardState.getMoveHistory();
        if (moveHistory.size() <= OPENING_LIMIT){
            Move bookMove = OpeningBook.getBookMove(moveHistory, boardState, rng);
            if (bookMove != null) {
                return bookMove;
            }
        }

        long rootKey = boardState.getCurrentPositionKey();
        Move bestMove = legalMoves.getFirst();

        for (int IDdepth = 1; IDdepth <= depth; ++IDdepth) {
            TranspositionTableZobristKey.Entry rootEntry = tt.get(rootKey);
            Move bestMovePrevIteration = (rootEntry != null) ? rootEntry.bestMove : null;

            PieceType[] board = boardState.getBoardNoCopy();
            orderMoves(legalMoves, board, bestMovePrevIteration); // try the best move from the previous iteration

            Move bestMoveID = legalMoves.getFirst();
            double bestEvalID = Double.NEGATIVE_INFINITY;
            double alpha = Double.NEGATIVE_INFINITY;
            double beta = Double.POSITIVE_INFINITY;

            for (Move move : legalMoves) {
                boardState.simulateMove(move);
                double currEval = -negamax(IDdepth - 1, boardState, -beta, -alpha);
                boardState.unsimulateMove();

                if (currEval > bestEvalID) {
                    bestEvalID = currEval;
                    bestMoveID = move;
                }
                if (currEval > alpha) {
                    alpha = currEval;
                }
            }

            bestMove = bestMoveID;
            tt.put(rootKey, new TranspositionTableZobristKey.Entry(
                    bestEvalID, IDdepth, TranspositionTableZobristKey.EXACT, bestMove));
        }

        return bestMove;
    }

    private double negamax(int remainingDepth, BoardState boardState, double alpha, double beta) {
        if (remainingDepth == 0) {
            return quiescenceSearch(boardState, alpha, beta);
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

        List<Move> moves = MoveGenerator.generateLegalMoves(boardState, MoveGenerator.Mode.OFFICIAL);

        GameRules.Outcome outcome = GameRules.evaluateOutcome(boardState, moves);
        if (outcome == GameRules.Outcome.CHECKMATE) {
            return -100_000.0 - remainingDepth;
        }
        if (outcome == GameRules.Outcome.STALEMATE
                || outcome == GameRules.Outcome.INSUFFICIENT_MATERIAL
                || outcome == GameRules.Outcome.THREEFOLD_REPETITION
                || outcome == GameRules.Outcome.FIFTY_MOVE_RULE) {
            return 0.0;
        }

        PieceType[] board = boardState.getBoardNoCopy();
        orderMoves(moves, board, ttMove);

        double bestEval = Double.NEGATIVE_INFINITY;
        Move bestMove = null;

        for (Move move : moves) {
            boardState.simulateMove(move);
            double currEval = -negamax(remainingDepth - 1, boardState, -beta, -alpha);
            boardState.unsimulateMove();

            if (currEval > bestEval) {
                bestEval = currEval;
                bestMove = move;
            }
            if (currEval > alpha) {
                alpha = currEval;
            }
            if (alpha >= beta) {
                break;
            }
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

    private double quiescenceSearch(BoardState boardState, double alpha, double beta) {

        boolean inCheck = GameRules.isKingInCheck(boardState);
        double bestEval = Double.NEGATIVE_INFINITY;

        if (!inCheck) {
            double staticEval = evaluate(boardState);
            bestEval = staticEval;

            if (bestEval >= beta) return bestEval;
            if (bestEval > alpha) alpha = bestEval;
        }

        List<Move> movesToSearch;
        if (inCheck) {
            movesToSearch = MoveGenerator.generateLegalMoves(boardState, MoveGenerator.Mode.OFFICIAL);
            if (movesToSearch.isEmpty()) {
                return -100_000.0;
            }
        } else {
            movesToSearch = MoveGenerator.generateLegalMoves(boardState, MoveGenerator.Mode.NOISY_ONLY);
            if (movesToSearch.isEmpty()) {
                return bestEval;
            }
        }

        orderMoves(movesToSearch, boardState.getBoardNoCopy(), null);

        for (Move move : movesToSearch) {
            boardState.simulateMove(move);
            double eval = -quiescenceSearch(boardState, -beta, -alpha);
            boardState.unsimulateMove();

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

    private void orderMoves(List<Move> moves, PieceType[] board, Move ttMove) {
        moves.sort(Comparator.comparingInt((Move m) -> getMoveScore(m, board, ttMove)).reversed());
    }

    private int getMoveScore(Move move, PieceType[] board, Move ttMove) {
        if (ttMove != null && move.equals(ttMove)) {
            // in practice, cached move is most likely to be the best move, even tho theoretically it isnt
            // If it isnt the best you lose nothing, if it is, u prune the whole amazon forest
            return 1_000_000; // highest priority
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
        }

        return score;
    }

    public double evaluate(BoardState boardState) {
        PieceType[] board = boardState.getBoardNoCopy();

        double score = 0.0;
        double whiteMaterial = 0.0, blackMaterial = 0.0;

        int whiteKingIdx = -1, blackKingIdx = -1;
        boolean queensPresent = false;

        for (int i = 0; i < 64; i++) {
            PieceType piece = board[i];
            if (piece == null) continue;

            if (piece == PieceType.WHITE_KING) whiteKingIdx = i;
            if (piece == PieceType.BLACK_KING) blackKingIdx = i;
            if (piece == PieceType.WHITE_QUEEN || piece == PieceType.BLACK_QUEEN) queensPresent = true;

            double pst = PieceSquareTables.getValue(piece, i);
            if (piece == PieceType.WHITE_KING || piece == PieceType.BLACK_KING)
                pst = 0.0;
            double base = piece.getBaseValue() / 100.0;
            score += piece.isWhite() ? (base + pst) : (base - pst);

            if (piece.isWhite()) whiteMaterial += base;
            else blackMaterial += -base;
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
        } else if (blackMaterial > whiteMaterial + 2.0 && whiteMaterial < 1.0) {
            double endgameBonus = PieceSquareTables.OPPONENT_KING_ENDGAME[whiteKingIdx]
                    + 0.0714 * (14 - kingsDistance(whiteKingIdx, blackKingIdx));
            score -= endgameBonus;
        }

        return boardState.isWhiteTurn() ? score : -score;
    }

    private static int kingsDistance(int whiteKingIdx, int blackKingIdx){
        return Math.abs((whiteKingIdx / 8) - (blackKingIdx / 8)) + Math.abs((whiteKingIdx % 8) - (blackKingIdx % 8));
    }
}