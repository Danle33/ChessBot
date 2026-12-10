package core;

import Driver.Controller;
import core.bots.BotV1_Negamax_Material;
import core.bots.BotV1_Negamax_Material;
import core.bots.ChessBot;

public class BotEngine {
    private final Controller controller;

    // null = human player, non-null = bot
    private ChessBot whiteBot = new BotV1_Negamax_Material(2);
    private ChessBot blackBot = new BotV1_Negamax_Material(3);

    private int minMoveDelayMs = 400; // visual pacing when watching Bot vs Bot

    public BotEngine(Controller controller) {
        this.controller = controller;
    }

    public boolean isBotTurn(boolean isWhiteTurn) {
        return isWhiteTurn ? (whiteBot != null) : (blackBot != null);
    }

    public boolean isBotVsBot() {
        return whiteBot != null && blackBot != null;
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

    public int getMinMoveDelayMs() { return minMoveDelayMs; }
    public void setMinMoveDelayMs(int minMoveDelayMs) { this.minMoveDelayMs = minMoveDelayMs; }
}