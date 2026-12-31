package core;

import java.util.ArrayList;
import java.util.List;

public class MoveGenerator {
    public enum Mode {
        OFFICIAL,
        NOISY_ONLY,
        PSEUDO_LEGAL_ONLY
    }

    private static final int[] KNIGHT_OFFSETS = {-10, -17, -15, -6, 10, 17, 15, 6};
    private static final int[] BISHOP_OFFSETS = {-9, -7, 9, 7};
    private static final int[] ROOK_OFFSETS = {-8, 1, 8, -1};
    private static final int[] QUEEN_OFFSETS = {-8, -7, 1, 9, 8, 7, -1, -9};
    private static final int[] KING_OFFSETS = {-8, -7, 1, 9, 8, 7, -1, -9};

    private MoveGenerator() {}

    public static List<Move> generateLegalMoves(BoardState boardState, Mode mode) {
        List<Move> out = new ArrayList<>(128);
        generateLegalMoves(boardState, mode, out);
        return out;
    }

    public static void generateLegalMoves(BoardState boardState, Mode mode, List<Move> legalMoves) {
        legalMoves.clear();

        PieceType[] board = boardState.getBoardNoCopy();
        boolean isWhiteTurn = boardState.isWhiteTurn();

        long myPieces = boardState.occBB[isWhiteTurn ? BoardState.ALL_WHITE_OCC_BB_IDX : BoardState.ALL_BLACK_OCC_BB_IDX];
        while (myPieces != 0L) {
            int i = Long.numberOfTrailingZeros(myPieces);
            myPieces &= (myPieces - 1); // delete least significant bit
            PieceType piece = board[i];

            if (piece == PieceType.WHITE_PAWN || piece == PieceType.BLACK_PAWN) {
                generatePseudoLegalMovesPawn(legalMoves, boardState, board, piece, i, mode);
            } else if (piece == PieceType.WHITE_KNIGHT || piece == PieceType.BLACK_KNIGHT) {
                generatePseudoLegalMovesKnight(legalMoves, board, piece, i, mode);
            } else if (piece == PieceType.WHITE_BISHOP || piece == PieceType.BLACK_BISHOP) {
                generatePseudoLegalMovesBishop(legalMoves, board, piece, i, mode);
            } else if (piece == PieceType.WHITE_ROOK || piece == PieceType.BLACK_ROOK) {
                generatePseudoLegalMovesRook(legalMoves, board, piece, i, mode);
            } else if (piece == PieceType.WHITE_QUEEN || piece == PieceType.BLACK_QUEEN) {
                generatePseudoLegalMovesQueen(legalMoves, board, piece, i, mode);
            } else if (piece == PieceType.WHITE_KING || piece == PieceType.BLACK_KING) {
                generatePseudoLegalMovesKing(legalMoves, board, piece, i, mode);

                // Handle castling
                if (mode != Mode.NOISY_ONLY) {
                    boolean[] hasMoved = boardState.getHasMoved();
                    if (!hasMoved[i]) {
                        int rookIdxRight = i + 3;
                        int rookIdxLeft = i - 4;

                        if (Utils.inBoardBounds(rookIdxRight) && ((board[rookIdxRight] == PieceType.WHITE_ROOK && piece.isWhite())
                                || (board[rookIdxRight] == PieceType.BLACK_ROOK && piece.isBlack()))) {

                            if (!hasMoved[rookIdxRight]) {
                                // Check if squares between king and rook are empty
                                if (board[i + 1] == null && board[i + 2] == null) {
                                    if (!castlingThroughCheck(boardState, i, true)) {
                                        legalMoves.add(new Move(i, i + 2, MoveType.CASTLE_SHORT));
                                    }
                                }
                            }
                        }

                        if (Utils.inBoardBounds(rookIdxLeft) && ((board[rookIdxLeft] == PieceType.WHITE_ROOK && piece.isWhite())
                                || (board[rookIdxLeft] == PieceType.BLACK_ROOK && piece.isBlack()))) {

                            if (!hasMoved[rookIdxLeft]) {
                                // Check if squares between king and rook are empty
                                if (board[i - 1] == null && board[i - 2] == null && board[i - 3] == null) {
                                    if (!castlingThroughCheck(boardState, i, false)) {
                                        legalMoves.add(new Move(i, i - 2, MoveType.CASTLE_LONG));
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (mode != Mode.PSEUDO_LEGAL_ONLY) {
            removeMovesWhoLeaveKingInCheck(boardState, legalMoves);
        }
    }

    private static void removeMovesWhoLeaveKingInCheck(BoardState boardState, List<Move> moves) {
        int writeIdx = 0;
        int size = moves.size();

        for (int readIdx = 0; readIdx < size; ++readIdx) {
            Move pseudoMove = moves.get(readIdx);
            boardState.simulateMove(pseudoMove);

            int kingIdx = boardState.isWhiteTurn()
                    ? boardState.getBlackKingIdx()
                    : boardState.getWhiteKingIdx();

            boolean legal = !GameRules.isSquareAttacked(boardState, kingIdx, boardState.isWhiteTurn());
            boardState.unsimulateMove();

            if (legal) {
                if (writeIdx != readIdx) {
                    moves.set(writeIdx, pseudoMove);
                }
                ++writeIdx;
            }
        }

        while (moves.size() > writeIdx) {
            moves.removeLast();
        }
    }

    private static void generatePseudoLegalMovesPawn(List<Move> legalMoves,
                                                     BoardState boardState, PieceType[] board,
                                                     PieceType piece, int from, Mode mode) {

        // One square forward
        if (mode != Mode.NOISY_ONLY) {
            int to = piece.isWhite() ? (from - 8) : (from + 8);
            if (Utils.inBoardBounds(to) && board[to] == null) {
                // Promotion
                if (Utils.betweenInclusive(0, to, 7) || Utils.betweenInclusive(56, to, 63)) {
                    legalMoves.add(new Move(from, to, MoveType.PROMOTION, piece.isWhite() ? PieceType.WHITE_ROOK : PieceType.BLACK_ROOK).setEating(false));
                    legalMoves.add(new Move(from, to, MoveType.PROMOTION, piece.isWhite() ? PieceType.WHITE_BISHOP : PieceType.BLACK_BISHOP).setEating(false));
                    legalMoves.add(new Move(from, to, MoveType.PROMOTION, piece.isWhite() ? PieceType.WHITE_KNIGHT : PieceType.BLACK_KNIGHT).setEating(false));
                    legalMoves.add(new Move(from, to, MoveType.PROMOTION, piece.isWhite() ? PieceType.WHITE_QUEEN : PieceType.BLACK_QUEEN).setEating(false));
                } else {
                    if (mode != Mode.NOISY_ONLY)
                        legalMoves.add(new Move(from, to).setEating(false));
                }
            }
        }

        // Diagonal capture (also include empty attacked squares during castling simulation)
        int to1 = piece.isWhite() ? (from - 9) : (from + 9);
        int to2 = piece.isWhite() ? (from - 7) : (from + 7);

        if (Utils.inBoardBounds(to1)
                && !overflowPawn(from, to1)
                && ((board[to1] != null && board[to1].getColor() != piece.getColor()))) {

            if (Utils.betweenInclusive(0, to1, 7) || Utils.betweenInclusive(56, to1, 63)) {
                legalMoves.add(new Move(from, to1, MoveType.CAPTURE_AND_PROMOTION, piece.isWhite() ? PieceType.WHITE_ROOK : PieceType.BLACK_ROOK));
                legalMoves.add(new Move(from, to1, MoveType.CAPTURE_AND_PROMOTION, piece.isWhite() ? PieceType.WHITE_BISHOP : PieceType.BLACK_BISHOP));
                legalMoves.add(new Move(from, to1, MoveType.CAPTURE_AND_PROMOTION, piece.isWhite() ? PieceType.WHITE_KNIGHT : PieceType.BLACK_KNIGHT));
                legalMoves.add(new Move(from, to1, MoveType.CAPTURE_AND_PROMOTION, piece.isWhite() ? PieceType.WHITE_QUEEN : PieceType.BLACK_QUEEN));
            } else {
                legalMoves.add(new Move(from, to1, MoveType.CAPTURE));
            }
        }

        if (Utils.inBoardBounds(to2)
                && !overflowPawn(from, to2)
                && ((board[to2] != null && board[to2].getColor() != piece.getColor()))) {

            if (Utils.betweenInclusive(0, to2, 7) || Utils.betweenInclusive(56, to2, 63)) {
                legalMoves.add(new Move(from, to2, MoveType.CAPTURE_AND_PROMOTION, piece.isWhite() ? PieceType.WHITE_ROOK : PieceType.BLACK_ROOK));
                legalMoves.add(new Move(from, to2, MoveType.CAPTURE_AND_PROMOTION, piece.isWhite() ? PieceType.WHITE_BISHOP : PieceType.BLACK_BISHOP));
                legalMoves.add(new Move(from, to2, MoveType.CAPTURE_AND_PROMOTION, piece.isWhite() ? PieceType.WHITE_KNIGHT : PieceType.BLACK_KNIGHT));
                legalMoves.add(new Move(from, to2, MoveType.CAPTURE_AND_PROMOTION, piece.isWhite() ? PieceType.WHITE_QUEEN : PieceType.BLACK_QUEEN));
            } else {
                legalMoves.add(new Move(from, to2, MoveType.CAPTURE));
            }
        }

        // En passant capture
        int enPassantIdx = boardState.getEnPassantIdx();
        if (enPassantIdx != -1) {
            int opponentPawnIdx = piece.isWhite() ? (enPassantIdx + 8) : (enPassantIdx - 8);

            if (from + 1 == opponentPawnIdx && !overflowPawn(from, enPassantIdx)) {
                legalMoves.add(new Move(from, enPassantIdx, MoveType.EN_PASSANT_CAPTURE));
            }
            if (from - 1 == opponentPawnIdx && !overflowPawn(from, enPassantIdx)) {
                legalMoves.add(new Move(from, enPassantIdx, MoveType.EN_PASSANT_CAPTURE));
            }
        }

        // Starting rank two squares forward
        if (mode != Mode.NOISY_ONLY) {
            if ((piece.isWhite() && Utils.betweenInclusive(48, from, 55))
                    || (piece.isBlack() && Utils.betweenInclusive(8, from, 15))) {

                if (board[from + (piece.isWhite() ? -8 : 8)] == null && board[from + (piece.isWhite() ? -16 : 16)] == null) {
                    legalMoves.add(new Move(from, from + (piece.isWhite() ? -16 : 16), MoveType.PAWN_2_SQUARES).setEating(false));
                }
            }
        }
    }

    private static boolean overflowPawn(int from, int to) {
        // Only called while capturing
        int fromRow = from / 8, fromCol = from % 8;
        int toRow = to / 8, toCol = to % 8;

        int rowDiff = Math.abs(fromRow - toRow), colDiff = Math.abs(fromCol - toCol);
        return !(rowDiff == 1 && colDiff == 1);
    }

    private static void generatePseudoLegalMovesKnight(List<Move> legalMoves, PieceType[] board, PieceType piece, int from, Mode mode) {
        for (int offset : KNIGHT_OFFSETS) {
            int to = from + offset;
            if (Utils.inBoardBounds(to) && !overflowKnight(from, to)) {
                if (board[to] == null) {
                    if (mode != Mode.NOISY_ONLY)
                        legalMoves.add(new Move(from, to));
                } else if (piece.getColor() != board[to].getColor()) {
                    legalMoves.add(new Move(from, to, MoveType.CAPTURE));
                }
            }
        }
    }

    private static boolean overflowKnight(int from, int to) {
        int fromRow = from / 8, fromCol = from % 8;
        int toRow = to / 8, toCol = to % 8;

        int rowDiff = Math.abs(fromRow - toRow), colDiff = Math.abs(fromCol - toCol);
        return !((rowDiff == 2 && colDiff == 1) || (rowDiff == 1 && colDiff == 2));
    }

    private static void generatePseudoLegalMovesBishop(List<Move> legalMoves, PieceType[] board, PieceType piece, int from, Mode mode) {
        for (int offset : BISHOP_OFFSETS) {
            int prev = from;
            for (int mul = 1; mul <= 7; ++mul) {
                int to = prev + offset;

                if (!Utils.inBoardBounds(to) || overflowBishop(prev, to))
                    break;

                if (board[to] != null) {
                    if (piece.getColor() != board[to].getColor()) {
                        legalMoves.add(new Move(from, to, MoveType.CAPTURE));
                    }
                    break;
                } else {
                    if (mode != Mode.NOISY_ONLY)
                        legalMoves.add(new Move(from, to));
                }

                prev = to;
            }
        }
    }

    private static boolean overflowBishop(int from, int to) {
        int fromRow = from / 8, fromCol = from % 8;
        int toRow = to / 8, toCol = to % 8;

        int rowDiff = Math.abs(fromRow - toRow), colDiff = Math.abs(fromCol - toCol);
        return !(rowDiff == 1 && colDiff == 1);
    }

    private static void generatePseudoLegalMovesRook(List<Move> legalMoves, PieceType[] board, PieceType piece, int from, Mode mode) {
        for (int offset : ROOK_OFFSETS) {
            int prev = from;
            for (int mul = 1; mul <= 7; ++mul) {
                int to = prev + offset;

                if (!Utils.inBoardBounds(to) || overflowRook(prev, to))
                    break;

                if (board[to] != null) {
                    if (piece.getColor() != board[to].getColor()) {
                        legalMoves.add(new Move(from, to, MoveType.CAPTURE));
                    }
                    break;
                } else {
                    if (mode != Mode.NOISY_ONLY)
                        legalMoves.add(new Move(from, to));
                }

                prev = to;
            }
        }
    }

    private static boolean overflowRook(int from, int to) {
        int fromRow = from / 8, fromCol = from % 8;
        int toRow = to / 8, toCol = to % 8;

        int rowDiff = Math.abs(fromRow - toRow), colDiff = Math.abs(fromCol - toCol);
        return !((rowDiff == 1 && colDiff == 0) || (rowDiff == 0 && colDiff == 1));
    }

    private static void generatePseudoLegalMovesQueen(List<Move> legalMoves, PieceType[] board, PieceType piece, int from, Mode mode) {
        for (int offset : QUEEN_OFFSETS) {
            int prev = from;
            for (int mul = 1; mul <= 7; ++mul) {
                int to = prev + offset;

                if (!Utils.inBoardBounds(to) || overflowQueen(prev, to))
                    break;

                if (board[to] != null) {
                    if (piece.getColor() != board[to].getColor()) {
                        legalMoves.add(new Move(from, to, MoveType.CAPTURE));
                    }
                    break;
                } else {
                    if (mode != Mode.NOISY_ONLY)
                        legalMoves.add(new Move(from, to));
                }

                prev = to;
            }
        }
    }

    private static boolean overflowQueen(int from, int to) {
        int fromRow = from / 8, fromCol = from % 8;
        int toRow = to / 8, toCol = to % 8;

        int rowDiff = Math.abs(fromRow - toRow), colDiff = Math.abs(fromCol - toCol);
        return !((rowDiff == 1 && colDiff == 0) || (rowDiff == 0 && colDiff == 1) || (rowDiff == 1 && colDiff == 1));
    }

    private static void generatePseudoLegalMovesKing(List<Move> legalMoves, PieceType[] board, PieceType piece, int from, Mode mode) {
        for (int offset : KING_OFFSETS) {
            int to = from + offset;

            if (!Utils.inBoardBounds(to) || overflowKing(from, to))
                continue;

            if (board[to] != null) {
                if (piece.getColor() != board[to].getColor()) {
                    legalMoves.add(new Move(from, to, MoveType.CAPTURE));
                }
            } else {
                if (mode != Mode.NOISY_ONLY)
                    legalMoves.add(new Move(from, to));
            }
        }
    }

    private static boolean overflowKing(int from, int to) {
        int fromRow = from / 8, fromCol = from % 8;
        int toRow = to / 8, toCol = to % 8;

        int rowDiff = Math.abs(fromRow - toRow), colDiff = Math.abs(fromCol - toCol);
        return !((rowDiff == 1 && colDiff == 0) || (rowDiff == 0 && colDiff == 1) || (rowDiff == 1 && colDiff == 1));
    }

    private static boolean castlingThroughCheck(BoardState boardState, int from, boolean castleShort) {
        boolean byWhite = !boardState.isWhiteTurn();
        int step = castleShort ? 1 : -1;

        return GameRules.isSquareAttacked(boardState, from, byWhite)
                || GameRules.isSquareAttacked(boardState, from + step, byWhite)
                || GameRules.isSquareAttacked(boardState, from + 2 * step, byWhite);
    }
}