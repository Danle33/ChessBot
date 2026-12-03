package core;

import Driver.Controller;

import java.util.List;
import java.util.Random;

public class BotEngine {
    private Controller controller;

    private boolean white = false;

    public BotEngine(Controller controller){
        this.controller = controller;
    }

    public void reset(){
        if (white) {
            BoardState boardState = controller.getBoardState();
            boardState.playMove(fetchMove());
        }
    }

    public Move fetchMove() {
        BoardState boardState = controller.getBoardState();
        List<Move> legalMoves = boardState.getLegalMoves();

        System.out.println(legalMoves.size());

        Random rand = new Random();
        return legalMoves.get(rand.nextInt(legalMoves.size()));
    }

    public boolean isWhite() { return white; }
}
