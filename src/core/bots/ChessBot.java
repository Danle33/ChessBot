package core.bots;

import core.BoardState;
import core.EvalListener;
import core.Move;

public interface ChessBot {
    String getName();
    Move chooseMove(BoardState boardState);
    default void setEvalListener(EvalListener listener) {}
}