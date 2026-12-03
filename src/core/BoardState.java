package core;

import Driver.Controller;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static core.Utils.idx;

public class BoardState {

    private Controller controller;
    private BotEngine botEngine;

    private PieceType[] board = new PieceType[64];
    private List<Move> legalMoves = new ArrayList<>();
    private boolean[] hasMoved = new boolean[64];

    private boolean isWhiteTurn = true;

    public BoardState(Controller controller){
        this.controller = controller;
        this.botEngine = controller.getBotEngine();

        reset();
    }

    public void generateLegalMoves(){
        legalMoves = MoveGenerator.generateLegalMoves(this);
    }

    public boolean checkMove(Move move){
        for (Move legalMove : legalMoves){
            if (move.equals(legalMove))
                return true;
        }

        return false;
    }

    public void playMove(Move move) {
        hasMoved[move.from()] = false;
        hasMoved[move.to()] = true;

        board[move.to()] = board[move.from()];
        board[move.from()] = null;

        postMoveUpdate();
    }

    private void postMoveUpdate(){
        isWhiteTurn = !isWhiteTurn;
        generateLegalMoves();

        controller.getBoardPanel().fetchBoard();

        if (isBotTurn()){
            playMove(botEngine.fetchMove());
        }
    }

    private boolean isBotTurn() {
        return (isWhiteTurn && botEngine.isWhite()) || (!isWhiteTurn && !botEngine.isWhite());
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
        for (int col = 0; col < 8; col++) {
            board[idx(1, col)] = PieceType.BLACK_PAWN;
        }

        for (int col = 0; col < 8; col++) {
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

        isWhiteTurn = true;
        hasMoved = new boolean[64];
        generateLegalMoves();
    }

    public PieceType[] getBoard() {
        return board.clone();
    }

    public List<Move> getLegalMoves() { return new ArrayList<>(legalMoves); }

    public List<Integer> getAvailableMoves(int from) {
        List<Integer> availableMoves = new ArrayList<>();

        for (Move legalMove : legalMoves) {
            if (legalMove.from() == from){
                availableMoves.add(legalMove.to());
            }
        }

        return availableMoves;
    }

    public void setBoard(PieceType[] board) {
        this.board = board.clone();
    }

    public boolean[] getHasMoved() {
        return hasMoved;
    }

    public boolean isWhiteTurn() {
        return isWhiteTurn;
    }
}
