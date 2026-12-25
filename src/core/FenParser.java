package core;

import java.util.List;

import static core.Utils.idx;

public class FenParser {

    public static String FEN_BEGIN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
    public static final String FEN_OBSERVE_1 = "rn1qkb1r/pp3ppp/2p1bp2/8/3P4/5N2/PPP2PPP/R1BQKB1R w KQkq - 0 1";
    private static final String FEN_OBSERVE_2 = "rnb1qrk1/1p1n1pp1/2p1p3/p2pP2p/2PP4/P2BBN2/2P2PPP/R2Q1RK1 w - - 0 1";
    private static final String FEN_OBSERVE_3 = "1k5r/p2r1ppp/Rnpbp3/3n1qB1/2BP4/1QP2N2/1P3PPP/5RK1 w - - 0 1";

    private static final String FEN_ENDGAME_KQ_VS_K = "8/4k3/8/3K4/8/5Q2/8/8 w - - 0 1";
    private static final String FEN_ENDGAME_KR_VS_K = "8/8/4k3/8/4K3/8/8/R7 w - - 0 1";
    private static final String FEN_MATE_IN_2_BACK_RANK = "2r3k1/5ppp/8/8/8/8/3R1PPP/3R2K1 w - - 0 1";
    private static final String FEN_SMOTHERED_MATE = "5r1k/6pp/7N/8/8/1Q6/5PPP/6K1 w - - 0 1";
    private static final String FEN_PAWN_RACE = "7k/8/8/P7/7p/8/8/K7 w - - 0 1";
    private static final String FEN_PAWN_BREAKTHROUGH = "6k1/ppp5/8/PPP5/8/8/8/6K1 w - - 0 1";
    private static final String FEN_STALEMATE_TRAP = "7k/8/5KP1/8/8/8/8/8 w - - 0 1";
    private static final String FEN_POISONED_PAWN_DEFENSE = "6k1/5ppp/8/8/8/8/qP3PPP/4R1K1 b - - 0 1";

    public static final List<String> ENDGAME_FENS = List.of(
            // K+Q vs K (6)
            "8/8/4k3/8/8/2K5/8/Q7 w - - 0 1",
            "8/3k4/8/8/5K2/8/1Q6/8 w - - 0 1",
            "8/8/8/3k4/8/6K1/8/6Q1 w - - 0 1",
            "8/8/2k5/8/4K3/8/5Q2/8 w - - 0 1",
            "8/5k2/8/8/2K5/8/8/3Q4 w - - 0 1",
            "8/8/8/4k3/8/2K4Q/8/8 w - - 0 1",

            // K+R vs K (8) - najvazniji test za mop-up
            "8/8/4k3/8/4K3/8/8/R7 w - - 0 1",
            "8/3k4/8/8/5K2/8/8/7R w - - 0 1",
            "8/8/8/3k4/8/6K1/1R6/8 w - - 0 1",
            "8/8/2k5/8/8/4K3/6R1/8 w - - 0 1",
            "8/5k2/8/8/2K5/8/3R4/8 w - - 0 1",
            "8/8/8/4k3/8/1K6/8/2R5 w - - 0 1",
            "8/8/5k2/8/2K5/8/8/R7 w - - 0 1",
            "3k4/8/8/4K3/8/8/8/6R1 w - - 0 1",

            // K+R+R vs K (2)
            "8/8/4k3/8/8/4K3/8/R6R w - - 0 1",
            "8/3k4/8/8/5K2/8/1R4R1/8 w - - 0 1",

            // K+B+B vs K (2) - tezi test
            "8/8/4k3/8/4K3/8/2B2B2/8 w - - 0 1",
            "8/3k4/8/8/5K2/8/8/2B2B2 w - - 0 1",

            // K+R+B vs K (2)
            "8/8/3k4/8/5K2/8/1R6/5B2 w - - 0 1",
            "8/5k2/8/8/2K5/8/6R1/2B5 w - - 0 1"
    );


    static {
        //FEN_BEGIN = "rnb1kbnr/pppp1ppp/5q2/4p3/4P3/5Q2/PPPP1PPP/RNB1KBNR w KQkq - 2 3";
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

    public static String getFen(BoardState boardState) {
        PieceType[] board = boardState.getBoardNoCopy();
        boolean[] hasMoved = boardState.getHasMoved();
        StringBuilder sb = new StringBuilder(80);

        for (int r = 0; r < 8; r++) {
            int empty = 0;
            for (int c = 0; c < 8; c++) {
                PieceType p = board[r * 8 + c];
                if (p == null) {
                    empty++;
                } else {
                    if (empty > 0) {
                        sb.append(empty);
                        empty = 0;
                    }
                    sb.append(pieceToFenChar(p));
                }
            }
            if (empty > 0) {
                sb.append(empty);
            }
            if (r < 7) {
                sb.append('/');
            }
        }

        sb.append(' ').append(boardState.isWhiteTurn() ? 'w' : 'b').append(' ');

        int castlingStart = sb.length();
        if (board[idx(7, 4)] == PieceType.WHITE_KING && board[idx(7, 7)] == PieceType.WHITE_ROOK
                && !hasMoved[idx(7, 4)] && !hasMoved[idx(7, 7)]) {
            sb.append('K');
        }
        if (board[idx(7, 4)] == PieceType.WHITE_KING && board[idx(7, 0)] == PieceType.WHITE_ROOK
                && !hasMoved[idx(7, 4)] && !hasMoved[idx(7, 0)]) {
            sb.append('Q');
        }
        if (board[idx(0, 4)] == PieceType.BLACK_KING && board[idx(0, 7)] == PieceType.BLACK_ROOK
                && !hasMoved[idx(0, 4)] && !hasMoved[idx(0, 7)]) {
            sb.append('k');
        }
        if (board[idx(0, 4)] == PieceType.BLACK_KING && board[idx(0, 0)] == PieceType.BLACK_ROOK
                && !hasMoved[idx(0, 4)] && !hasMoved[idx(0, 0)]) {
            sb.append('q');
        }
        if (sb.length() == castlingStart) {
            sb.append('-');
        }

        sb.append(' ');
        int enPassantIdx = boardState.getEnPassantIdx();
        if (enPassantIdx == -1) {
            sb.append('-');
        } else {
            char file = (char) ('a' + (enPassantIdx % 8));
            int rank = 8 - (enPassantIdx / 8);
            sb.append(file).append(rank);
        }

        int fullmoveNumber = 1 + (boardState.getMoveHistory().size() / 2);
        sb.append(' ').append(boardState.getHalfmoveClock()).append(' ').append(fullmoveNumber);

        return sb.toString();
    }

    private static char pieceToFenChar(PieceType p) {
        return switch (p) {
            case WHITE_PAWN -> 'P';
            case WHITE_KNIGHT -> 'N';
            case WHITE_BISHOP -> 'B';
            case WHITE_ROOK -> 'R';
            case WHITE_QUEEN -> 'Q';
            case WHITE_KING -> 'K';
            case BLACK_PAWN -> 'p';
            case BLACK_KNIGHT -> 'n';
            case BLACK_BISHOP -> 'b';
            case BLACK_ROOK -> 'r';
            case BLACK_QUEEN -> 'q';
            case BLACK_KING -> 'k';
        };
    }
}