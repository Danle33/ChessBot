package core;

import java.util.ArrayList;
import java.util.List;

public class MoveGenerator {
    public enum Mode {
        OFFICIAl,
        CASTLING_SIMULATION,
        KING_CHECK_SIMULATION
    }

    public static List<Move> generateLegalMoves(BoardState boardState, Mode mode){
        // official means board state is calling, otherwise its a nested call

        List<Move> legalMoves = new ArrayList<>();

        PieceType[] board = boardState.getBoard();
        boolean isWhiteTurn = boardState.isWhiteTurn();

        for (int i = 0; i < 64; ++i) {
            PieceType piece = board[i];

            if (piece == null || (isWhiteTurn ? piece.isBlack() : piece.isWhite())) {
                continue;
            }

            if (piece == PieceType.WHITE_PAWN || piece == PieceType.BLACK_PAWN){
                legalMoves.addAll(generatePseudoLegalMovesPawn(boardState, piece, i));
            }
            else if (piece == PieceType.WHITE_KNIGHT || piece == PieceType.BLACK_KNIGHT){
                legalMoves.addAll(generatePseudoLegalMovesKnight(boardState, piece, i));
            }
            else if (piece == PieceType.WHITE_BISHOP || piece == PieceType.BLACK_BISHOP){
                legalMoves.addAll(generatePseudoLegalMovesBishop(boardState, piece, i));
            }
            else if (piece == PieceType.WHITE_ROOK || piece == PieceType.BLACK_ROOK){
                legalMoves.addAll(generatePseudoLegalMovesRook(boardState, piece, i));
            }
            else if (piece == PieceType.WHITE_QUEEN || piece == PieceType.BLACK_QUEEN){
                legalMoves.addAll(generatePseudoLegalMovesQueen(boardState, piece, i));
            }
            else if (piece == PieceType.WHITE_KING || piece == PieceType.BLACK_KING){
                legalMoves.addAll(generatePseudoLegalMovesKing(boardState, piece, i));

                // Handle castling
                boolean[] hasMoved = boardState.getHasMoved();
                if (!hasMoved[i]) {
                    int rookIdxRight = i + 3;
                    int rookIdxLeft = i - 4;

                    if (Utils.inBoardBounds(rookIdxRight) && ((board[rookIdxRight] == PieceType.WHITE_ROOK && piece.isWhite())
                        || (board[rookIdxRight] == PieceType.BLACK_ROOK && piece.isBlack()))) {

                        if (!hasMoved[rookIdxRight]) {

                            // check is empty between them
                            if (board[i + 1] == null && board[i + 2] == null) {

                                if (mode != Mode.OFFICIAl || (mode == Mode.OFFICIAl && !castlingThroughCheck(boardState, piece, i, true)))
                                        legalMoves.add(new Move(i, i + 2, MoveType.CASTLE_SHORT));
                            }
                        }
                    }

                    if (Utils.inBoardBounds(rookIdxLeft) && ((board[rookIdxLeft] == PieceType.WHITE_ROOK && piece.isWhite())
                            || (board[rookIdxLeft] == PieceType.BLACK_ROOK && piece.isBlack()))) {

                        if (!hasMoved[rookIdxLeft]) {

                            // check is empty between them
                            if (board[i - 1] == null && board[i - 2] == null && board[i - 3] == null) {

                                if (mode != Mode.OFFICIAl || (mode == Mode.OFFICIAl && !castlingThroughCheck(boardState, piece, i, false)))
                                    legalMoves.add(new Move(i, i - 2, MoveType.CASTLE_LONG));
                            }
                        }
                    }
                }
            }
        }

        if (mode == Mode.OFFICIAl)
            legalMoves = removeMovesWhoLeaveKingInCheck(boardState, legalMoves);
        return legalMoves;
    }

    private static List<Move> removeMovesWhoLeaveKingInCheck(BoardState boardState, List<Move> pseudoLegalMoves) {
        List<Move> legalMoves = new ArrayList<>();

        for (Move pseudoMove : pseudoLegalMoves) {
            boardState.simulateMove(pseudoMove);

            boolean validMove = true;
            List<Move> opponentMoves = generateLegalMoves(boardState, Mode.KING_CHECK_SIMULATION);
            for (Move opponentMove : opponentMoves) {

                if ((opponentMove.moveType() == MoveType.CAPTURE
                    || opponentMove.moveType() == MoveType.CAPTURE_AND_PROMOTION)
                    && opponentMove.to() == findKingIdx(boardState)) {

                    validMove = false;
                    break;
                }
            }

            if (validMove)
                legalMoves.add(pseudoMove);

            boardState.unsimulateMove();
        }

        return legalMoves;
    }

    private static int findKingIdx(BoardState boardState){
        PieceType[] board = boardState.getBoard();

        for (int i = 0; i < 64; ++i){
            PieceType piece = board[i];
            if (piece == (boardState.isWhiteTurn() ? PieceType.BLACK_KING : PieceType.WHITE_KING))
                return i;
        }

        throw new RuntimeException("King is missing from the board");
    }

