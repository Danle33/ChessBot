package Driver;

import core.BoardState;
import core.BotEngine;
import core.EvalListener;
import swingGUI.BoardPanel;
import swingGUI.ChessFrame;

import javax.swing.*;

public class Controller {
    private BotEngine botEngine;
    private ChessFrame chessFrame;
    private BoardPanel boardPanel;
    private BoardState boardState;

    public Controller(){
    }

    public void setBotEngine(BotEngine botEngine) {
        this.botEngine = botEngine;
    }
    public BotEngine getBotEngine() {
        return botEngine;
    }

    public void setChessFrame(ChessFrame chessFrame) {
        this.chessFrame = chessFrame;
    }

    public ChessFrame getChessFrame() {return chessFrame;}

    public void setBoardPanel(BoardPanel boardPanel) {
        this.boardPanel = boardPanel;
    }

    public BoardState getBoardState() {
        return boardState;
    }

    public void setBoardState(BoardState boardState) {
        this.boardState = boardState;
    }

    public BoardPanel getBoardPanel() {
        return boardPanel;
    }

    public void reset(){
        botEngine.reset();
        boardState.reset();
        boardPanel.resetBoard();

        EvalListener listener = (isWhite, eval) -> SwingUtilities.invokeLater(() -> {
            if (chessFrame == null) return;
            if (isWhite) {
                chessFrame.setLastWhiteEval(eval);
            } else {
                chessFrame.setLastBlackEval(eval);
            }
        });

        botEngine.setEvalListeners(listener);
    }

    public void flip(){
        boardPanel.flip();
        chessFrame.flip();
    }
}
