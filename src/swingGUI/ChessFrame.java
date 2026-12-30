package swingGUI;

import driver.Controller;
import core.BoardState;

import javax.swing.*;
import javax.swing.border.Border;
import java.awt.*;
import java.util.Locale;

public class ChessFrame extends JFrame {

    private static final Color WHITE_ACTIVE_BG = new Color(240, 240, 240);
    private static final Color WHITE_ACTIVE_FG = Color.BLACK;
    private static final Color WHITE_INACTIVE_BG = new Color(145, 145, 145);
    private static final Color WHITE_INACTIVE_FG = new Color(60, 60, 60);

    private static final Color BLACK_ACTIVE_BG = new Color(25, 25, 25);
    private static final Color BLACK_ACTIVE_FG = Color.WHITE;
    private static final Color BLACK_INACTIVE_BG = new Color(65, 65, 65);
    private static final Color BLACK_INACTIVE_FG = new Color(150, 150, 150);

    private static final Color PANEL_CARD_BG = new Color(45, 45, 45);
    private static final Color TEXT_LIGHT = new Color(225, 225, 225);

    private static final Border ACTIVE_BORDER = BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(80, 200, 120), 3),
            BorderFactory.createEmptyBorder(7, 9, 7, 9)
    );
    private static final Border INACTIVE_BORDER = BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(Color.DARK_GRAY, 3),
            BorderFactory.createEmptyBorder(7, 9, 7, 9)
    );
    private static final Border INFO_BORDER = BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(90, 90, 90), 1),
            BorderFactory.createEmptyBorder(6, 8, 6, 8)
    );

    private final Controller controller;
    private final JLabel topClockLabel;
    private final JLabel bottomClockLabel;

    private final JLabel topReportLabel;
    private final JLabel bottomReportLabel;
    private final JTextArea fenTextArea;

    private String whiteReport = "/";
    private String blackReport = "/";
    private boolean flipped = false;

    public ChessFrame(AssetStore assets, Controller controller) {
        this.controller = controller;

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
        int targetHeight = (int) (screenSize.height * 0.88);
        int targetWidth = (int) (targetHeight * 1.30);

        setSize(targetWidth, targetHeight);
        setMinimumSize(new Dimension(620, 560));
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBackground(Color.DARK_GRAY);
        root.setOpaque(true);
        root.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));

        BoardPanel boardPanel = new BoardPanel(assets, controller);
        root.add(boardPanel, BorderLayout.CENTER);

        topClockLabel = createClockLabel("--:--");
        bottomClockLabel = createClockLabel("--:--");

        topReportLabel = createReportLabel(blackReport);
        bottomReportLabel = createReportLabel(whiteReport);
        fenTextArea = createFenArea("FEN: " + controller.getBoardState().getFen());

        JPanel infoCenterPanel = new JPanel();
        infoCenterPanel.setLayout(new BoxLayout(infoCenterPanel, BoxLayout.Y_AXIS));
        infoCenterPanel.setBackground(Color.DARK_GRAY);
        infoCenterPanel.setOpaque(true);
        infoCenterPanel.setBorder(BorderFactory.createEmptyBorder(12, 0, 12, 0));

        infoCenterPanel.add(Box.createVerticalGlue());
        infoCenterPanel.add(topReportLabel);
        infoCenterPanel.add(Box.createVerticalStrut(12));
        infoCenterPanel.add(fenTextArea);
        infoCenterPanel.add(Box.createVerticalStrut(12));
        infoCenterPanel.add(bottomReportLabel);
        infoCenterPanel.add(Box.createVerticalGlue());

        JPanel sidePanel = new JPanel(new BorderLayout());
        sidePanel.setBackground(Color.DARK_GRAY);
        sidePanel.setOpaque(true);
        sidePanel.setPreferredSize(new Dimension(300, 0));
        sidePanel.add(topClockLabel, BorderLayout.NORTH);
        sidePanel.add(infoCenterPanel, BorderLayout.CENTER);
        sidePanel.add(bottomClockLabel, BorderLayout.SOUTH);

        root.add(sidePanel, BorderLayout.EAST);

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
        refreshReportLabels();
    }

    public void flip() {
        flipped = !flipped;
        updateClocks();
        refreshReportLabels();
    }

    private JLabel createClockLabel(String initialText) {
        JLabel label = new JLabel(initialText, SwingConstants.CENTER);
        label.setFont(new Font(Font.MONOSPACED, Font.BOLD, 22));
        label.setOpaque(true);
        label.setBorder(INACTIVE_BORDER);
        return label;
    }

    private JLabel createReportLabel(String initialText) {
        JLabel label = new JLabel(initialText, SwingConstants.CENTER);
        label.setFont(new Font(Font.MONOSPACED, Font.BOLD, 16));
        label.setForeground(TEXT_LIGHT);
        label.setBackground(PANEL_CARD_BG);
        label.setOpaque(true);
        label.setBorder(INFO_BORDER);
        label.setAlignmentX(Component.CENTER_ALIGNMENT);
        label.setMaximumSize(new Dimension(Integer.MAX_VALUE, 48));
        return label;
    }

    private JTextArea createFenArea(String initialText) {
        JTextArea area = new JTextArea(initialText);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 18));
        area.setForeground(TEXT_LIGHT);
        area.setBackground(PANEL_CARD_BG);
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(false);
        area.setBorder(INFO_BORDER);
        area.setAlignmentX(Component.CENTER_ALIGNMENT);
        area.setMaximumSize(new Dimension(Integer.MAX_VALUE, 160));
        return area;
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

    public void setFenText(String fen) {
        fenTextArea.setText("FEN: " + fen);
    }

    public static String formatReport(double eval, int depth) {
        return String.format(Locale.US, "Eval = %+.1f, depth = %d", eval, depth);
    }

    public void setReport(boolean isWhite, double eval, int depth) {
        if (isWhite) {
            setWhiteReport(eval, depth);
        } else {
            setBlackReport(eval, depth);
        }
    }

    public void setWhiteReport(double eval, int depth) {
        this.whiteReport = formatReport(eval, depth);
        refreshReportLabels();
    }

    public void setBlackReport(double eval, int depth) {
        this.blackReport = formatReport(eval, depth);
        refreshReportLabels();
    }

    public void setReports(String whiteReport, String blackReport) {
        this.whiteReport = whiteReport;
        this.blackReport = blackReport;
        refreshReportLabels();
    }

    public void resetReports() {
        this.whiteReport = "/";
        this.blackReport = "/";
        refreshReportLabels();
    }

    private void refreshReportLabels() {
        if (flipped) {
            topReportLabel.setText(whiteReport);
            bottomReportLabel.setText(blackReport);
        } else {
            topReportLabel.setText(blackReport);
            bottomReportLabel.setText(whiteReport);
        }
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