    private static List<Move> generatePseudoLegalMovesPawn(BoardState boardState, PieceType piece, int from){
        PieceType[] board = boardState.getBoard();
        List<Move> legalMoves = new ArrayList<>();

        // one square forward
        int to = (piece.isWhite() ? (from - 8) : (from + 8));
        if (Utils.inBoardBounds(to) && board[to] == null) {

            // Promotion
            if (Utils.betweenInclusive(0, to, 7) || Utils.betweenInclusive(56, to, 63)) {
                legalMoves.add(new Move(from, to, MoveType.PROMOTION, (piece.isWhite() ? PieceType.WHITE_ROOK : PieceType.BLACK_ROOK)).setEating(false));
                legalMoves.add(new Move(from, to, MoveType.PROMOTION, (piece.isWhite() ? PieceType.WHITE_BISHOP : PieceType.BLACK_BISHOP)).setEating(false));
                legalMoves.add(new Move(from, to, MoveType.PROMOTION, (piece.isWhite() ? PieceType.WHITE_KNIGHT : PieceType.BLACK_KNIGHT)).setEating(false));
                legalMoves.add(new Move(from, to, MoveType.PROMOTION, (piece.isWhite() ? PieceType.WHITE_QUEEN : PieceType.BLACK_QUEEN)).setEating(false));
            }
            else
                legalMoves.add(new Move(from, to).setEating(false));
        }

        // diagonal capture
        int to1 = (piece.isWhite() ? (from - 9) : (from + 9));
        int to2 = (piece.isWhite() ? (from - 7) : (from + 7));

        if (Utils.inBoardBounds(to1)
                && !overflowPawn(from, to1)
                && board[to1] != null
                && board[to1].getColor() != piece.getColor()) {

            // Promotion
            if (Utils.betweenInclusive(0, to1, 7) || Utils.betweenInclusive(56, to1, 63)) {
                legalMoves.add(new Move(from, to1, MoveType.CAPTURE_AND_PROMOTION, (piece.isWhite() ? PieceType.WHITE_ROOK : PieceType.BLACK_ROOK)));
                legalMoves.add(new Move(from, to1, MoveType.CAPTURE_AND_PROMOTION, (piece.isWhite() ? PieceType.WHITE_BISHOP : PieceType.BLACK_BISHOP)));
                legalMoves.add(new Move(from, to1, MoveType.CAPTURE_AND_PROMOTION, (piece.isWhite() ? PieceType.WHITE_KNIGHT : PieceType.BLACK_KNIGHT)));
                legalMoves.add(new Move(from, to1, MoveType.CAPTURE_AND_PROMOTION, (piece.isWhite() ? PieceType.WHITE_QUEEN : PieceType.BLACK_QUEEN)));
            }
            else
                legalMoves.add(new Move(from, to1, MoveType.CAPTURE));
        }

        if (Utils.inBoardBounds(to2)
                && !overflowPawn(from, to2)
                && board[to2] != null
                && board[to2].getColor() != piece.getColor()) {

            // Promotion
            if (Utils.betweenInclusive(0, to2, 7) || Utils.betweenInclusive(56, to2, 63)) {
                legalMoves.add(new Move(from, to2, MoveType.CAPTURE_AND_PROMOTION, (piece.isWhite() ? PieceType.WHITE_ROOK : PieceType.BLACK_ROOK)));
                legalMoves.add(new Move(from, to2, MoveType.CAPTURE_AND_PROMOTION, (piece.isWhite() ? PieceType.WHITE_BISHOP : PieceType.BLACK_BISHOP)));
                legalMoves.add(new Move(from, to2, MoveType.CAPTURE_AND_PROMOTION, (piece.isWhite() ? PieceType.WHITE_KNIGHT : PieceType.BLACK_KNIGHT)));
                legalMoves.add(new Move(from, to2, MoveType.CAPTURE_AND_PROMOTION, (piece.isWhite() ? PieceType.WHITE_QUEEN : PieceType.BLACK_QUEEN)));
            }
            else
                legalMoves.add(new Move(from, to2, MoveType.CAPTURE));
        }

        // En passant capture
        int enPassantIdx = boardState.getEnPassantIdx();
        if (enPassantIdx != -1) {
            int opponentPawnIdx = piece.isWhite() ? (enPassantIdx + 8) : (enPassantIdx - 8);

            if (from + 1 == opponentPawnIdx) {
                if (!overflowPawn(from, enPassantIdx)) {
                    legalMoves.add(new Move(from, enPassantIdx, MoveType.EN_PASSANT_CAPTURE));
                }
            }
            if (from - 1 == opponentPawnIdx) {
                if (!overflowPawn(from, enPassantIdx)) {
                    legalMoves.add(new Move(from, enPassantIdx, MoveType.EN_PASSANT_CAPTURE));
                }
            }
        }

        // Starting rank two squares forward
        if ((piece.isWhite() && Utils.betweenInclusive(48, from, 55))
            || (piece.isBlack() && Utils.betweenInclusive(8, from, 15))) {

            if (board[from + (piece.isWhite() ? -8 : 8)] == null && board[from + (piece.isWhite() ? -16 : 16)] == null){
                legalMoves.add(new Move(from, from + (piece.isWhite() ? -16 : 16), MoveType.PAWN_2_SQUARES).setEating(false));
            }
        }

        return legalMoves;
    }

