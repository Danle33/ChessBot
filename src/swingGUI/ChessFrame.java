package swingGUI;

import Driver.Controller;

import javax.swing.*;
import java.awt.*;

public class ChessFrame extends JFrame {

    private Controller controller;

    public ChessFrame(AssetStore assets, Controller controller) {
        this.controller = controller;

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
        int targetHeight = (int) (screenSize.height * 0.88);
        int targetWidth = (int) (targetHeight * 1.15);

        setSize(targetWidth, targetHeight);
        setMinimumSize(new Dimension(520, 560));
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBackground(Color.DARK_GRAY);
        root.setOpaque(true);
        root.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));

        BoardPanel boardPanel = new BoardPanel(assets, controller);
        root.add(boardPanel, BorderLayout.CENTER);

        JButton switchSidesBtn = new JButton("Flip");
        switchSidesBtn.setFont(switchSidesBtn.getFont().deriveFont(Font.BOLD, 18f));
        JButton restartBtn = new JButton("Reset");
        restartBtn.setFont(restartBtn.getFont().deriveFont(Font.BOLD, 18f));

        switchSidesBtn.addActionListener(e -> controller.flip());
        restartBtn.addActionListener(e -> controller.reset());

        JPanel controlsPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 16, 6));
        controlsPanel.setBackground(Color.DARK_GRAY);
        controlsPanel.setOpaque(true);
        controlsPanel.add(switchSidesBtn);
        controlsPanel.add(restartBtn);

        root.add(controlsPanel, BorderLayout.SOUTH);
        getContentPane().setBackground(Color.DARK_GRAY);
        setContentPane(root);

        controller.setBoardPanel(boardPanel);
    }

    public Controller getController() {
        return controller;
    }
}
