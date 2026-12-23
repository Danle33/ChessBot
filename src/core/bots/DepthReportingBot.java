package core.bots;

import core.bots.ChessBot;

public interface DepthReportingBot extends ChessBot {
    boolean hasDepthReport();
    int getDepthsSum();
    int getNumOfSearches();
}