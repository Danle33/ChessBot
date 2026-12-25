package core;

import java.util.List;

public class GameRules {

    public enum Outcome {
        CHECKMATE,
        STALEMATE,
        TIMEOUT,
        RESIGNATION,
        INSUFFICIENT_MATERIAL,
        THREEFOLD_REPETITION,
        FIFTY_MOVE_RULE
    }

    private static final int[][] knightOffsets = {{-2,-1},{-2,1},{-1,-2},{-1,2},{1,-2},{1,2},{2,-1},{2,1}};
    private static final int[][] straightDirs = {{-1,0},{1,0},{0,-1},{0,1}};
    private static final int[][] diagDirs = {{-1,-1},{-1,1},{1,-1},{1,1}};

    public static Outcome evaluateOutcome(BoardState boardState, List<Move> legalMoves) {
        if (legalMoves.isEmpty()) {
            return isKingInCheck(boardState) ? Outcome.CHECKMATE : Outcome.STALEMATE;
        }
        if (threeFoldRepetition(boardState)) {
            return Outcome.THREEFOLD_REPETITION;
        }
        if (boardState.getHalfmoveClock() >= 100) {
            return Outcome.FIFTY_MOVE_RULE;
        }
        if (insufficientMaterial(boardState.getBoardNoCopy())){
            return Outcome.INSUFFICIENT_MATERIAL;
        }
        if (boardState.getWhiteNanos() <= 0 || boardState.getBlackNanos() <= 0)
            return Outcome.TIMEOUT;
        return null;
    }

    private static boolean threeFoldRepetition(BoardState boardState) {

        int plyIndex = boardState.getPlyIndex();
        int halfMoveClock = boardState.getHalfmoveClock();
        if (halfMoveClock < 8 || plyIndex < 9) return false;

        long[] keyHistory = boardState.getKeyHistory();
        int currentIdx = plyIndex - 1;
        long targetKey = keyHistory[currentIdx];
        int limit = Math.max(0, currentIdx - halfMoveClock);

        int count = 1;
        for (int i = currentIdx - 2; i >= limit; i -= 2) {
            if (keyHistory[i] == targetKey) {
                if (++count >= 3) return true;
            }
        }
        return false;
    }

    public static boolean insufficientMaterial(PieceType[] board){
        int materialPointsWhite = 0, materialPointsBlack = 0;
        PieceType pieceWhite = null, pieceBlack = null;
        int pieceWhiteIdx = -1, pieceBlackIdx = -1;

        for (int i = 0; i < 64; ++i){
            PieceType piece = board[i];

            if (piece == null) continue;

            if (piece.isWhite())
                materialPointsWhite += piece.getBaseValue();
            else
                materialPointsBlack -= piece.getBaseValue();

            if (piece.isWhite() && (piece == PieceType.WHITE_BISHOP || piece == PieceType.WHITE_KNIGHT)){
                pieceWhite = piece;
                pieceWhiteIdx = i;
            }
            if (piece.isBlack() && (piece == PieceType.BLACK_BISHOP || piece == PieceType.BLACK_KNIGHT)){
                pieceBlack = piece;
                pieceBlackIdx = i;
            }
        }

        // K vs k
        if (materialPointsWhite < 100 && materialPointsBlack < 100) return true;

        // K + B vs k
        if (materialPointsWhite == 330 && materialPointsBlack < 100 && pieceWhite == PieceType.WHITE_BISHOP) return true;
        // k + b vs K
        if (materialPointsBlack == 330 && materialPointsWhite < 100 && pieceBlack == PieceType.BLACK_BISHOP) return true;

        // K + N vs k
        if (materialPointsWhite == 330 && materialPointsBlack < 100 && pieceWhite == PieceType.WHITE_KNIGHT) return true;
        // k + n vs K
        if (materialPointsBlack == 330 && materialPointsWhite < 100 && pieceBlack == PieceType.BLACK_KNIGHT) return true;

        // K + B vs k + b and same colored bishops
        if (materialPointsWhite == 330 && materialPointsBlack == 330
                && pieceWhite == PieceType.WHITE_BISHOP && pieceBlack == PieceType.BLACK_BISHOP
                && (pieceWhiteIdx / 8 + pieceWhiteIdx % 8) % 2 == (pieceBlackIdx / 8 + pieceBlackIdx % 8) % 2) return true;

        return false;
    }

    public static boolean isKingInCheck(BoardState boardState) {
        int kingIdx = boardState.isWhiteTurn() ? boardState.getWhiteKingIdx() : boardState.getBlackKingIdx();
        return isSquareAttacked(boardState.getBoardNoCopy(), kingIdx, !boardState.isWhiteTurn());
    }

    public static boolean isSquareAttacked(PieceType[] board, int squareIdx, boolean byWhite) {
        int r = squareIdx / 8;
        int c = squareIdx % 8;

        // Pawns
        PieceType enemyPawn = byWhite ? PieceType.WHITE_PAWN : PieceType.BLACK_PAWN;
        int pawnRow = byWhite ? r + 1 : r - 1;
        if (pawnRow >= 0 && pawnRow < 8) {
            if (c > 0 && board[pawnRow * 8 + (c - 1)] == enemyPawn) return true;
            if (c < 7 && board[pawnRow * 8 + (c + 1)] == enemyPawn) return true;
        }

        // Knights
        PieceType enemyKnight = byWhite ? PieceType.WHITE_KNIGHT : PieceType.BLACK_KNIGHT;
        for (int[] d : knightOffsets) {
            int nr = r + d[0], nc = c + d[1];
            if (nr >= 0 && nr < 8 && nc >= 0 && nc < 8 && board[nr * 8 + nc] == enemyKnight) {
                return true;
            }
        }

        // King
        PieceType enemyKing = byWhite ? PieceType.WHITE_KING : PieceType.BLACK_KING;
        for (int dr = -1; dr <= 1; dr++) {
            for (int dc = -1; dc <= 1; dc++) {
                if (dr == 0 && dc == 0) continue;
                int nr = r + dr, nc = c + dc;
                if (nr >= 0 && nr < 8 && nc >= 0 && nc < 8 && board[nr * 8 + nc] == enemyKing) {
                    return true;
                }
            }
        }

        // Rooks and Queen (files)
        PieceType enemyRook = byWhite ? PieceType.WHITE_ROOK : PieceType.BLACK_ROOK;
        PieceType enemyQueen = byWhite ? PieceType.WHITE_QUEEN : PieceType.BLACK_QUEEN;
        for (int[] d : straightDirs) {
            int nr = r + d[0], nc = c + d[1];
            while (nr >= 0 && nr < 8 && nc >= 0 && nc < 8) {
                PieceType p = board[nr * 8 + nc];
                if (p != null) {
                    if (p == enemyRook || p == enemyQueen) return true;
                    break;
                }
                nr += d[0];
                nc += d[1];
            }
        }

        // Bishops and Queen (diagonals)
        PieceType enemyBishop = byWhite ? PieceType.WHITE_BISHOP : PieceType.BLACK_BISHOP;
        for (int[] d : diagDirs) {
            int nr = r + d[0], nc = c + d[1];
            while (nr >= 0 && nr < 8 && nc >= 0 && nc < 8) {
                PieceType p = board[nr * 8 + nc];
                if (p != null) {
                    if (p == enemyBishop || p == enemyQueen) return true;
                    break;
                }
                nr += d[0];
                nc += d[1];
            }
        }

        return false;
    }
}