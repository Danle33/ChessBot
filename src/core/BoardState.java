package core;

import Driver.Controller;
import core.GameRules.Outcome;

import javax.swing.*;
import javax.swing.Timer;
import java.util.*;

import static core.Utils.idx;

public class BoardState {

    private Controller controller;
    private BotEngine botEngine;

    private PieceType[] board = new PieceType[64];
    private List<Move> legalMoves = new ArrayList<>();
    private boolean[] hasMoved = new boolean[64];
    private int enPassantIdx = -1;
    private boolean isWhiteTurn = true;
    private int whiteKingIdx = -1, blackKingIdx = -1;

    private Outcome outcome = null;

    private boolean botThinking = false;

    private int halfmoveClock = 0;
    private long[] keyHistory = new long[512];
    private int plyIndex = 0;
    private List<Move> moveHistory = new ArrayList<>();
    private long currentPositionKey;

    private long initialWhiteNanos = 3L * 60 * 1_000_000_000L;
    private long initialBlackNanos = 2L * 60 * 1_000_000_000L;

    private long whiteNanos = initialWhiteNanos;
    private long blackNanos = initialBlackNanos;
    private long whiteIncrementNanos = 2L * 1_000_000_000L;
    private long blackIncrementNanos = 2L * 1_000_000_000L;

    private long lastTickNanos = -1L;

    private final Timer clockTimer = new Timer(100, e -> tickClock());

    private record SimSnapshot(
            PieceType[] board,
            boolean[] hasMoved,
            int enPassantIdx,
            boolean isWhiteTurn,
            int halfmoveClock,
            long currentPositionKey
    ) {}

    private final Deque<SimSnapshot> simStack = new ArrayDeque<>();

    public BoardState() {}

    public BoardState(Controller controller) {
        this.controller = controller;
        this.botEngine = controller.getBotEngine();
    }

    public void reset() {
        if (botThinking){
            System.out.println("Bot is still thinking, restart the app to reset");
            return;
        }
        clockTimer.stop();
        whiteNanos = initialWhiteNanos;
        blackNanos = initialBlackNanos;
        loadFromFen(FenParser.FEN_BEGIN);

        lastTickNanos = System.nanoTime();
        clockTimer.start();
        notifyClockUpdate();

        SwingUtilities.invokeLater(() -> {
            if (controller != null && controller.getChessFrame() != null){
                controller.getChessFrame().setFenText(getFen());
                controller.getChessFrame().setReports("/", "/");
            }

        });


        if (!terminalPosition() && botEngine != null && isBotTurn()) {
            requestBotMove();
        }
    }

    public void loadFromFen(String fen) {
        FenParser.load(this, fen);
    }

