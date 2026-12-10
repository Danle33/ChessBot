package core;

import Driver.Controller;

import java.util.List;
import java.util.Random;

public class BotEngine {
    private Controller controller;

    private final boolean white = false;

    public BotEngine(Controller controller){
        this.controller = controller;
    }

    public void reset(){
        if (white) {
            BoardState boardState = controller.getBoardState();
            boardState.playMove(fetchMove(), false);
        }
    }

    public Move fetchMove() {
        BoardState boardState = controller.getBoardState();
        List<Move> legalMoves = boardState.getLegalMoves();

        if (legalMoves.isEmpty()) {
            throw new RuntimeException("Bot does not have any moves to play");
        }

       return negamax(2, boardState, boardState.getBoard());
    }

    private double negamax(int depth, BoardState boardState, PieceType[] board){
        if (depth == 0)
            return Evaluator.evaluate(boardState, board);

        List<Move> moves = MoveGenerator.generateLegalMoves(boardState, MoveGenerator.Mode.OFFICIAL);
        double eval = Double.NEGATIVE_INFINITY;

        for (Move move : moves){
            boardState.simulateMove(move);
            eval = Math.max(eval, -negamax(depth-1, boardState, board));
            boardState.unsimulateMove();
        }
    }

    public boolean isWhite() { return white; }
}
