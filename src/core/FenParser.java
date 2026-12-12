package core;

import static core.Utils.idx;

public class FenParser {

    public static String FEN_BEGIN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
    public static final String FEN_OBSERVE_1 = "rn1qkb1r/pp3ppp/2p1bp2/8/3P4/5N2/PPP2PPP/R1BQKB1R w KQkq - 0 1";
    private static final String FEN_OBSERVE_2 = "rnb1qrk1/1p1n1pp1/2p1p3/p2pP2p/2PP4/P2BBN2/2P2PPP/R2Q1RK1 w - - 0 1";
    private static final String FEN_OBSERVE_3 = "1k5r/p2r1ppp/Rnpbp3/3n1qB1/2BP4/1QP2N2/1P3PPP/5RK1 w - - 0 1";

    static {
        FEN_BEGIN = FEN_OBSERVE_3;
    }

    public static void load(BoardState boardState, String fen) {
        PieceType[] board = new PieceType[64];
        boolean[] hasMoved = new boolean[64];
        int enPassantIdx = -1;
        boolean isWhiteTurn = true;

        String[] parts = fen.trim().split("\\s+");

        // 1. Piece placement
        String[] ranks = parts[0].split("/");
        for (int row = 0; row < 8; row++) {
            int col = 0;
            for (char c : ranks[row].toCharArray()) {
                if (Character.isDigit(c)) {
                    col += c - '0';
                } else {
                    int square = idx(row, col);
                    board[square] = fenCharToPiece(c);
                    hasMoved[square] = true; // Assume every piece in a custom FEN has already moved
                    col++;
                }
            }
        }

        // 2. Active color
        if (parts.length > 1) {
            isWhiteTurn = parts[1].equals("w");
        }

        // 3. Castling rights (mark as unmoved only if allowed by FEN and on starting squares)
        if (parts.length > 2) {
            String castling = parts[2];
            if (castling.contains("K") && board[idx(7, 4)] == PieceType.WHITE_KING && board[idx(7, 7)] == PieceType.WHITE_ROOK) {
                hasMoved[idx(7, 4)] = false;
                hasMoved[idx(7, 7)] = false;
            }
            if (castling.contains("Q") && board[idx(7, 4)] == PieceType.WHITE_KING && board[idx(7, 0)] == PieceType.WHITE_ROOK) {
                hasMoved[idx(7, 4)] = false;
                hasMoved[idx(7, 0)] = false;
            }
            if (castling.contains("k") && board[idx(0, 4)] == PieceType.BLACK_KING && board[idx(0, 7)] == PieceType.BLACK_ROOK) {
                hasMoved[idx(0, 4)] = false;
                hasMoved[idx(0, 7)] = false;
            }
            if (castling.contains("q") && board[idx(0, 4)] == PieceType.BLACK_KING && board[idx(0, 0)] == PieceType.BLACK_ROOK) {
                hasMoved[idx(0, 4)] = false;
                hasMoved[idx(0, 0)] = false;
            }
        }

        // 4. En passant target square
        if (parts.length > 3 && !parts[3].equals("-")) {
            int col = Character.toLowerCase(parts[3].charAt(0)) - 'a';
            int row = 8 - (parts[3].charAt(1) - '0');
            enPassantIdx = idx(row, col);
        }

        // 5. Halfmove clock (for 50-move rule)
        int halfmoveClock = 0;
        if (parts.length > 4) {
            halfmoveClock = Integer.parseInt(parts[4]);
        }

        boardState.applyParsedState(board, hasMoved, enPassantIdx, isWhiteTurn, halfmoveClock);
    }

    private static PieceType fenCharToPiece(char c) {
        return switch (c) {
            case 'P' -> PieceType.WHITE_PAWN;
            case 'N' -> PieceType.WHITE_KNIGHT;
            case 'B' -> PieceType.WHITE_BISHOP;
            case 'R' -> PieceType.WHITE_ROOK;
            case 'Q' -> PieceType.WHITE_QUEEN;
            case 'K' -> PieceType.WHITE_KING;
            case 'p' -> PieceType.BLACK_PAWN;
            case 'n' -> PieceType.BLACK_KNIGHT;
            case 'b' -> PieceType.BLACK_BISHOP;
            case 'r' -> PieceType.BLACK_ROOK;
            case 'q' -> PieceType.BLACK_QUEEN;
            case 'k' -> PieceType.BLACK_KING;
            default -> throw new IllegalArgumentException("Unknown FEN character: " + c);
        };
    }
}