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

        if (legalMoves == null || legalMoves.isEmpty()) {
            throw new RuntimeException("Bot does not have any moves to play");
        }

        Random rand = new Random();
        return legalMoves.get(rand.nextInt(legalMoves.size()));
    }

    public boolean isWhite() { return white; }
}
