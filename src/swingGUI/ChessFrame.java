package swingGUI;

import Driver.Controller;
import core.BoardState;

import javax.swing.*;
import javax.swing.border.Border;
import java.awt.*;

public class ChessFrame extends JFrame {

    private static final Color WHITE_ACTIVE_BG = new Color(240, 240, 240);
    private static final Color WHITE_ACTIVE_FG = Color.BLACK;
    private static final Color WHITE_INACTIVE_BG = new Color(145, 145, 145);
    private static final Color WHITE_INACTIVE_FG = new Color(60, 60, 60);

    private static final Color BLACK_ACTIVE_BG = new Color(25, 25, 25);
    private static final Color BLACK_ACTIVE_FG = Color.WHITE;
    private static final Color BLACK_INACTIVE_BG = new Color(65, 65, 65);
    private static final Color BLACK_INACTIVE_FG = new Color(150, 150, 150);

    private static final Border ACTIVE_BORDER = BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(80, 200, 120), 3),
            BorderFactory.createEmptyBorder(7, 9, 7, 9)
    );
    private static final Border INACTIVE_BORDER = BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(Color.DARK_GRAY, 3),
            BorderFactory.createEmptyBorder(7, 9, 7, 9)
    );

    private final Controller controller;
    private final JLabel topClockLabel;
    private final JLabel bottomClockLabel;
    private boolean flipped = false;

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

        topClockLabel = createClockLabel("--:--");
        bottomClockLabel = createClockLabel("--:--");

        JPanel clocksPanel = new JPanel(new BorderLayout());
        clocksPanel.setBackground(Color.DARK_GRAY);
        clocksPanel.setOpaque(true);
        clocksPanel.setPreferredSize(new Dimension(130, 0));
        clocksPanel.add(topClockLabel, BorderLayout.NORTH);
        clocksPanel.add(bottomClockLabel, BorderLayout.SOUTH);

        root.add(clocksPanel, BorderLayout.EAST);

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

        updateClocks();
    }

    public void flip() {
        flipped = !flipped;
        updateClocks();
    }

    private JLabel createClockLabel(String initialText) {
        JLabel label = new JLabel(initialText, SwingConstants.CENTER);
        label.setFont(new Font(Font.MONOSPACED, Font.BOLD, 22));
        label.setOpaque(true);
        label.setBorder(INACTIVE_BORDER);
        return label;
    }

    private void applyClockStyle(JLabel label, boolean isWhite, boolean isActive) {
        if (isWhite) {
            label.setBackground(isActive ? WHITE_ACTIVE_BG : WHITE_INACTIVE_BG);
            label.setForeground(isActive ? WHITE_ACTIVE_FG : WHITE_INACTIVE_FG);
        } else {
            label.setBackground(isActive ? BLACK_ACTIVE_BG : BLACK_INACTIVE_BG);
            label.setForeground(isActive ? BLACK_ACTIVE_FG : BLACK_INACTIVE_FG);
        }
        label.setBorder(isActive ? ACTIVE_BORDER : INACTIVE_BORDER);
    }

    public void updateClocks() {
        BoardState bs = controller.getBoardState();
        if (bs == null) return;

        String whiteText = formatTime(bs.getWhiteNanos());
        String blackText = formatTime(bs.getBlackNanos());

        boolean running = !bs.terminalPosition();
        boolean whiteActive = running && bs.isWhiteTurn();
        boolean blackActive = running && !bs.isWhiteTurn();

        if (flipped) {
            topClockLabel.setText(whiteText);
            applyClockStyle(topClockLabel, true, whiteActive);

            bottomClockLabel.setText(blackText);
            applyClockStyle(bottomClockLabel, false, blackActive);
        } else {
            topClockLabel.setText(blackText);
            applyClockStyle(topClockLabel, false, blackActive);

            bottomClockLabel.setText(whiteText);
            applyClockStyle(bottomClockLabel, true, whiteActive);
        }
    }

    private static String formatTime(long nanos) {
        if (nanos <= 0) return "00:00.0";

        long totalTenths = nanos / 100_000_000L;
        long totalSeconds = totalTenths / 10;
        long minutes = totalSeconds / 60;
        long seconds = totalSeconds % 60;
        long tenths = totalTenths % 10;

        if (minutes >= 1) {
            return String.format("%02d:%02d", minutes, seconds);
        }
        return String.format("%02d:%02d.%d", minutes, seconds, tenths);
    }

    public Controller getController() {
        return controller;
    }
}