package core;

import Driver.Controller;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static core.Utils.idx;

public class BoardState {

    private static final String FEN_BEGIN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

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
        legalMoves = MoveGenerator.generateLegalMoves(this, MoveGenerator.Mode.OFFICIAL);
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
        loadFromFen(FEN_BEGIN);
    }

    public void loadFromFen(String fen) {
        Arrays.fill(board, null);
        hasMoved = new boolean[64];
        enPassantIdx = -1;
        isWhiteTurn = true;

        String[] parts = fen.trim().split("\\s+");

        // 1. Piece placement
        String[] ranks = parts[0].split("/");
        for (int row = 0; row < 8; row++) {
            int col = 0;
            for (char c : ranks[row].toCharArray()) {
                if (Character.isDigit(c)) {
                    col += c - '0';
                } else {
                    int square = idx(row, col);
                    board[square] = fenCharToPiece(c);
                    hasMoved[square] = true; // Assume every piece in a custom FEN has already moved
                    col++;
                }
            }
        }

        // 2. Active color
        if (parts.length > 1) {
            isWhiteTurn = parts[1].equals("w");
        }

        // 3. Castling rights (mark as unmoved only if allowed by FEN and on starting squares)
        if (parts.length > 2) {
            String castling = parts[2];
            if (castling.contains("K") && board[idx(7, 4)] == PieceType.WHITE_KING && board[idx(7, 7)] == PieceType.WHITE_ROOK) {
                hasMoved[idx(7, 4)] = false;
                hasMoved[idx(7, 7)] = false;
            }
            if (castling.contains("Q") && board[idx(7, 4)] == PieceType.WHITE_KING && board[idx(7, 0)] == PieceType.WHITE_ROOK) {
                hasMoved[idx(7, 4)] = false;
                hasMoved[idx(7, 0)] = false;
            }
            if (castling.contains("k") && board[idx(0, 4)] == PieceType.BLACK_KING && board[idx(0, 7)] == PieceType.BLACK_ROOK) {
                hasMoved[idx(0, 4)] = false;
                hasMoved[idx(0, 7)] = false;
            }
            if (castling.contains("q") && board[idx(0, 4)] == PieceType.BLACK_KING && board[idx(0, 0)] == PieceType.BLACK_ROOK) {
                hasMoved[idx(0, 4)] = false;
                hasMoved[idx(0, 0)] = false;
            }
        }

        // 4. En passant target square
        if (parts.length > 3 && !parts[3].equals("-")) {
            int col = Character.toLowerCase(parts[3].charAt(0)) - 'a';
            int row = 8 - (parts[3].charAt(1) - '0');
            enPassantIdx = idx(row, col);
        }

        generateLegalMoves();
    }

    private PieceType fenCharToPiece(char c) {
        return switch (c) {
            case 'P' -> PieceType.WHITE_PAWN;
            case 'N' -> PieceType.WHITE_KNIGHT;
            case 'B' -> PieceType.WHITE_BISHOP;
            case 'R' -> PieceType.WHITE_ROOK;
            case 'Q' -> PieceType.WHITE_QUEEN;
            case 'K' -> PieceType.WHITE_KING;
            case 'p' -> PieceType.BLACK_PAWN;
            case 'n' -> PieceType.BLACK_KNIGHT;
            case 'b' -> PieceType.BLACK_BISHOP;
            case 'r' -> PieceType.BLACK_ROOK;
            case 'q' -> PieceType.BLACK_QUEEN;
            case 'k' -> PieceType.BLACK_KING;
            default -> throw new IllegalArgumentException("Unknown FEN character: " + c);
        };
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
