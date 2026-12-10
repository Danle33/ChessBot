package swingGUI;

import Driver.Controller;
import core.BoardState;
import core.Move;
import core.MoveType;
import core.PieceType;
import core.Utils;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;

import static core.Utils.*;

public class BoardPanel extends JPanel {

    private Controller controller;

    private final AssetStore assets;
    private PieceType[] board = null; // local UI board, gets swapped with the boardState official one after every move

    private java.util.List<Integer> availableMoves = null;

    private boolean flipped = false; // false = white down, true = black down

    // Drag state
    private int draggedIdx = -1;
    private PieceType draggedPiece = null;
    private int dragX = 0;
    private int dragY = 0;

    private int boardX = 0;
    private int boardY = 0;
    private int boardPixelSize = 0;
    private int tileSize = 0;

    public BoardPanel(AssetStore assets, Controller controller) {

        this.controller = controller;
        this.board = controller.getBoardState().getBoard();

        this.assets = assets;
        setOpaque(false);
        resetBoard();

        MouseAdapter mouseHandler = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (!SwingUtilities.isLeftMouseButton(e)) return;

                if (controller.getBoardState().terminalPosition()) return;
                if (controller.getBoardState().isBotThinking()) return;

                int idx = screenToBoardIndex(e.getX(), e.getY());
                if (idx != -1 && board[idx] != null) {
                    draggedIdx = idx;
                    draggedPiece = board[idx];
                    board[idx] = null;
                    dragX = e.getX();
                    dragY = e.getY();

                    fetchAvailableMoves();

                    repaint();
                }
                else {
                    availableMoves = null;
                    repaint();
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (controller.getBoardState().getOutcome() != null)
                    return;
                if (draggedPiece == null) return;
                dragX = e.getX();
                dragY = e.getY();
                repaint();
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (controller.getBoardState().getOutcome() != null)
                    return;
                if (draggedPiece == null) return;

                int targetIdx = screenToBoardIndex(e.getX(), e.getY());
                if (targetIdx != -1 && targetIdx != draggedIdx) {
                    BoardState boardState = controller.getBoardState();

                    java.util.List<Move> wantedMoves = boardState.checkMove(draggedIdx, targetIdx);

                    if (wantedMoves != null && !wantedMoves.isEmpty()) {
                        if (wantedMoves.size() == 1){
                            boardState.playMove(wantedMoves.getFirst(), false);
                            availableMoves = null;
                            board = boardState.getBoard();
                        }
                        else {
                            // Promotion
                            boolean isWhite = draggedPiece.isWhite();
                            String[] options = {"Queen", "Rook", "Bishop", "Knight"};
                            int choice = JOptionPane.showOptionDialog(
                                    BoardPanel.this,
                                    "Choose promoting piece:",
                                    "Promotion",
                                    JOptionPane.DEFAULT_OPTION,
                                    JOptionPane.PLAIN_MESSAGE,
                                    null,
                                    options,
                                    options[0]
                            );

                            PieceType targetPromo = switch (choice) {
                                case 1 -> isWhite ? PieceType.WHITE_ROOK : PieceType.BLACK_ROOK;
                                case 2 -> isWhite ? PieceType.WHITE_BISHOP : PieceType.BLACK_BISHOP;
                                case 3 -> isWhite ? PieceType.WHITE_KNIGHT : PieceType.BLACK_KNIGHT;
                                default -> isWhite ? PieceType.WHITE_QUEEN : PieceType.BLACK_QUEEN;
                            };

                            Move chosenMove = wantedMoves.getFirst();
                            for (Move m : wantedMoves) {
                                if (m.pieceTypePromotion() == targetPromo) {
                                    chosenMove = m;
                                    break;
                                }
                            }

                            boardState.playMove(chosenMove, false);
                            availableMoves = null;
                            board = boardState.getBoard();

                        }

                    }
                    else {
                        board = boardState.getBoard(); // retrieve an official board state
                    }
                } else if (draggedIdx != -1) {
                    // Pusteno van table ili vraceno na isto polje: nije odigran novi potez
                    board[draggedIdx] = draggedPiece;
                }

                draggedIdx = -1;
                draggedPiece = null;
                repaint();
            }
        };

        addMouseListener(mouseHandler);
        addMouseMotionListener(mouseHandler);
    }

    public void fetchBoard(){
        board = controller.getBoardState().getBoard();
        repaint();
    }

    private void fetchAvailableMoves() {
        availableMoves = controller.getBoardState().getAvailableMoves(draggedIdx);
    }

    public void resetBoard() {
        fetchBoard();
        draggedIdx = -1;
        draggedPiece = null;
        availableMoves = null;
        repaint();
    }

    public void flip() {
        flipped = !flipped;
        draggedIdx = -1;
        draggedPiece = null;
        repaint();
    }

    private void updateBoardGeometry() {
        int w = getWidth();
        int h = getHeight();
        int side = (int) (Math.min(w, h) * 0.85);
        tileSize = side / 8;
        boardPixelSize = tileSize * 8;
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

        int logicalRow = flipped ? (8 - 1 - visualRow) : visualRow;
        int logicalCol = flipped ? (8 - 1 - visualCol) : visualCol;

        return idx(logicalRow, logicalCol);
    }

    private Point boardIndexToScreenTopLeft(int index) {
        int logicalRow = index / 8;
        int logicalCol = index % 8;

        int visualRow = flipped ? (8 - 1 - logicalRow) : logicalRow;
        int visualCol = flipped ? (8 - 1 - logicalCol) : logicalCol;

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
            for (int r = 0; r < 8; r++) {
                for (int c = 0; c < 8; c++) {
                    boolean light = (r + c) % 2 == 0;
                    g2.setColor(light ? new Color(238, 238, 210) : new Color(118, 150, 86));
                    g2.fillRect(boardX + c * tileSize, boardY + r * tileSize, tileSize, tileSize);
                }
            }
        }

        int pad = Math.max(2, tileSize / 12);
        int drawSize = tileSize - 3 * pad;

        if (availableMoves != null && !availableMoves.isEmpty())
            drawAvailableMoves(g2, drawSize / 3);

        for (int i = 0; i < 64; i++) {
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

    private void drawAvailableMoves(Graphics2D g2, int drawSize) {

        for (Integer to : availableMoves){
            Point topLeft = boardIndexToScreenTopLeft(to);
            int centeredX = topLeft.x + (tileSize - drawSize) / 2;
            int centeredY = topLeft.y + (tileSize - drawSize) / 2;
            if (board[to] != null) {
                g2.setColor(new Color(255, 255, 0, 16));
                g2.fillRect(topLeft.x, topLeft.y, tileSize, tileSize);
            }
            else {
                g2.setColor(Color.BLACK);
                g2.fillOval(centeredX, centeredY, drawSize, drawSize);
            }
        }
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
}
