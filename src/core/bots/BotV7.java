package core.bots;

import core.*;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

public class BotV7 implements ChessBot {

    private final int depth;
    private final int OPENING_LIMIT = 6;
    private final Random rng = new Random();

    public BotV7(int depth) {
        this.depth = depth;
    }

    @Override
    public String getName() {
        return "BotV7_QuiescenceSearch(d=" + depth + ")";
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

        PieceType[] board = boardState.getBoardNoCopy();
        orderMoves(legalMoves, board);

        Move bestMove = legalMoves.getFirst();
        double bestEval = Double.NEGATIVE_INFINITY;
        double alpha = Double.NEGATIVE_INFINITY;
        double beta = Double.POSITIVE_INFINITY;

        for (Move move : legalMoves) {
            boardState.simulateMove(move);
            double currEval = -negamax(depth - 1, boardState, -beta, -alpha);
            boardState.unsimulateMove();

            if (currEval > bestEval) {
                bestEval = currEval;
                bestMove = move;
            }
            if (currEval > alpha) {
                alpha = currEval;
            }
        }

        return bestMove;
    }

    private double negamax(int remainingDepth, BoardState boardState, double alpha, double beta) {
        if (remainingDepth == 0) {
            return quiescenceSearch(boardState, alpha, beta);
        }

        List<Move> moves = MoveGenerator.generateLegalMoves(boardState, MoveGenerator.Mode.OFFICIAL);

        if (moves.isEmpty()) {
            if (GameRules.isKingInCheck(boardState)) {
                return -100_000.0 - remainingDepth;
            }
            return 0.0;
        }

        if (boardState.getHalfmoveClock() >= 100) {
            return 0.0;
        }

        PieceType[] board = boardState.getBoardNoCopy();
        orderMoves(moves, board);

        double bestEval = Double.NEGATIVE_INFINITY;

        for (Move move : moves) {
            boardState.simulateMove(move);
            double eval = -negamax(remainingDepth - 1, boardState, -beta, -alpha);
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

    private double quiescenceSearch(BoardState boardState, double alpha, double beta) {
        if (boardState.getHalfmoveClock() >= 100) {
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

        orderMoves(movesToSearch, boardState.getBoardNoCopy());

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

    private void orderMoves(List<Move> moves, PieceType[] board) {
        moves.sort(Comparator.comparingInt((Move m) -> moveOrderScore(m, board)).reversed());
    }

    private int moveOrderScore(Move move, PieceType[] board) {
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

        for (int i = 0; i < 64; i++) {
            PieceType piece = board[i];
            if (piece == null) continue;

            double pst = PieceSquareTables.getValue(piece, i);
            double base = piece.getBaseValue() / 100.0;
            score += piece.isWhite() ? (base + pst) : (base - pst);
        }

        return boardState.isWhiteTurn() ? score : -score;
    }
}