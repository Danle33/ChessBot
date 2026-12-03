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

    }

    public Move playMove() {
        BoardState boardState = controller.getBoardState();
        List<Move> legalMoves = boardState.getLegalMoves();

        Random rand = new Random();
        return legalMoves.get(rand.nextInt(legalMoves.size()));
    }

    public boolean isWhite() { return white; }
}
