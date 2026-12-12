package core;

import Driver.Controller;
import core.GameRules.Outcome;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import java.util.HashMap;
import java.util.Map;
import static core.Utils.idx;

public class BoardState {

    private Controller controller;
    private BotEngine botEngine;

    private PieceType[] board = new PieceType[64];
    private List<Move> legalMoves = new ArrayList<>();
    private boolean[] hasMoved = new boolean[64];
    private int enPassantIdx = -1;
    private boolean isWhiteTurn = true;
    private Outcome outcome = null;
    private boolean botThinking = false;
    private int halfmoveClock = 0;
    private Map<String, Integer> positionCounts = new HashMap<>();
    private List<Move> moveHistory = new ArrayList<>();

    private record SimSnapshot(
            PieceType[] board,
            boolean[] hasMoved,
            int enPassantIdx,
            boolean isWhiteTurn,
            int halfmoveClock
    ) {}

    private final Deque<SimSnapshot> simStack = new ArrayDeque<>();

    public BoardState() {}

    public BoardState(String fen){ loadFromFen(fen); }

    public BoardState(Controller controller) {
        this.controller = controller;
        this.botEngine = controller.getBotEngine();
    }

    public void reset() {
        loadFromFen(FenParser.FEN_BEGIN);
        if (!terminalPosition() && botEngine != null && isBotTurn()) {
            requestBotMove();
        }
    }

    public void loadFromFen(String fen) {
        FenParser.load(this, fen);
    }

    void applyParsedState(PieceType[] board, boolean[] hasMoved, int enPassantIdx, boolean isWhiteTurn, int halfmoveClock) {
        this.board = board;
        this.hasMoved = hasMoved;
        this.enPassantIdx = enPassantIdx;
        this.isWhiteTurn = isWhiteTurn;
        this.halfmoveClock = halfmoveClock;
        this.outcome = null;
        this.simStack.clear();
        this.moveHistory.clear();

        this.positionCounts.clear();
        recordCurrentPosition();

        this.legalMoves = generateLegalMoves();
        this.outcome = GameRules.evaluateOutcome(this, legalMoves);
    }

    public List<Move> generateLegalMoves() {
        return MoveGenerator.generateLegalMoves(this, MoveGenerator.Mode.OFFICIAL);
    }

    public List<Move> checkMove(int from, int to) {
        List<Move> wantedMoves = new ArrayList<>();
        for (Move legalMove : legalMoves) {
            if (from == legalMove.from() && to == legalMove.to()) {
                wantedMoves.add(legalMove);
            }
        }
        return wantedMoves;
    }

    public void playMove(Move move, boolean simulation) {
        PieceType movingPiece = board[move.from()];
        boolean isPawnMove = (movingPiece == PieceType.WHITE_PAWN || movingPiece == PieceType.BLACK_PAWN);
        boolean isCapture = (board[move.to()] != null || move.moveType() == MoveType.EN_PASSANT_CAPTURE);

        if (isPawnMove || isCapture) {
            halfmoveClock = 0;
        } else {
            halfmoveClock++;
        }

        hasMoved[move.from()] = false;
        hasMoved[move.to()] = true;

        // En passant capture
        if (move.moveType() == MoveType.EN_PASSANT_CAPTURE) {
            int opponentPawnIdx = enPassantIdx + (board[move.from()].isWhite() ? 8 : -8);
            board[opponentPawnIdx] = null;
        }

        // Pawn 2 squares
        if (move.moveType() == MoveType.PAWN_2_SQUARES) {
            enPassantIdx = move.from() + (board[move.from()].isWhite() ? -8 : 8);
        } else {
            enPassantIdx = -1;
        }

        movePiece(move.from(), move.to());

        // Promotion
        if (move.moveType() == MoveType.PROMOTION || move.moveType() == MoveType.CAPTURE_AND_PROMOTION) {
            board[move.to()] = move.pieceTypePromotion();
        }

        // Castling
        if (move.moveType() == MoveType.CASTLE_SHORT) {
            int rookIdxFrom = move.to() + 1;
            int rookIdxTo = rookIdxFrom - 2;
            hasMoved[rookIdxFrom] = false;
            hasMoved[rookIdxTo] = true;
            movePiece(rookIdxFrom, rookIdxTo);
        } else if (move.moveType() == MoveType.CASTLE_LONG) {
            int rookIdxFrom = move.to() - 2;
            int rookIdxTo = rookIdxFrom + 3;
            hasMoved[rookIdxFrom] = false;
            hasMoved[rookIdxTo] = true;
            movePiece(rookIdxFrom, rookIdxTo);
        }

        if (!simulation){
            moveHistory.add(move);
        }

        postMoveUpdate(simulation);
    }

    private void movePiece(int from, int to) {
        board[to] = board[from];
        board[from] = null;
    }

    private void postMoveUpdate(boolean simulation) {
        isWhiteTurn = !isWhiteTurn;
        if (simulation) return;

        legalMoves = generateLegalMoves();

        if (controller != null && controller.getBoardPanel() != null) {
            controller.getBoardPanel().fetchBoard();
        }

        if (halfmoveClock == 0) {
            positionCounts.clear();
        }
        recordCurrentPosition();

        outcome = GameRules.evaluateOutcome(this, legalMoves);
        if (outcome != null) {
            if (controller != null) printOutcome();
            return;
        }

        if (botEngine != null && isBotTurn()) {
            requestBotMove();
        }
    }

    public boolean isBotThinking() {
        return botThinking;
    }

