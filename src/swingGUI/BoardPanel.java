package swingGUI;

import swingGUI.AssetStore.PieceType;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.Arrays;

public class BoardPanel extends JPanel {

    private static final int BOARD_SIZE = 8;
    private static final int TILE_COUNT = 64;

    private final AssetStore assets;
    private final PieceType[] board = new PieceType[TILE_COUNT];

    private boolean flipped = false; // false = white down, true = black down

    // Drag state
    private int draggedIndex = -1;
    private PieceType draggedPiece = null;
    private int dragX = 0;
    private int dragY = 0;

    private int boardX = 0;
    private int boardY = 0;
    private int boardPixelSize = 0;
    private int tileSize = 0;

    public BoardPanel(AssetStore assets) {
        this.assets = assets;
        setOpaque(false);
        resetBoard();

        MouseAdapter mouseHandler = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (!SwingUtilities.isLeftMouseButton(e)) return;
                int idx = screenToBoardIndex(e.getX(), e.getY());
                if (idx != -1 && board[idx] != null) {
                    draggedIndex = idx;
                    draggedPiece = board[idx];
                    board[idx] = null;
                    dragX = e.getX();
                    dragY = e.getY();
                    repaint();
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (draggedPiece == null) return;
                dragX = e.getX();
                dragY = e.getY();
                repaint();
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (draggedPiece == null) return;

                int targetIdx = screenToBoardIndex(e.getX(), e.getY());
                if (targetIdx != -1) {
                    board[targetIdx] = draggedPiece;
                } else if (draggedIndex != -1) {
                    board[draggedIndex] = draggedPiece;
                }

                draggedIndex = -1;
                draggedPiece = null;
                repaint();
            }
        };

        addMouseListener(mouseHandler);
        addMouseMotionListener(mouseHandler);
    }

    public void resetBoard() {
        Arrays.fill(board, null);

        board[idx(0, 0)] = PieceType.BLACK_ROOK;
        board[idx(0, 1)] = PieceType.BLACK_KNIGHT;
        board[idx(0, 2)] = PieceType.BLACK_BISHOP;
        board[idx(0, 3)] = PieceType.BLACK_QUEEN;
        board[idx(0, 4)] = PieceType.BLACK_KING;
        board[idx(0, 5)] = PieceType.BLACK_BISHOP;
        board[idx(0, 6)] = PieceType.BLACK_KNIGHT;
        board[idx(0, 7)] = PieceType.BLACK_ROOK;
        for (int col = 0; col < BOARD_SIZE; col++) {
            board[idx(1, col)] = PieceType.BLACK_PAWN;
        }

        for (int col = 0; col < BOARD_SIZE; col++) {
            board[idx(6, col)] = PieceType.WHITE_PAWN;
        }
        board[idx(7, 0)] = PieceType.WHITE_ROOK;
        board[idx(7, 1)] = PieceType.WHITE_KNIGHT;
        board[idx(7, 2)] = PieceType.WHITE_BISHOP;
        board[idx(7, 3)] = PieceType.WHITE_QUEEN;
        board[idx(7, 4)] = PieceType.WHITE_KING;
        board[idx(7, 5)] = PieceType.WHITE_BISHOP;
        board[idx(7, 6)] = PieceType.WHITE_KNIGHT;
        board[idx(7, 7)] = PieceType.WHITE_ROOK;

        draggedIndex = -1;
        draggedPiece = null;
        repaint();
    }

    public void switchSides() {
        flipped = !flipped;
        draggedIndex = -1;
        draggedPiece = null;
        repaint();
    }

    private void updateBoardGeometry() {
        int w = getWidth();
        int h = getHeight();
        int side = (int) (Math.min(w, h) * 0.85);
        tileSize = side / BOARD_SIZE;
        boardPixelSize = tileSize * BOARD_SIZE;
        boardX = (w - boardPixelSize) / 2;
        boardY = (h - boardPixelSize) / 2;
    }

    private int screenToBoardIndex(int x, int y) {
        updateBoardGeometry();
        if (boardPixelSize <= 0) return -1;
        if (x < boardX || x >= boardX + boardPixelSize || y < boardY || y >= boardY + boardPixelSize) {
            return -1;
        }

        int visualCol = (x - boardX) / tileSize;
        int visualRow = (y - boardY) / tileSize;

        int logicalRow = flipped ? (BOARD_SIZE - 1 - visualRow) : visualRow;
        int logicalCol = flipped ? (BOARD_SIZE - 1 - visualCol) : visualCol;

        return idx(logicalRow, logicalCol);
    }

    private Point boardIndexToScreenTopLeft(int index) {
        int logicalRow = index / BOARD_SIZE;
        int logicalCol = index % BOARD_SIZE;

        int visualRow = flipped ? (BOARD_SIZE - 1 - logicalRow) : logicalRow;
        int visualCol = flipped ? (BOARD_SIZE - 1 - logicalCol) : logicalCol;

        int x = boardX + visualCol * tileSize;
        int y = boardY + visualRow * tileSize;
        return new Point(x, y);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        updateBoardGeometry();
        if (tileSize <= 0) return;

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        BufferedImage boardImg = assets.getBoardImage();
        if (boardImg != null) {
            g2.drawImage(boardImg, boardX, boardY, boardPixelSize, boardPixelSize, this);
        } else {
            for (int r = 0; r < BOARD_SIZE; r++) {
                for (int c = 0; c < BOARD_SIZE; c++) {
                    boolean light = (r + c) % 2 == 0;
                    g2.setColor(light ? new Color(238, 238, 210) : new Color(118, 150, 86));
                    g2.fillRect(boardX + c * tileSize, boardY + r * tileSize, tileSize, tileSize);
                }
            }
        }

        int pad = Math.max(2, tileSize / 12);
        int drawSize = tileSize - 2 * pad;

        for (int i = 0; i < TILE_COUNT; i++) {
            PieceType piece = board[i];
            if (piece == null) continue;

            Point topLeft = boardIndexToScreenTopLeft(i);
            int centeredX = topLeft.x + (tileSize - drawSize) / 2;
            int centeredY = topLeft.y + (tileSize - drawSize) / 2;

            drawPiece(g2, piece, centeredX, centeredY, drawSize);
        }

        if (draggedPiece != null) {
            int x = dragX - drawSize / 2;
            int y = dragY - drawSize / 2;
            drawPiece(g2, draggedPiece, x, y, drawSize);
        }

        g2.dispose();
    }

    private void drawPiece(Graphics2D g2, PieceType type, int x, int y, int size) {
        var img = assets.getPieceImage(type);
        if (img != null) {
            g2.drawImage(img, x, y, size, size, this);
        } else {
            g2.setColor(Color.DARK_GRAY);
            g2.fillOval(x, y, size, size);
            g2.setColor(Color.WHITE);
            g2.drawString(type.name().substring(0, 2), x + size / 4, y + size / 2);
        }
    }

    private static int idx(int row, int col) {
        return row * BOARD_SIZE + col;
    }
}
