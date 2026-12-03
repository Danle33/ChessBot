package core;

import java.util.ArrayList;
import java.util.List;

public class MoveGenerator {
    public static List<Move> generateLegalMoves(PieceType[] board, boolean isWhiteTurn){
        List<Move> legalMoves = new ArrayList<>();

        for (int i = 0; i < 64; ++i) {
            PieceType piece = board[i];

            if (piece == null || (isWhiteTurn ? piece.isBlack() : piece.isWhite())) {
                continue;
            }

            if (piece == PieceType.WHITE_PAWN || piece == PieceType.BLACK_PAWN){
                legalMoves.addAll(generateLegalMovesPawn(board, piece, i));
            }
            else if (piece == PieceType.WHITE_KNIGHT || piece == PieceType.BLACK_KNIGHT){
                legalMoves.addAll(generateLegalMovesKnight(board, piece, i));
            }
            else if (piece == PieceType.WHITE_BISHOP || piece == PieceType.BLACK_BISHOP){
                legalMoves.addAll(generateLegalMovesBishop(board, piece, i));
            }
            else if (piece == PieceType.WHITE_ROOK || piece == PieceType.BLACK_ROOK){
                legalMoves.addAll(generateLegalMovesRook(board, piece, i));
            }
            else if (piece == PieceType.WHITE_QUEEN || piece == PieceType.BLACK_QUEEN){
                legalMoves.addAll(generateLegalMovesQueen(board, piece, i));
            }
            else if (piece == PieceType.WHITE_KING || piece == PieceType.BLACK_KING){
                legalMoves.addAll(generateLegalMovesKing(board, piece, i));
            }
        }

        return legalMoves;
    }

    private static List<Move> generateLegalMovesPawn(PieceType[] board, PieceType piece, int from){
        List<Move> legalMoves = new ArrayList<>();

        // one square forward
        int to = (piece.isWhite() ? (from - 8) : (from + 8));
        if (Utils.inBoardBounds(to) && board[to] == null) {
            legalMoves.add(new Move(from, to));
        }

        // diagonal capture
        int to1 = (piece.isWhite() ? (from - 9) : (from + 9));
        int to2 = (piece.isWhite() ? (from - 7) : (from + 7));

        if (Utils.inBoardBounds(to1)
                && !overflowPawn(from, to1)
                && board[to1] != null
                && board[to1].getColor() != piece.getColor()) {
            legalMoves.add(new Move(from, to1));
        }

        if (Utils.inBoardBounds(to2)
                && !overflowPawn(from, to2)
                && board[to2] != null
                && board[to2].getColor() != piece.getColor()) {
            legalMoves.add(new Move(from, to2));
        }

        // Starting rank two squares forward
        if ((piece.isWhite() && Utils.betweenInclusive(48, from, 55))
            || (piece.isBlack() && Utils.betweenInclusive(8, from, 15))) {

            if (board[from + (piece.isWhite() ? -8 : 8)] == null && board[from + (piece.isWhite() ? -16 : 16)] == null){
                legalMoves.add(new Move(from, from + (piece.isWhite() ? -16 : 16)));
            }
        }

        return legalMoves;
    }

    private static boolean overflowPawn(int from, int to) {
        assert (Utils.inBoardBounds(from));
        assert (Utils.inBoardBounds(to));

        int fromRow = from / 8, fromCol = from % 8;
        int toRow = to / 8, toCol = to % 8;

        int rowDiff = Math.abs(fromRow - toRow), colDiff = Math.abs(fromCol - toCol);
        return !(rowDiff == 1 && colDiff == 1);
    }

    private static List<Move> generateLegalMovesKnight(PieceType[] board, PieceType piece, int from){
        List<Move> legalMoves = new ArrayList<>();

        int[] tos = new int[8];
        tos[0] = (from - 8 - 2);
        tos[1] = (from - 16 - 1);
        tos[2] = (from - 16 + 1);
        tos[3] = (from - 8 + 2);
        tos[4] = (from + 8 + 2);
        tos[5] = (from + 16 + 1);
        tos[6] = (from + 16 - 1);
        tos[7] = (from + 8 - 2);

        for (Integer to : tos){
            if (Utils.inBoardBounds(to) && !overflowKnight(from, to)) {
                if (board[to] == null || (board[to] != null && piece.getColor() != board[to].getColor())){
                    legalMoves.add(new Move(from, to));
                }
            }
        }

        return legalMoves;
    }

    private static boolean overflowKnight(int from, int to) {
        assert (Utils.inBoardBounds(from));
        assert (Utils.inBoardBounds(to));

        int fromRow = from / 8, fromCol = from % 8;
        int toRow = to / 8, toCol = to % 8;

        int rowDiff = Math.abs(fromRow - toRow), colDiff = Math.abs(fromCol - toCol);
        return !((rowDiff == 2 && colDiff == 1) || (rowDiff == 1 && colDiff == 2));
    }

