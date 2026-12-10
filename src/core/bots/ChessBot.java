package core.bots;

import core.BoardState;
import core.Move;

public interface ChessBot {
    String getName();
    Move chooseMove(BoardState boardState);
}