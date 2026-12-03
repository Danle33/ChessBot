package Driver;

import Driver.Controller;
import core.BoardState;
import core.BotEngine;
import swingGUI.AssetStore;
import swingGUI.ChessFrame;

import javax.swing.*;

public class Main {
    static void main() {
        Controller controller = new Controller();
        BotEngine botEngine = new BotEngine(controller);
        controller.setBotEngine(botEngine);

        BoardState boardState = new BoardState(controller);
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

    }
}
