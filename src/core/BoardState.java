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
    private int enPassantIdx = -1;

    private boolean isWhiteTurn = true;
    private BoardState boardStateBeforeSimulation = null;

    public BoardState(Controller controller){
        this.controller = controller;
        this.botEngine = controller.getBotEngine();
    }

    public void generateLegalMoves(){
        legalMoves = MoveGenerator.generateLegalMoves(this, MoveGenerator.Mode.OFFICIAl);
    }

    // Checks and returns all moves that user wanted
    // Returns multiple moves only in case of a promotion, because they all have the same from and to indexes
    public List<Move> checkMove(int from, int to){
        List<Move> wantedMoves = new ArrayList<>();
        for (Move legalMove : legalMoves){
            if (from == legalMove.from() && to == legalMove.to())
                wantedMoves.add(legalMove);
        }

        return wantedMoves;
    }

    public void playMove(Move move, boolean simulation) {
        hasMoved[move.from()] = false;
        hasMoved[move.to()] = true;

        // Handle en passant capture
        if (move.moveType() == MoveType.EN_PASSANT_CAPTURE) {
            int opponentPawnIdx = enPassantIdx + (board[move.from()].isWhite() ? 8 : -8);
            board[opponentPawnIdx] = null;
        }

        // Handle pawn 2 squares
        if (move.moveType() == MoveType.PAWN_2_SQUARES) {
            enPassantIdx = move.from() + (board[move.from()].isWhite() ? -8 : 8);
        }
        else enPassantIdx = -1;

        movePiece(move.from(), move.to());

        // Handle promotion
        if (move.moveType() == MoveType.PROMOTION || move.moveType() == MoveType.CAPTURE_AND_PROMOTION)
            board[move.to()] = move.pieceTypePromotion();

        // Handle castled
        if (move.moveType() == MoveType.CASTLE_SHORT) {
            int rookIdxFrom = move.to() + 1;
            int rookIdxTo = rookIdxFrom - 2;

            hasMoved[rookIdxFrom] = false;
            hasMoved[rookIdxTo] = true;

            movePiece(rookIdxFrom, rookIdxTo);
        }
        else if (move.moveType() == MoveType.CASTLE_LONG) {
            int rookIdxFrom = move.to() - 2;
            int rookIdxTo = rookIdxFrom + 3;

            hasMoved[rookIdxFrom] = false;
            hasMoved[rookIdxTo] = true;

            movePiece(rookIdxFrom, rookIdxTo);
        }

        if (!simulation)
            postMoveUpdate();
    }

    // Move a singular piece, gets called two times in case of castling
    private void movePiece(int from, int to) {
        board[to] = board[from];
        board[from] = null;
    }

    private void postMoveUpdate(){
        isWhiteTurn = !isWhiteTurn;
        generateLegalMoves();

        controller.getBoardPanel().fetchBoard();

        if (isBotTurn()){
            //playMove(botEngine.fetchMove());
        }
    }

    private boolean isBotTurn() {
        return (isWhiteTurn && botEngine.isWhite()) || (!isWhiteTurn && !botEngine.isWhite());
    }

    private PieceType[] simBoardSnapshot = null;
    private boolean[] simHasMovedSnapshot = null;
    private int simEnPassantIdxSnapshot = -1;
    private boolean simIsWhiteTurnSnapshot = true;

    public void simulateMove(Move move) {
        simBoardSnapshot = this.board.clone();
        simHasMovedSnapshot = this.hasMoved.clone();
        simEnPassantIdxSnapshot = this.enPassantIdx;
        simIsWhiteTurnSnapshot = this.isWhiteTurn;

        playMove(move, true);
        isWhiteTurn = !isWhiteTurn;
    }

    public void unsimulateMove() {
        if (simBoardSnapshot == null) return;

        System.arraycopy(simBoardSnapshot, 0, this.board, 0, 64);
        System.arraycopy(simHasMovedSnapshot, 0, this.hasMoved, 0, 64);
        this.enPassantIdx = simEnPassantIdxSnapshot;
        this.isWhiteTurn = simIsWhiteTurnSnapshot;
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

    public void setBoard(PieceType[] board) { this.board = board.clone(); }

    public boolean[] getHasMoved() { return hasMoved; }

    public void setWhiteTurn(boolean whiteTurn) { isWhiteTurn = whiteTurn; }
    public boolean isWhiteTurn() { return isWhiteTurn; }

    public int getEnPassantIdx() { return enPassantIdx; }
}
