package core.bots;

import core.BoardState;
import core.GameRules;
import core.Move;
import core.MoveGenerator;
import core.PieceType;

import java.util.List;

public class BotV1_Negamax_Material implements ChessBot {

    private final int depth;

    public BotV1_Negamax_Material(int depth) {
        this.depth = depth;
    }

    @Override
    public String getName() {
        return "BotV1_Negamax_Material(d=" + depth + ")";
    }

    @Override
    public Move chooseMove(BoardState boardState) {
        List<Move> legalMoves = boardState.getLegalMoves();

        if (legalMoves.isEmpty()) {
            throw new RuntimeException("Bot + " + getName() + "does not have any moves to play");
        }

        Move bestMove = legalMoves.getFirst();
        double bestEval = Double.NEGATIVE_INFINITY;

        for (Move move : legalMoves) {
            boardState.simulateMove(move);
            double currEval = -negamax(depth - 1, boardState);
            boardState.unsimulateMove();

            if (currEval > bestEval) {
                bestEval = currEval;
                bestMove = move;
            }
        }

        return bestMove;
    }

    private double negamax(int remainingDepth, BoardState boardState) {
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

        if (boardState.getHalfmoveClock() >= 100) return 0.0;

        double bestEval = Double.NEGATIVE_INFINITY;

        for (Move move : moves) {
            boardState.simulateMove(move);
            double eval = -negamax(remainingDepth - 1, boardState);
            boardState.unsimulateMove();

            if (eval > bestEval) {
                bestEval = eval;
            }
        }

        return bestEval;
    }

    // Frozen V1 evaluation: pure material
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