    private static List<Move> generateLegalMovesBishop(PieceType[] board, PieceType piece, int from){
        List<Move> legalMoves = new ArrayList<>();

        int[] offsets = new int[]{-9, -7, 9, 7};
        for (int offset : offsets) {
            int prev = from;
            for (int mul = 1; mul <= 7; ++mul) {
                int to = prev + offset;

                if (!Utils.inBoardBounds(to) || overflowBishop(prev, to))
                    break;

                if (board[to] != null){
                    if (piece.getColor() != board[to].getColor()) {
                        legalMoves.add(new Move(from, to));
                    }
                    break;
                }
                else {
                    legalMoves.add(new Move(from, to));
                }

                prev = to;
            }
        }

        return legalMoves;
    }

    private static boolean overflowBishop(int from, int to) {
        assert (Utils.inBoardBounds(from));
        assert (Utils.inBoardBounds(to));

        int fromRow = from / 8, fromCol = from % 8;
        int toRow = to / 8, toCol = to % 8;

        int rowDiff = Math.abs(fromRow - toRow), colDiff = Math.abs(fromCol - toCol);
        return !(rowDiff == 1 && colDiff == 1);
    }

    private static List<Move> generateLegalMovesRook(PieceType[] board, PieceType piece, int from){
        List<Move> legalMoves = new ArrayList<>();

        int[] offsets = new int[]{-8, 1, 8, -1};
        for (int offset : offsets) {
            int prev = from;
            for (int mul = 1; mul <= 7; ++mul) {
                int to = prev + offset;

                if (!Utils.inBoardBounds(to) || overflowRook(prev, to))
                    break;

                if (board[to] != null){
                    if (piece.getColor() != board[to].getColor()) {
                        legalMoves.add(new Move(from, to));
                    }
                    break;
                }
                else {
                    legalMoves.add(new Move(from, to));
                }

                prev = to;
            }
        }

        return legalMoves;
    }

    private static boolean overflowRook(int from, int to) {
        assert (Utils.inBoardBounds(from));
        assert (Utils.inBoardBounds(to));

        int fromRow = from / 8, fromCol = from % 8;
        int toRow = to / 8, toCol = to % 8;

        int rowDiff = Math.abs(fromRow - toRow), colDiff = Math.abs(fromCol - toCol);
        return !((rowDiff == 1 && colDiff == 0) || (rowDiff == 0 && colDiff == 1));
    }

    private static List<Move> generateLegalMovesQueen(PieceType[] board, PieceType piece, int from){
        List<Move> legalMoves = new ArrayList<>();

        int[] offsets = new int[]{-8, -7, 1, 9, 8, 7, -1, -9};
        for (int offset : offsets) {
            int prev = from;
            for (int mul = 1; mul <= 7; ++mul) {
                int to = prev + offset;

                if (!Utils.inBoardBounds(to) || overflowQueen(prev, to))
                    break;

                if (board[to] != null){
                    if (piece.getColor() != board[to].getColor()) {
                        legalMoves.add(new Move(from, to));
                    }
                    break;
                }
                else {
                    legalMoves.add(new Move(from, to));
                }

                prev = to;
            }
        }

        return legalMoves;
    }

    private static boolean overflowQueen(int from, int to) {
        assert (Utils.inBoardBounds(from));
        assert (Utils.inBoardBounds(to));

        int fromRow = from / 8, fromCol = from % 8;
        int toRow = to / 8, toCol = to % 8;

        int rowDiff = Math.abs(fromRow - toRow), colDiff = Math.abs(fromCol - toCol);
        return !((rowDiff == 1 && colDiff == 0) || (rowDiff == 0 && colDiff == 1) || (rowDiff == 1 && colDiff == 1));
    }

    private static List<Move> generateLegalMovesKing(PieceType[] board, PieceType piece, int from){
        List<Move> legalMoves = new ArrayList<>();

        int[] offsets = new int[]{-8, -7, 1, 9, 8, 7, -1, -9};
        for (int offset : offsets) {
            int prev = from;
            for (int mul = 1; mul <= 1; ++mul) {
                int to = prev + offset;

                if (!Utils.inBoardBounds(to) || overflowKing(prev, to))
                    break;

                if (board[to] != null){
                    if (piece.getColor() != board[to].getColor()) {
                        legalMoves.add(new Move(from, to));
                    }
                    break;
                }
                else {
                    legalMoves.add(new Move(from, to));
                }

                prev = to;
            }
        }

        return legalMoves;
    }

    private static boolean overflowKing(int from, int to) {
        assert (Utils.inBoardBounds(from));
        assert (Utils.inBoardBounds(to));

        int fromRow = from / 8, fromCol = from % 8;
        int toRow = to / 8, toCol = to % 8;

        int rowDiff = Math.abs(fromRow - toRow), colDiff = Math.abs(fromCol - toCol);
        return !((rowDiff == 1 && colDiff == 0) || (rowDiff == 0 && colDiff == 1) || (rowDiff == 1 && colDiff == 1));
    }
}
