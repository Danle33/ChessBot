package core.bots;

import core.BoardState;
import core.GameRules;
import core.Move;
import core.MoveGenerator;
import core.PieceType;

import java.util.List;

public class BotV2 implements ChessBot {

    private final int depth;

    public BotV2(int depth) {
        this.depth = depth;
    }

    @Override
    public String getName() {
        return "BotV2_AB(d=" + depth + ")";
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
        double material = 0.0;
        for (PieceType piece : boardState.getBoard()) {
            if (piece != null) {
                material += (double) piece.getBaseValue() / 100.0;
            }
        }
        return boardState.isWhiteTurn() ? material : -material;
    }
}