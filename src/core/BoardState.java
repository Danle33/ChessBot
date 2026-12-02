package core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static core.Utils.BOARD_WIDTH;
import static core.Utils.idx;

public class BoardState {

    private PieceType[] board = new PieceType[64];
    private List<Move> legalMoves = new ArrayList<>();

    public BoardState(){
        reset();
        computeLegalMoves();
    }

    public void computeLegalMoves(){

    }

    public void reset(){
        Arrays.fill(board, null);

        board[idx(0, 0)] = PieceType.BLACK_ROOK;
        board[idx(0, 1)] = PieceType.BLACK_KNIGHT;
        board[idx(0, 2)] = PieceType.BLACK_BISHOP;
        board[idx(0, 3)] = PieceType.BLACK_QUEEN;
        board[idx(0, 4)] = PieceType.BLACK_KING;
        board[idx(0, 5)] = PieceType.BLACK_BISHOP;
        board[idx(0, 6)] = PieceType.BLACK_KNIGHT;
        board[idx(0, 7)] = PieceType.BLACK_ROOK;
        for (int col = 0; col < BOARD_WIDTH; col++) {
            board[idx(1, col)] = PieceType.BLACK_PAWN;
        }

        for (int col = 0; col < BOARD_WIDTH; col++) {
            board[idx(6, col)] = PieceType.WHITE_PAWN;
        }
        board[idx(7, 0)] = PieceType.WHITE_ROOK;
        board[idx(7, 1)] = PieceType.WHITE_KNIGHT;
        board[idx(7, 2)] = PieceType.WHITE_BISHOP;
        board[idx(7, 3)] = PieceType.WHITE_QUEEN;
        board[idx(7, 4)] = PieceType.WHITE_KING;
        board[idx(7, 5)] = PieceType.WHITE_BISHOP;
        board[idx(7, 6)] = PieceType.WHITE_KNIGHT;
        board[idx(7, 7)] = PieceType.WHITE_ROOK;
    }

    public PieceType[] getBoard() {
        return board.clone();
    }

    public void setBoard(PieceType[] board) {
        this.board = board.clone();
    }

    public boolean checkMove(Move move){
        int fromIdx = move.from();
        int toIdx = move.to();

        PieceType pieceFrom = board[fromIdx];
        PieceType pieceTo = board[toIdx];

        // capturing the same colored piece should be forbidden
        if (pieceTo != null && (pieceFrom.getColor() == pieceTo.getColor()))
            return false;

        if (pieceFrom == PieceType.WHITE_PAWN || pieceFrom == PieceType.BLACK_PAWN)
            return checkMovePawn(fromIdx, toIdx, pieceFrom, pieceTo);
        return true;
    }

    private boolean checkMovePawn(int fromIdx, int toIdx, PieceType pieceFrom, PieceType pieceTo){

        int jumpDiff = Math.abs(fromIdx - toIdx);

        // starting square, from-index is 7th row
        int startingRowBound1 = pieceFrom.isWhite() ? 48 : 8;
        int startingRowBound2 = pieceFrom.isWhite() ? 56 : 16;
        if (startingRowBound1 <= fromIdx && fromIdx <= startingRowBound2){

            // two squares
            if (jumpDiff == 2 * 8){

                // check blocked
                if (board[fromIdx + (pieceFrom.isWhite() ? -8 : 8)] != null || board[fromIdx + (pieceFrom.isWhite() ? -16 : 16)] != null)
                    return false;
                return true;
            }

            // one square forward
            else if (jumpDiff == 1 * 8){

                // check blocked
                if (board[fromIdx + (pieceFrom.isWhite() ? -8 : 8)] != null)
                    return false;
                return true;
            }

            // diagonal one square capture
            else if (pieceTo != null && (jumpDiff == 7 || jumpDiff == 9)) {
                return true;
            }
            else return false;
        }

        // non-starting square
        else {

            // one square forward
            if (jumpDiff == 1 * 8){

                // check blocked
                if (board[fromIdx + (pieceFrom.isWhite() ? -8 : 8)] != null)
                    return false;
                return true;
            }

            // diagonal one square capture
            else if (pieceTo != null && (jumpDiff == 7 || jumpDiff == 9)){
                return true;
            }
            else return false;
        }
    }
}
