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

        if (Utils.inBoardBounds(to1) && board[to1] != null && board[to1].getColor() != piece.getColor()){
            legalMoves.add(new Move(from, to1));
        }

        if (Utils.inBoardBounds(to2) && board[to2] != null && board[to2].getColor() != piece.getColor()){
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
            if (Utils.inBoardBounds(to)) {

                if (board[to] == null || (board[to] != null && piece.getColor() != board[to].getColor())){
                    legalMoves.add(new Move(from, to));
                }
            }
        }

        return legalMoves;
    }
}