    // isolated copy for background search (no UI / controller references)
    public BoardState copyForSearch() {
        BoardState copy = new BoardState();
        copy.board = this.board.clone();
        copy.hasMoved = this.hasMoved.clone();
        copy.enPassantIdx = this.enPassantIdx;
        copy.isWhiteTurn = this.isWhiteTurn;
        copy.outcome = this.outcome;
        copy.legalMoves = new ArrayList<>(this.legalMoves);
        copy.halfmoveClock = this.halfmoveClock;
        copy.positionCounts = new HashMap<>(this.positionCounts);
        copy.moveHistory = new ArrayList<>(moveHistory);
        return copy;
    }

    private void requestBotMove() {
        if (botThinking || botEngine == null) return;

        botThinking = true;
        BoardState searchCopy = copyForSearch();

        new javax.swing.SwingWorker<Move, Void>() {
            @Override
            protected Move doInBackground() {
                return botEngine.fetchMove(searchCopy);
            }

            @Override
            protected void done() {
                botThinking = false;
                try {
                    Move bestMove = get();
                    if (bestMove != null) {
                        playMove(bestMove, false);
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }.execute();
    }

    private void printOutcome() {
        switch (outcome) {
            case CHECKMATE -> System.out.println("Checkmate, " + (isWhiteTurn ? "black" : "white") + " wins");
            case STALEMATE -> System.out.println("Stalemate, draw");
            case TIMEOUT -> System.out.println("Timeout, " + (isWhiteTurn ? "black" : "white") + " wins");
            case RESIGNATION -> System.out.println("Resignation, " + (isWhiteTurn ? "black" : "white") + " wins");
            case INSUFFICIENT_MATERIAL -> System.out.println("Insufficient material, draw");
            case THREEFOLD_REPETITION -> System.out.println("Threefold repetition, draw");
            case FIFTY_MOVE_RULE -> System.out.println("Fifty move rule, draw");
        }
    }

    public void simulateMove(Move move) {
        simStack.push(new SimSnapshot(
                this.board.clone(),
                this.hasMoved.clone(),
                this.enPassantIdx,
                this.isWhiteTurn,
                this.halfmoveClock
        ));
        playMove(move, true);
    }

    public void unsimulateMove() {
        if (simStack.isEmpty()) return;

        SimSnapshot snap = simStack.pop();
        System.arraycopy(snap.board(), 0, this.board, 0, 64);
        System.arraycopy(snap.hasMoved(), 0, this.hasMoved, 0, 64);
        this.enPassantIdx = snap.enPassantIdx();
        this.isWhiteTurn = snap.isWhiteTurn();
        this.halfmoveClock = snap.halfmoveClock();
    }

    private boolean isBotTurn() {
        return botEngine != null && botEngine.isBotTurn(isWhiteTurn);
    }

    public boolean terminalPosition() { return outcome != null; }

    public PieceType[] getBoard() { return board.clone(); }
    public PieceType[] getBoardNoCopy() { return board; }
    public void setBoard(PieceType[] board) { this.board = board.clone(); }
    public List<Move> getLegalMoves() { return legalMoves; }

    public List<Integer> getAvailableMoves(int from) {
        List<Integer> availableMoves = new ArrayList<>();
        for (Move legalMove : legalMoves) {
            if (legalMove.from() == from) {
                availableMoves.add(legalMove.to());
            }
        }
        return availableMoves;
    }

    private void recordCurrentPosition() {
        String key = getPositionKey();
        positionCounts.merge(key, 1, Integer::sum);
    }

    public int getCurrentPositionCount() {
        return positionCounts.getOrDefault(getPositionKey(), 0);
    }

    private String getPositionKey() {
        StringBuilder sb = new StringBuilder(72);

        for (int i = 0; i < 64; i++) {
            PieceType p = board[i];
            sb.append(p == null ? '.' : (char) ('A' + p.ordinal()));
        }

        sb.append(isWhiteTurn ? 'w' : 'b');

        sb.append(!hasMoved[idx(7, 4)] && !hasMoved[idx(7, 7)] ? 'K' : '-');
        sb.append(!hasMoved[idx(7, 4)] && !hasMoved[idx(7, 0)] ? 'Q' : '-');
        sb.append(!hasMoved[idx(0, 4)] && !hasMoved[idx(0, 7)] ? 'k' : '-');
        sb.append(!hasMoved[idx(0, 4)] && !hasMoved[idx(0, 0)] ? 'q' : '-');

        sb.append(enPassantIdx);

        return sb.toString();
    }

    public int findKingIdx(boolean currentPlayer) {
        PieceType targetKing = isWhiteTurn ? PieceType.WHITE_KING : PieceType.BLACK_KING;
        if (!currentPlayer)
            targetKing = isWhiteTurn ? PieceType.BLACK_KING : PieceType.WHITE_KING;

        int kingIdx = -1;
        for (int i = 0; i < 64; ++i) {
            if (board[i] == targetKing) {
                kingIdx = i;
                break;
            }
        }

        if (kingIdx == -1) {
            throw new RuntimeException("Could not find king on the board");
        }

        return kingIdx;
    }

    public boolean[] getHasMoved() { return hasMoved; }
    public boolean isWhiteTurn() { return isWhiteTurn; }
    public void setWhiteTurn(boolean whiteTurn) { isWhiteTurn = whiteTurn; }
    public int getEnPassantIdx() { return enPassantIdx; }
    public Outcome getOutcome() { return outcome; }
    public int getHalfmoveClock() { return halfmoveClock; }

    public List<Move> getMoveHistory() { return moveHistory; }
}