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

    private static final long[] WHITE_PAWN_ATTACKERS = new long[64];
    private static final long[] BLACK_PAWN_ATTACKERS = new long[64];
    private static final long[] KNIGHT_ATTACKS = new long[64];
    private static final long[] KING_ATTACKS = new long[64];

    private static final long[] RAY_NW = new long[64];
    private static final long[] RAY_N = new long[64];
    private static final long[] RAY_NE = new long[64];
    private static final long[] RAY_E = new long[64];
    private static final long[] RAY_SE = new long[64];
    private static final long[] RAY_S = new long[64];
    private static final long[] RAY_SW = new long[64];
    private static final long[] RAY_W = new long[64];

    private static final long[] ROOK_MASK = new long[64];
    private static final long[] BISHOP_MASK = new long[64];

    static {
        int[][] knightOffsets = {{-2,-1},{-2,1},{-1,-2},{-1,2},{1,-2},{1,2},{2,-1},{2,1}};
        int[][] kingOffsets = {{-1,-1},{-1,0},{-1,1},{0,-1},{0,1},{1,-1},{1,0},{1,1}};

        for (int sq = 0; sq < 64; ++sq) {
            int r = sq / 8;
            int c = sq % 8;

            if (r + 1 < 8) {
                if (c - 1 >= 0) WHITE_PAWN_ATTACKERS[sq] |= (1L << ((r + 1) * 8 + (c - 1)));
                if (c + 1 < 8)  WHITE_PAWN_ATTACKERS[sq] |= (1L << ((r + 1) * 8 + (c + 1)));
            }
            if (r - 1 >= 0) {
                if (c - 1 >= 0) BLACK_PAWN_ATTACKERS[sq] |= (1L << ((r - 1) * 8 + (c - 1)));
                if (c + 1 < 8)  BLACK_PAWN_ATTACKERS[sq] |= (1L << ((r - 1) * 8 + (c + 1)));
            }

            for (int[] d : knightOffsets) {
                int nr = r + d[0], nc = c + d[1];
                if (nr >= 0 && nr < 8 && nc >= 0 && nc < 8) {
                    KNIGHT_ATTACKS[sq] |= (1L << (nr * 8 + nc));
                }
            }

            for (int[] d : kingOffsets) {
                int nr = r + d[0], nc = c + d[1];
                if (nr >= 0 && nr < 8 && nc >= 0 && nc < 8) {
                    KING_ATTACKS[sq] |= (1L << (nr * 8 + nc));
                }
            }

            // Rays
            for (int i = 1; i < 8; ++i) {
                if (r - i >= 0 && c - i >= 0) RAY_NW[sq] |= (1L << ((r - i) * 8 + (c - i)));
                if (r - i >= 0)               RAY_N[sq]  |= (1L << ((r - i) * 8 + c));
                if (r - i >= 0 && c + i < 8)  RAY_NE[sq] |= (1L << ((r - i) * 8 + (c + i)));
                if (c + i < 8)                RAY_E[sq]  |= (1L << (r * 8 + (c + i)));
                if (r + i < 8  && c + i < 8)  RAY_SE[sq] |= (1L << ((r + i) * 8 + (c + i)));
                if (r + i < 8)                RAY_S[sq]  |= (1L << ((r + i) * 8 + c));
                if (r + i < 8  && c - i >= 0) RAY_SW[sq] |= (1L << ((r + i) * 8 + (c - i)));
                if (c - i >= 0)               RAY_W[sq]  |= (1L << (r * 8 + (c - i)));
            }

            ROOK_MASK[sq] = RAY_N[sq]  | RAY_S[sq]  | RAY_W[sq]  | RAY_E[sq];
            BISHOP_MASK[sq] = RAY_NW[sq] | RAY_NE[sq] | RAY_SW[sq] | RAY_SE[sq];
        }
    }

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
        if (insufficientMaterial(boardState.getBoardNoCopy())) {
            return Outcome.INSUFFICIENT_MATERIAL;
        }
        if (boardState.getWhiteNanos() <= 0 || boardState.getBlackNanos() <= 0) {
            return Outcome.TIMEOUT;
        }
        return null;
    }

    // AKA 2-fold repetition
    public static boolean isRepetition(BoardState boardState) {
        int plyIndex = boardState.getPlyIndex();
        int halfMoveClock = boardState.getHalfmoveClock();
        if (halfMoveClock < 4 || plyIndex < 5) return false;

        long[] keyHistory = boardState.getKeyHistory();
        int currentIdx = plyIndex - 1;
        long targetKey = keyHistory[currentIdx];
        int limit = Math.max(0, currentIdx - halfMoveClock);

        for (int i = currentIdx - 2; i >= limit; i -= 2) {
            if (keyHistory[i] == targetKey) {
                return true;
            }
        }
        return false;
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

    public static boolean insufficientMaterial(PieceType[] board) {
        int materialPointsWhite = 0, materialPointsBlack = 0;
        PieceType pieceWhite = null, pieceBlack = null;
        int pieceWhiteIdx = -1, pieceBlackIdx = -1;

        for (int i = 0; i < 64; ++i) {
            PieceType piece = board[i];
            if (piece == null) continue;

            if (piece.isWhite())
                materialPointsWhite += piece.getBaseValue();
            else
                materialPointsBlack -= piece.getBaseValue();

            if (piece.isWhite() && (piece == PieceType.WHITE_BISHOP || piece == PieceType.WHITE_KNIGHT)) {
                pieceWhite = piece;
                pieceWhiteIdx = i;
            }
            if (piece.isBlack() && (piece == PieceType.BLACK_BISHOP || piece == PieceType.BLACK_KNIGHT)) {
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
        if (materialPointsWhite == 320 && materialPointsBlack < 100 && pieceWhite == PieceType.WHITE_KNIGHT) return true;
        // k + n vs K
        if (materialPointsBlack == 320 && materialPointsWhite < 100 && pieceBlack == PieceType.BLACK_KNIGHT) return true;

        // K + B vs k + b and same colored bishops
        if (materialPointsWhite == 330 && materialPointsBlack == 330
                && pieceWhite == PieceType.WHITE_BISHOP && pieceBlack == PieceType.BLACK_BISHOP
                && (pieceWhiteIdx / 8 + pieceWhiteIdx % 8) % 2 == (pieceBlackIdx / 8 + pieceBlackIdx % 8) % 2) return true;

        return false;
    }

    public static boolean isKingInCheck(BoardState boardState) {
        int kingIdx = boardState.isWhiteTurn() ? boardState.getWhiteKingIdx() : boardState.getBlackKingIdx();
        return isSquareAttacked(boardState, kingIdx, !boardState.isWhiteTurn());
    }

    public static boolean isSquareAttacked(BoardState boardState, int squareIdx, boolean byWhite) {
        long[] bb = boardState.piecesBB;

        // Pawns
        if (byWhite) {
            if ((WHITE_PAWN_ATTACKERS[squareIdx] & bb[BoardState.WHITE_PAWNS_BB_IDX]) != 0L) return true;
        } else {
            if ((BLACK_PAWN_ATTACKERS[squareIdx] & bb[BoardState.BLACK_PAWNS_BB_IDX]) != 0L) return true;
        }

        // Knights
        if ((KNIGHT_ATTACKS[squareIdx] &
                bb[byWhite ? BoardState.WHITE_KNIGHTS_BB_IDX : BoardState.BLACK_KNIGHTS_BB_IDX]) != 0L) {
            return true;
        }

        // King
        if ((KING_ATTACKS[squareIdx] &
                bb[byWhite ? BoardState.WHITE_KINGS_BB_IDX : BoardState.BLACK_KINGS_BB_IDX]) != 0L) {
            return true;
        }

        long occ = boardState.occBB[BoardState.COMBINED_OCC_BB_IDX];
        long enemyQueens = bb[byWhite ? BoardState.WHITE_QUEENS_BB_IDX : BoardState.BLACK_QUEENS_BB_IDX];

        // Rooks and queens (files)
        long enemyRQ = bb[byWhite ? BoardState.WHITE_ROOKS_BB_IDX : BoardState.BLACK_ROOKS_BB_IDX] | enemyQueens;
        if ((ROOK_MASK[squareIdx] & enemyRQ) != 0L) {
            if (hitNegRay(RAY_N[squareIdx], occ, enemyRQ)) return true;
            if (hitNegRay(RAY_W[squareIdx], occ, enemyRQ)) return true;
            if (hitPosRay(RAY_S[squareIdx], occ, enemyRQ)) return true;
            if (hitPosRay(RAY_E[squareIdx], occ, enemyRQ)) return true;
        }

        // Bishops and queens (diags)
        long enemyBQ = bb[byWhite ? BoardState.WHITE_BISHOPS_BB_IDX : BoardState.BLACK_BISHOPS_BB_IDX] | enemyQueens;
        if ((BISHOP_MASK[squareIdx] & enemyBQ) != 0L) {
            if (hitNegRay(RAY_NW[squareIdx], occ, enemyBQ)) return true;
            if (hitNegRay(RAY_NE[squareIdx], occ, enemyBQ)) return true;
            if (hitPosRay(RAY_SW[squareIdx], occ, enemyBQ)) return true;
            if (hitPosRay(RAY_SE[squareIdx], occ, enemyBQ)) return true;
        }

        return false;
    }

    private static boolean hitNegRay(long ray, long occ, long attackers) {
        long blockers = ray & occ;
        if (blockers == 0L) return false;
        int closest = 63 - Long.numberOfLeadingZeros(blockers);
        return ((1L << closest) & attackers) != 0L;
    }

    private static boolean hitPosRay(long ray, long occ, long attackers) {
        long blockers = ray & occ;
        if (blockers == 0L) return false;
        int closest = Long.numberOfTrailingZeros(blockers);
        return ((1L << closest) & attackers) != 0L;
    }
}