package swingGUI;

import javax.swing.*;

public class SwingApp {

    public void init() {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");

        SwingUtilities.invokeLater(() -> {
            AssetStore assets = new AssetStore();
            assets.loadAll();

            ChessFrame frame = new ChessFrame(assets);
            frame.setVisible(true);
        });
    }
}