    public String getFen() {
        return FenParser.getFen(this);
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

        plyIndex = 0;
        this.currentPositionKey = getPositionKeyZobrist();
        recordCurrentPosition();

        whiteKingIdx = findKingIdx(true);
        blackKingIdx = findKingIdx(false);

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

    public void playMove(Move move){
        playMove(move, false);
    }

    public void playMove(Move move, boolean simulation) {
        // Todo: update king idx positions
        if (!simulation) {
            applyMoveClock();
        }

        PieceType movingPiece = board[move.from()];
        boolean isPawnMove = (movingPiece == PieceType.WHITE_PAWN || movingPiece == PieceType.BLACK_PAWN);
        boolean isCapture = (board[move.to()] != null || move.moveType() == MoveType.EN_PASSANT_CAPTURE);

        currentPositionKey = xorCastlingRights(currentPositionKey);

        if (isPawnMove || isCapture) {
            halfmoveClock = 0;
        } else {
            halfmoveClock++;
        }

        hasMoved[move.from()] = false;
        hasMoved[move.to()] = true;

        // hash the basic part of the move: jump + optional capture
        currentPositionKey = Zobrist.applyMove(currentPositionKey,
                movingPiece,
                move,
                (board[move.to()] != null ? board[move.to()] : null),
                (board[move.to()] != null ? move.to() : -1));

        if (enPassantIdx != -1) {
            currentPositionKey ^= Zobrist.EN_PASSANT_FILE_KEY[enPassantIdx % 8];
        }

        // En passant capture
        if (move.moveType() == MoveType.EN_PASSANT_CAPTURE) {
            int opponentPawnIdx = enPassantIdx + (board[move.from()].isWhite() ? 8 : -8);
            board[opponentPawnIdx] = null;

            currentPositionKey ^= Zobrist.getPieceKey((isWhiteTurn ? PieceType.BLACK_PAWN : PieceType.WHITE_PAWN), opponentPawnIdx);
        }

        // Pawn 2 squares
        if (move.moveType() == MoveType.PAWN_2_SQUARES) {
            enPassantIdx = move.from() + (board[move.from()].isWhite() ? -8 : 8);
            currentPositionKey ^= Zobrist.EN_PASSANT_FILE_KEY[enPassantIdx % 8];
        } else {
            enPassantIdx = -1;
        }

        movePiece(move.from(), move.to());

        // Promotion
        if (move.moveType() == MoveType.PROMOTION || move.moveType() == MoveType.CAPTURE_AND_PROMOTION) {
            board[move.to()] = move.pieceTypePromotion();
            currentPositionKey ^= Zobrist.getPieceKey(movingPiece, move.to());
            currentPositionKey ^= Zobrist.getPieceKey(move.pieceTypePromotion(), move.to());
        }

        // Castling
        if (move.moveType() == MoveType.CASTLE_SHORT) {
            int rookIdxFrom = move.to() + 1;
            int rookIdxTo = rookIdxFrom - 2;
            hasMoved[rookIdxFrom] = false;
            hasMoved[rookIdxTo] = true;
            movePiece(rookIdxFrom, rookIdxTo);

            currentPositionKey = Zobrist.applyMove(currentPositionKey,
                    (isWhiteTurn ? PieceType.WHITE_ROOK : PieceType.BLACK_ROOK),
                    new Move(rookIdxFrom, rookIdxTo),
                    null,
                    -1);

        } else if (move.moveType() == MoveType.CASTLE_LONG) {
            int rookIdxFrom = move.to() - 2;
            int rookIdxTo = rookIdxFrom + 3;
            hasMoved[rookIdxFrom] = false;
            hasMoved[rookIdxTo] = true;
            movePiece(rookIdxFrom, rookIdxTo);

            currentPositionKey = Zobrist.applyMove(currentPositionKey,
                    (isWhiteTurn ? PieceType.WHITE_ROOK : PieceType.BLACK_ROOK),
                    new Move(rookIdxFrom, rookIdxTo),
                    null,
                    -1);
        }

        currentPositionKey = xorCastlingRights(currentPositionKey);

        if (!simulation) {
            moveHistory.add(move);
        }

        postMoveUpdate(simulation);
    }

    private long xorCastlingRights(long key) {
        if (board[idx(7, 4)] == PieceType.WHITE_KING && board[idx(7, 7)] == PieceType.WHITE_ROOK
                && !hasMoved[idx(7, 4)] && !hasMoved[idx(7, 7)]) {
            key ^= Zobrist.K_CASTLING_ALLOWED_KEY;
        }
        if (board[idx(7, 4)] == PieceType.WHITE_KING && board[idx(7, 0)] == PieceType.WHITE_ROOK
                && !hasMoved[idx(7, 4)] && !hasMoved[idx(7, 0)]) {
            key ^= Zobrist.Q_CASTLING_ALLOWED_KEY;
        }
        if (board[idx(0, 4)] == PieceType.BLACK_KING && board[idx(0, 7)] == PieceType.BLACK_ROOK
                && !hasMoved[idx(0, 4)] && !hasMoved[idx(0, 7)]) {
            key ^= Zobrist.k_CASTLING_ALLOWED_KEY;
        }
        if (board[idx(0, 4)] == PieceType.BLACK_KING && board[idx(0, 0)] == PieceType.BLACK_ROOK
                && !hasMoved[idx(0, 4)] && !hasMoved[idx(0, 0)]) {
            key ^= Zobrist.q_CASTLING_ALLOWED_KEY;
        }
        return key;
    }

    private void movePiece(int from, int to) {
        board[to] = board[from];
        board[from] = null;
    }

    private void postMoveUpdate(boolean simulation) {
        isWhiteTurn = !isWhiteTurn;
        currentPositionKey ^= Zobrist.BLACK_TO_MOVE_KEY;

        recordCurrentPosition();
        if (simulation) return;

        SwingUtilities.invokeLater(() -> {
            if (controller != null && controller.getChessFrame() != null){
                controller.getChessFrame().setFenText(getFen());
            }
        });

        legalMoves = generateLegalMoves();

        if (controller != null && controller.getBoardPanel() != null) {
            SwingUtilities.invokeLater(() -> {
                controller.getBoardPanel().fetchBoard();
            });

        }

        if (halfmoveClock == 0) {
            keyHistory[0] = currentPositionKey;
            plyIndex = 1;
        }

        outcome = GameRules.evaluateOutcome(this, legalMoves);
        if (outcome != null) {
            clockTimer.stop();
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

    // isolated copy for background search to avoid race conditions with live board
    public BoardState copyForSearch() {
        BoardState copy = new BoardState();
        copy.board = this.board.clone();
        copy.hasMoved = this.hasMoved.clone();
        copy.enPassantIdx = this.enPassantIdx;
        copy.isWhiteTurn = this.isWhiteTurn;
        copy.outcome = this.outcome;
        copy.legalMoves = new ArrayList<>(this.legalMoves);
        copy.halfmoveClock = this.halfmoveClock;
        copy.keyHistory = this.keyHistory.clone();
        copy.plyIndex = this.plyIndex;
        copy.moveHistory = new ArrayList<>(this.moveHistory);
        copy.currentPositionKey = this.currentPositionKey;
        copy.whiteKingIdx = this.whiteKingIdx;
        copy.blackKingIdx = this.blackKingIdx;

        copy.whiteNanos = this.whiteNanos;
        copy.blackNanos = this.blackNanos;
        copy.whiteIncrementNanos = this.whiteIncrementNanos;
        copy.blackIncrementNanos = this.blackIncrementNanos;

        return copy;
    }

    private void requestBotMove() {
        if (botThinking || botEngine == null) return;

        botThinking = true;
        BoardState searchCopy = copyForSearch();

        new SwingWorker<Move, Void>() {
            @Override
            protected Move doInBackground() {
                return botEngine.fetchMove(searchCopy);
            }

            @Override
            protected void done() {
                botThinking = false;
                try {
                    Move bestMove = get();
                    if (bestMove != null && !terminalPosition()) {
                        playMove(bestMove);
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
            case TIMEOUT -> System.out.println("Timeout, " + (whiteNanos <= 0 ? "black" : "white") + " wins");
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
                this.halfmoveClock,
                this.currentPositionKey
        ));
        playMove(move, true);
    }

    public void unsimulateMove() {
        if (simStack.isEmpty()) return;

        unrecordCurrentPosition();
        SimSnapshot snap = simStack.pop();
        System.arraycopy(snap.board(), 0, this.board, 0, 64);
        System.arraycopy(snap.hasMoved(), 0, this.hasMoved, 0, 64);
        this.enPassantIdx = snap.enPassantIdx();
        this.isWhiteTurn = snap.isWhiteTurn();
        this.halfmoveClock = snap.halfmoveClock();
        this.currentPositionKey = snap.currentPositionKey();
    }

    private boolean isBotTurn() {
        return botEngine != null && botEngine.isBotTurn(isWhiteTurn);
    }

    public boolean terminalPosition() {
        return outcome != null;
    }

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
        keyHistory[plyIndex++] = currentPositionKey;
    }

    private void unrecordCurrentPosition() {
        --plyIndex;
    }

    public String getPositionKeyString() {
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

    public long getPositionKeyZobrist() {
        return Zobrist.getPositionKey(this);
    }

    private int findKingIdx(boolean currentPlayer) {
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

    // --- Clock & Time Control ---

    public void setTimeControl(int whiteSecs, int whiteIncSecs, int blackSecs, int blackIncSecs) {
        this.initialWhiteNanos = whiteSecs * 1_000_000_000L;
        this.whiteNanos = initialWhiteNanos;
        this.whiteIncrementNanos = whiteIncSecs * 1_000_000_000L;

        this.initialBlackNanos = blackSecs * 1_000_000_000L;
        this.blackNanos = initialBlackNanos;
        this.blackIncrementNanos = blackIncSecs * 1_000_000_000L;

        this.lastTickNanos = -1L;
    }

    public boolean consumeTimeAndCheckFlag(boolean whiteTurn, long elapsedNanos) {
        if (whiteTurn) {
            whiteNanos -= elapsedNanos;
            if (whiteNanos <= 0) {
                whiteNanos = 0;
                outcome = Outcome.TIMEOUT;
                return true;
            }
        } else {
            blackNanos -= elapsedNanos;
            if (blackNanos <= 0) {
                blackNanos = 0;
                outcome = Outcome.TIMEOUT;
                return true;
            }
        }
        return false;
    }

    public void addIncrement(boolean whiteTurn) {
        if (whiteTurn) {
            whiteNanos += whiteIncrementNanos;
        } else {
            blackNanos += blackIncrementNanos;
        }
    }

    private void tickClock() {
        if (terminalPosition() || lastTickNanos == -1L) {
            clockTimer.stop();
            return;
        }

        long now = System.nanoTime();
        long elapsed = now - lastTickNanos;
        lastTickNanos = now;

        if (isWhiteTurn) {
            whiteNanos -= elapsed;
            if (whiteNanos <= 0) {
                whiteNanos = 0;
                onTimeout();
            }
        } else {
            blackNanos -= elapsed;
            if (blackNanos <= 0) {
                blackNanos = 0;
                onTimeout();
            }
        }

        notifyClockUpdate();
    }

    private void applyMoveClock() {
        if (lastTickNanos == -1L) return;

        long now = System.nanoTime();
        long elapsed = now - lastTickNanos;
        if (isWhiteTurn) {
            whiteNanos = Math.max(0, whiteNanos - elapsed) + whiteIncrementNanos;
        } else {
            blackNanos = Math.max(0, blackNanos - elapsed) + blackIncrementNanos;
        }
        lastTickNanos = now;
        notifyClockUpdate();
    }

    private void onTimeout() {
        clockTimer.stop();
        outcome = Outcome.TIMEOUT;
        if (controller != null) printOutcome();
    }

    private void notifyClockUpdate() {
        if (controller != null && controller.getChessFrame() != null) {
            SwingUtilities.invokeLater(() -> {
                controller.getChessFrame().updateClocks();
            });

        }
    }

    // Getters and setters

    public PieceType[] getBoard() { return board.clone(); }
    public PieceType[] getBoardNoCopy() { return board; }
    public void setBoard(PieceType[] board) { this.board = board.clone(); }
    public List<Move> getLegalMoves() { return legalMoves; }
    public boolean[] getHasMoved() { return hasMoved; }
    public boolean isWhiteTurn() { return isWhiteTurn; }
    public void setWhiteTurn(boolean whiteTurn) { isWhiteTurn = whiteTurn; }
    public int getEnPassantIdx() { return enPassantIdx; }
    public Outcome getOutcome() { return outcome; }
    public int getHalfmoveClock() { return halfmoveClock; }
    public List<Move> getMoveHistory() { return moveHistory; }
    public long getCurrentPositionKey() { return currentPositionKey; }
    public int getPlyIndex() { return plyIndex; }

    public long[] getKeyHistory() { return keyHistory; }

    public long getWhiteNanos() { return whiteNanos; }
    public void setWhiteNanos(long whiteNanos) { this.whiteNanos = whiteNanos; }
    public long getBlackNanos() { return blackNanos; }
    public void setBlackNanos(long blackNanos) { this.blackNanos = blackNanos; }
    public long getWhiteIncrementNanos() { return whiteIncrementNanos; }
    public void setWhiteIncrementNanos(long whiteIncrementNanos) { this.whiteIncrementNanos = whiteIncrementNanos; }
    public long getBlackIncrementNanos() { return blackIncrementNanos; }
    public void setBlackIncrementNanos(long blackIncrementNanos) { this.blackIncrementNanos = blackIncrementNanos; }

    public Controller getController() {return controller;}
    public void setController(Controller controller) {this.controller = controller;}

    public int getWhiteKingIdx() {return whiteKingIdx;}
    public int getBlackKingIdx() {return blackKingIdx;}
}