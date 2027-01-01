package core;

import driver.Controller;
import core.bots.*;

public class BotEngine {
    private final Controller controller;

    // null = human, non-null = bot
    private ChessBot whiteBot;
    private ChessBot blackBot;

    public BotEngine(Controller controller) {
        this.controller = controller;
        reset();
    }

    public void reset() {
        blackBot = new BotV20(64);
        whiteBot = new BotV20(64);
    }

    public boolean isBotTurn(boolean isWhiteTurn) {
        return isWhiteTurn ? (whiteBot != null) : (blackBot != null);
    }

    public Move fetchMove(BoardState boardState) {
        ChessBot currentBot = boardState.isWhiteTurn() ? whiteBot : blackBot;
        if (currentBot == null) {
            throw new IllegalStateException("No bot assigned for current turn");
        }
        return currentBot.chooseMove(boardState);
    }

    public void setWhiteBot(ChessBot whiteBot) { this.whiteBot = whiteBot; }
    public void setBlackBot(ChessBot blackBot) { this.blackBot = blackBot; }

    public ChessBot getWhiteBot() {return whiteBot;}
    public ChessBot getBlackBot() {return blackBot;}

    public void setEvalListeners(EvalListener evalListener) {
        if (whiteBot != null)
            whiteBot.setEvalListener(evalListener);
        if (blackBot != null)
            blackBot.setEvalListener(evalListener);
    }
}