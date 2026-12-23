package Driver;

import Driver.Controller;
import core.Arena;
import core.BoardState;
import core.BotEngine;
import core.Perft;
import core.bots.BotV6;
import swingGUI.AssetStore;
import swingGUI.ChessFrame;

import javax.swing.*;

public class Main {
    static void main() {
        Controller controller = new Controller();
        BotEngine botEngine = new BotEngine(controller);
        controller.setBotEngine(botEngine);

        BoardState boardState = new BoardState(controller);
        boardState.setTimeControl(300, 2,300, 2);

        controller.setBoardState(boardState);

        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");

        SwingUtilities.invokeLater(() -> {
            AssetStore assets = new AssetStore();
            assets.loadAll();

            ChessFrame frame = new ChessFrame(assets, controller);
            frame.setVisible(true);

            controller.setChessFrame(frame);

            controller.reset();
        });

        //Perft.main(null);

        /*BoardState bs = new BoardState("rnb1qrk1/1p1n1pp1/2p5/p2pP2p/3P4/P2BBN2/2P2PPP/R2Q1RK1 w - - 0 3");
        bs.loadFromFen("rnbq1rk1/1p3pp1/1np1p3/p2PP2p/3P4/P2BBN2/2P2PPP/R2Q1RK1 w - - 0 1");
        BotV6 bot = new BotV6(4);
        System.out.println(bot.evaluate(bs));*/

    }
}
