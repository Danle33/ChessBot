package core;

import java.util.SplittableRandom;

import static core.Utils.idx;

public class Zobrist {
    private static final SplittableRandom random = new SplittableRandom(42);

    public static long[][] PIECE_KEYS = new long[12][64];

    public static long BLACK_TO_MOVE_KEY = random.nextLong();

    public static long K_CASTLING_ALLOWED_KEY = random.nextLong();
    public static long Q_CASTLING_ALLOWED_KEY = random.nextLong();
    public static long k_CASTLING_ALLOWED_KEY = random.nextLong();
    public static long q_CASTLING_ALLOWED_KEY = random.nextLong();

    public static long[] EN_PASSANT_FILE_KEY = new long[8];

    static {
        for (int i = 0; i < 12; ++i)
            for (int j = 0; j < 64; ++j){
                PIECE_KEYS[i][j] = random.nextLong();
            }

        for (int i = 0; i < 8; ++i)
            EN_PASSANT_FILE_KEY[i] = random.nextLong();
    }

    public static long getPositionKey(BoardState boardState){
        PieceType[] board = boardState.getBoardNoCopy();
        boolean[] hasMoved = boardState.getHasMoved();
        long key = 0L;

        for (int i = 0; i < 64; ++i){
            PieceType piece = board[i];

            if (piece == null) continue;

            key ^= getPieceKey(piece, i);
        }

        if (!boardState.isWhiteTurn()) key ^= BLACK_TO_MOVE_KEY;

        if (board[idx(7, 4)] == PieceType.WHITE_KING && board[idx(7, 7)] == PieceType.WHITE_ROOK) {
            if (!hasMoved[idx(7, 4)] && !hasMoved[idx(7, 7)])
                key ^= K_CASTLING_ALLOWED_KEY;
        }
        if (board[idx(7, 4)] == PieceType.WHITE_KING && board[idx(7, 0)] == PieceType.WHITE_ROOK) {
            if (!hasMoved[idx(7, 4)] && !hasMoved[idx(7, 0)])
                key ^= Q_CASTLING_ALLOWED_KEY;
        }
        if (board[idx(0, 4)] == PieceType.BLACK_KING && board[idx(0, 7)] == PieceType.BLACK_ROOK) {
            if (!hasMoved[idx(0, 4)] && !hasMoved[idx(0, 7)])
                key ^= k_CASTLING_ALLOWED_KEY;
        }
        if (board[idx(0, 4)] == PieceType.BLACK_KING && board[idx(0, 0)] == PieceType.BLACK_ROOK) {
            if (!hasMoved[idx(0, 4)] && !hasMoved[idx(0, 0)])
                key ^= q_CASTLING_ALLOWED_KEY;
        }

        int enPassantIdx = boardState.getEnPassantIdx();
        if (enPassantIdx != -1)
            key ^= EN_PASSANT_FILE_KEY[enPassantIdx % 8];

        return key;
    }

    public static long getPieceKey(PieceType piece, int boardIdx){
        int pieceIdx = -1;
        switch (piece){
            case WHITE_ROOK -> pieceIdx = 0;
            case WHITE_KNIGHT -> pieceIdx = 1;
            case WHITE_BISHOP -> pieceIdx = 2;
            case WHITE_QUEEN -> pieceIdx = 3;
            case WHITE_KING -> pieceIdx = 4;
            case WHITE_PAWN -> pieceIdx = 5;
            case BLACK_ROOK -> pieceIdx = 6;
            case BLACK_KNIGHT -> pieceIdx = 7;
            case BLACK_BISHOP -> pieceIdx = 8;
            case BLACK_QUEEN -> pieceIdx = 9;
            case BLACK_KING -> pieceIdx = 10;
            case BLACK_PAWN -> pieceIdx = 11;
            default -> throw new IllegalArgumentException("Invalid piece");
        }

        return PIECE_KEYS[pieceIdx][boardIdx];
    }

    public static long applyMove(long oldKey, PieceType movingPiece, Move move, PieceType dyingPiece, int dyingPieceIdx){
        long key = oldKey ^ getPieceKey(movingPiece, move.from()) ^ getPieceKey(movingPiece, move.to());
        if (dyingPiece != null && dyingPieceIdx != -1) key ^= getPieceKey(dyingPiece, dyingPieceIdx);

        return key;
    }
}
