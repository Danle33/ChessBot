package core.bots;

import core.*;

import java.util.List;

public class BotV3 implements ChessBot {

    private final int depth;

    public BotV3(int depth) {
        this.depth = depth;
    }

    @Override
    public String getName() {
        return "BotV3_SomePST(d=" + depth + ")";
    }

    @Override
    public Move chooseMove(BoardState boardState) {
        List<Move> legalMoves = boardState.getLegalMoves();

        if (legalMoves.isEmpty()) {
            throw new RuntimeException("Bot " + getName() + " does not have any moves to play");
        }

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
            return evaluate(boardState);
        }

        List<Move> moves = MoveGenerator.generateLegalMoves(boardState, MoveGenerator.Mode.OFFICIAL);

        if (moves.isEmpty()) {
            if (GameRules.isKingInCheck(boardState)) {
                return -100_000.0 - remainingDepth;
            }
            return 0.0; // stalemate
        }

        if (boardState.getHalfmoveClock() >= 100) {
            return 0.0;
        }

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

    private double evaluate(BoardState boardState) {
        PieceType[] board = boardState.getBoard();
        double score = 0.0;

        for (int i = 0; i < 64; i++) {
            PieceType piece = board[i];
            if (piece == null) continue;

            double pst = 0.0;
            if (piece == PieceType.WHITE_PAWN || piece == PieceType.BLACK_PAWN
                    || piece == PieceType.WHITE_KNIGHT || piece == PieceType.BLACK_KNIGHT
                    || piece == PieceType.WHITE_KING || piece == PieceType.BLACK_KING) {
                pst = PieceSquareTables.getValue(piece, i);
            }

            double base = piece.getBaseValue() / 100.0;
            score += piece.isWhite() ? (base + pst) : (base - pst);
        }

        return boardState.isWhiteTurn() ? score : -score;
    }
}