    private static boolean overflowPawn(int from, int to) {
        // only called while capturing
        int fromRow = from / 8, fromCol = from % 8;
        int toRow = to / 8, toCol = to % 8;

        int rowDiff = Math.abs(fromRow - toRow), colDiff = Math.abs(fromCol - toCol);
        return !(rowDiff == 1 && colDiff == 1);
    }

    private static List<Move> generatePseudoLegalMovesKnight(BoardState boardState, PieceType piece, int from){
        PieceType[] board = boardState.getBoard();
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
                if (board[to] == null){
                    legalMoves.add(new Move(from, to));
                }

                if (board[to] != null && piece.getColor() != board[to].getColor()){
                    legalMoves.add(new Move(from, to, MoveType.CAPTURE));
                }
            }
        }

        return legalMoves;
    }

    private static boolean overflowKnight(int from, int to) {

        int fromRow = from / 8, fromCol = from % 8;
        int toRow = to / 8, toCol = to % 8;

        int rowDiff = Math.abs(fromRow - toRow), colDiff = Math.abs(fromCol - toCol);
        return !((rowDiff == 2 && colDiff == 1) || (rowDiff == 1 && colDiff == 2));
    }

    private static List<Move> generatePseudoLegalMovesBishop(BoardState boardState, PieceType piece, int from){
        PieceType[] board = boardState.getBoard();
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
                        legalMoves.add(new Move(from, to, MoveType.CAPTURE));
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

        int fromRow = from / 8, fromCol = from % 8;
        int toRow = to / 8, toCol = to % 8;

        int rowDiff = Math.abs(fromRow - toRow), colDiff = Math.abs(fromCol - toCol);
        return !(rowDiff == 1 && colDiff == 1);
    }

    private static List<Move> generatePseudoLegalMovesRook(BoardState boardState, PieceType piece, int from){
        PieceType[] board = boardState.getBoard();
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
                        legalMoves.add(new Move(from, to, MoveType.CAPTURE));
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

        int fromRow = from / 8, fromCol = from % 8;
        int toRow = to / 8, toCol = to % 8;

        int rowDiff = Math.abs(fromRow - toRow), colDiff = Math.abs(fromCol - toCol);
        return !((rowDiff == 1 && colDiff == 0) || (rowDiff == 0 && colDiff == 1));
    }

    private static List<Move> generatePseudoLegalMovesQueen(BoardState boardState, PieceType piece, int from){
        PieceType[] board = boardState.getBoard();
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
                        legalMoves.add(new Move(from, to, MoveType.CAPTURE));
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

        int fromRow = from / 8, fromCol = from % 8;
        int toRow = to / 8, toCol = to % 8;

        int rowDiff = Math.abs(fromRow - toRow), colDiff = Math.abs(fromCol - toCol);
        return !((rowDiff == 1 && colDiff == 0) || (rowDiff == 0 && colDiff == 1) || (rowDiff == 1 && colDiff == 1));
    }

    private static List<Move> generatePseudoLegalMovesKing(BoardState boardState, PieceType piece, int from){
        PieceType[] board = boardState.getBoard();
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
                        legalMoves.add(new Move(from, to, MoveType.CAPTURE));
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

        int fromRow = from / 8, fromCol = from % 8;
        int toRow = to / 8, toCol = to % 8;

        int rowDiff = Math.abs(fromRow - toRow), colDiff = Math.abs(fromCol - toCol);
        return !((rowDiff == 1 && colDiff == 0) || (rowDiff == 0 && colDiff == 1) || (rowDiff == 1 && colDiff == 1));
    }

    private static boolean castlingThroughCheck(BoardState boardState, PieceType piece, int from, boolean castleShort){
        PieceType[] board = boardState.getBoard();

        java.util.List<Integer> kingPathIdxs = new ArrayList<>();
        kingPathIdxs.add(from);
        kingPathIdxs.add(from + (castleShort ? 1 : -1));
        kingPathIdxs.add(from + (castleShort ? 2 : -2));


        // Generate opponents moves if current player does nothing
        boardState.setWhiteTurn(!boardState.isWhiteTurn());
        List<Move> opponentLegalMoves = generateLegalMoves(boardState, Mode.CASTLING_SIMULATION);
        for (Move opponentMove : opponentLegalMoves){
            if (opponentMove.eating() && kingPathIdxs.contains(opponentMove.to())) {
                boardState.setWhiteTurn(!boardState.isWhiteTurn());
                return true;
            }
        }
        boardState.setWhiteTurn(!boardState.isWhiteTurn());

        return false;
    }
}
