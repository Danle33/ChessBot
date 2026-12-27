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

    public static final int WHITE_PAWNS_BB_IDX = 0;
    public static final int WHITE_ROOKS_BB_IDX = 1;
    public static final int WHITE_KNIGHTS_BB_IDX = 2;
    public static final int WHITE_BISHOPS_BB_IDX = 3;
    public static final int WHITE_QUEENS_BB_IDX = 4;
    public static final int WHITE_KINGS_BB_IDX = 5;
    public static final int BLACK_PAWNS_BB_IDX = 6;
    public static final int BLACK_ROOKS_BB_IDX = 7;
    public static final int BLACK_KNIGHTS_BB_IDX = 8;
    public static final int BLACK_BISHOPS_BB_IDX = 9;
    public static final int BLACK_QUEENS_BB_IDX = 10;
    public static final int BLACK_KINGS_BB_IDX = 11;

    private long[] piecesBB = new long[12];

    public static final int ALL_WHITE_OCC_BB_IDX = 0;
    public static final int ALL_BLACK_OCC_BB_IDX = 1;
    public static final int COMBINED_OCC_BB_IDX = 2;

    public static final int COLOR_WHITE_BB = 0;
    public static final int COLOR_BLACK_BB = 1;

    private long[] occBB = new long[3];

    private PieceType[] board = new PieceType[64];

    private int whiteKingIdx = -1;
    private int blackKingIdx = -1;

    private static final int K_CASTLING_RIGHT_BB = 1;
    private static final int Q_CASTLING_RIGHT_BB = 2;
    private static final int k_CASTLING_RIGHT_BB = 4;
    private static final int q_CASTLING_RIGHT_BB = 8;

    private int castlingRights = 15;

    private int enPassantIdx = -1; // // behind the just-moved pawn
    private int halfmoveClock = 0;
    private long currentPositionKey;

    private List<Move> legalMoves = new ArrayList<>();
    private boolean[] hasMoved = new boolean[64];
    private boolean isWhiteTurn = true;

    private Outcome outcome = null;

    private boolean botThinking = false;

    private long[] keyHistory = new long[512];
    private int plyIndex = 0;
    private List<Move> moveHistory = new ArrayList<>();

    private long initialWhiteNanos = 3L * 60 * 1_000_000_000L;
    private long initialBlackNanos = 2L * 60 * 1_000_000_000L;

    private long whiteNanos = initialWhiteNanos;
    private long blackNanos = initialBlackNanos;
    private long whiteIncrementNanos = 2L * 1_000_000_000L;
    private long blackIncrementNanos = 2L * 1_000_000_000L;

    private long lastTickNanos = -1L;

    private final Timer clockTimer = new Timer(100, e -> tickClock());

    /*private record SimSnapshot(
            PieceType[] board,
            boolean[] hasMoved,
            int enPassantIdx,
            int halfmoveClock,
            long currentPositionKey,
            int whiteKingIdx,
            int blackKingIdx
    ) {}*/

    //private final Deque<SimSnapshot> simStack = new ArrayDeque<>();

    private static final class UndoEntry {
        Move move;
        PieceType movingPiece;
        PieceType capturedPiece;
        int capturedPieceIdx;
        boolean movingPieceMoved;
        boolean capturedPieceMoved;
        PieceType movingRook;
        int rookIdxFrom;
        int rookIdxTo;
        int enPassantIdx;
        int halfmoveClock;
        long positionKey;
        int whiteKingIdx;
        int blackKingIdx;
        int castlingRights;
    }

    private final UndoEntry[] simStack = createSimStack();
    private int simStackIndex = 0; // points to the first available slot

    private static UndoEntry[] createSimStack() {
        UndoEntry[] stack = new UndoEntry[512];
        for (int i = 0; i < stack.length; i++) {
            stack[i] = new UndoEntry();
        }
        return stack;
    }

    public BoardState() {}

    public BoardState(Controller controller) {
        this.controller = controller;
        this.botEngine = controller.getBotEngine();
    }

    public void reset() {
        if (botThinking){
            System.out.println("Bot is still thinking,\nrestart the app to reset");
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
        initBitboards();
        this.enPassantIdx = enPassantIdx;
        this.isWhiteTurn = isWhiteTurn;
        this.halfmoveClock = halfmoveClock;
        this.outcome = null;
        this.simStackIndex = 0;
        this.moveHistory.clear();

        plyIndex = 0;
        this.currentPositionKey = getPositionKeyZobrist();
        recordCurrentPosition();

        whiteKingIdx = -1;
        blackKingIdx = -1;
        for (int i = 0; i < 64; ++i) {
            if (board[i] == PieceType.WHITE_KING) whiteKingIdx = i;
            else if (board[i] == PieceType.BLACK_KING) blackKingIdx = i;
        }

        this.legalMoves = generateLegalMoves();
        this.outcome = GameRules.evaluateOutcome(this, legalMoves);
    }

    private void initBitboards() {
        Arrays.fill(piecesBB, 0L);
        Arrays.fill(occBB, 0L);

        for (int i = 0; i < 64; ++i) {
            PieceType piece = board[i];
            if (piece == null) continue;

            long bit = 1L << i;
            piecesBB[piece.ordinal()] |= bit;
            int color = piece.isWhite() ? ALL_WHITE_OCC_BB_IDX : ALL_BLACK_OCC_BB_IDX;
            occBB[color] |= bit;
            occBB[COMBINED_OCC_BB_IDX] |= bit;
        }

        castlingRights = 0;
        if (board[idx(7, 4)] == PieceType.WHITE_KING && board[idx(7, 7)] == PieceType.WHITE_ROOK
                && !hasMoved[idx(7, 4)] && !hasMoved[idx(7, 7)]) {
            castlingRights |= K_CASTLING_RIGHT_BB;
        }
        if (board[idx(7, 4)] == PieceType.WHITE_KING && board[idx(7, 0)] == PieceType.WHITE_ROOK
                && !hasMoved[idx(7, 4)] && !hasMoved[idx(7, 0)]) {
            castlingRights |= Q_CASTLING_RIGHT_BB;
        }
        if (board[idx(0, 4)] == PieceType.BLACK_KING && board[idx(0, 7)] == PieceType.BLACK_ROOK
                && !hasMoved[idx(0, 4)] && !hasMoved[idx(0, 7)]) {
            castlingRights |= k_CASTLING_RIGHT_BB;
        }
        if (board[idx(0, 4)] == PieceType.BLACK_KING && board[idx(0, 0)] == PieceType.BLACK_ROOK
                && !hasMoved[idx(0, 4)] && !hasMoved[idx(0, 0)]) {
            castlingRights |= q_CASTLING_RIGHT_BB;
        }
    }

    public void assertBitboardsSync() {
        long[] expectedPieces = new long[12];
        long[] expectedOcc = new long[3];

        for (int i = 0; i < 64; i++) {
            PieceType p = board[i];
            if (p == null) continue;

            long bit = 1L << i;
            expectedPieces[p.ordinal()] |= bit;
            int color = p.isWhite() ? ALL_WHITE_OCC_BB_IDX : ALL_BLACK_OCC_BB_IDX;
            expectedOcc[color] |= bit;
            expectedOcc[COMBINED_OCC_BB_IDX] |= bit;
        }

        for (int i = 0; i < 12; i++) {
            if (piecesBB[i] != expectedPieces[i]) {
                throw new IllegalStateException(
                        "Desync u piecesBB[" + i + "] (" + PieceType.values()[i] + ")\n" +
                                "Actual:   " + Long.toHexString(piecesBB[i]) + "\n" +
                                "Expected: " + Long.toHexString(expectedPieces[i]) + "\n" +
                                "FEN: " + getFen()
                );
            }
        }

        for (int i = 0; i < 3; i++) {
            if (occBB[i] != expectedOcc[i]) {
                throw new IllegalStateException(
                        "Desync u occBB[" + i + "]\n" +
                                "Actual:   " + Long.toHexString(occBB[i]) + "\n" +
                                "Expected: " + Long.toHexString(expectedOcc[i]) + "\n" +
                                "FEN: " + getFen()
                );
            }
        }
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

    private void playMove(Move move, boolean simulation) {
        if (!simulation) {
            applyMoveClock();
        }

        PieceType movingPiece = board[move.from()];
        if (movingPiece == PieceType.WHITE_KING){
            whiteKingIdx = move.to();
        }
        else if (movingPiece == PieceType.BLACK_KING){
            blackKingIdx = move.to();
        }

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

            removePiece(
                    board[move.from()].isWhite() ? PieceType.BLACK_PAWN : PieceType.WHITE_PAWN,
                    opponentPawnIdx
            );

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
            removePiece(movingPiece, move.to());
            putPiece(move.pieceTypePromotion(), move.to());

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
            System.out.println(piecesBB[WHITE_PAWNS_BB_IDX]);
        }

        postMoveUpdate(simulation);
    }

    public void simulateMove(Move move) {
        PieceType movingPiece = board[move.from()];

        int capturedPieceIdx = move.to();
        if (move.moveType() == MoveType.EN_PASSANT_CAPTURE) {
            capturedPieceIdx = this.enPassantIdx + (movingPiece.isWhite() ? 8 : -8);
        }

        UndoEntry snap = simStack[simStackIndex++];
        snap.move = move;
        snap.movingPiece = movingPiece;
        snap.capturedPieceIdx = capturedPieceIdx;
        snap.capturedPiece = board[capturedPieceIdx];
        snap.movingPieceMoved = hasMoved[move.from()];
        snap.capturedPieceMoved = hasMoved[capturedPieceIdx];

        if (move.moveType() == MoveType.CASTLE_SHORT) {
            snap.rookIdxFrom = move.to() + 1;
            snap.rookIdxTo = snap.rookIdxFrom - 2;
            snap.movingRook = board[snap.rookIdxFrom];
        } else if (move.moveType() == MoveType.CASTLE_LONG) {
            snap.rookIdxFrom = move.to() - 2;
            snap.rookIdxTo = snap.rookIdxFrom + 3;
            snap.movingRook = board[snap.rookIdxFrom];
        } else {
            snap.rookIdxFrom = -1;
            snap.rookIdxTo = -1;
            snap.movingRook = null;
        }

        snap.enPassantIdx = this.enPassantIdx;
        snap.halfmoveClock = this.halfmoveClock;
        snap.positionKey = this.currentPositionKey;
        snap.whiteKingIdx = this.whiteKingIdx;
        snap.blackKingIdx = this.blackKingIdx;
        snap.castlingRights = this.castlingRights;

        playMove(move, true);
    }

    public void unsimulateMove() {
        if (simStackIndex == 0) return;

        unrecordCurrentPosition();
        UndoEntry snap = simStack[--simStackIndex];
        Move move = snap.move;

        removePiece(board[move.to()], move.to());
        putPiece(snap.movingPiece, move.from());

        hasMoved[move.from()] = snap.movingPieceMoved;
        hasMoved[move.to()] = (move.moveType() == MoveType.EN_PASSANT_CAPTURE) ? false : snap.capturedPieceMoved;

        if (snap.capturedPiece != null && snap.capturedPieceIdx != -1) {
            putPiece(snap.capturedPiece, snap.capturedPieceIdx);
            hasMoved[snap.capturedPieceIdx] = snap.capturedPieceMoved;
        }

        if (snap.rookIdxFrom != snap.rookIdxTo) {
            removePiece(snap.movingRook, snap.rookIdxTo);
            putPiece(snap.movingRook, snap.rookIdxFrom);
            hasMoved[snap.rookIdxTo] = false;
            hasMoved[snap.rookIdxFrom] = false;
        }

        this.castlingRights = snap.castlingRights;
        this.enPassantIdx = snap.enPassantIdx;
        this.halfmoveClock = snap.halfmoveClock;
        this.currentPositionKey = snap.positionKey;
        this.whiteKingIdx = snap.whiteKingIdx;
        this.blackKingIdx = snap.blackKingIdx;
        this.isWhiteTurn = !this.isWhiteTurn;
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
        PieceType moving = board[from];
        if (board[to] != null) {
            removePiece(board[to], to);
        }
        removePiece(moving, from);
        putPiece(moving, to);
    }

    private void putPiece(PieceType piece, int sq) {
        if (piece == null) return;

        int color = piece.getColor().ordinal();

        long bit = 1L << sq;
        piecesBB[piece.ordinal()] |= bit;
        occBB[color] |= bit;
        occBB[COMBINED_OCC_BB_IDX] |= bit;
        board[sq] = piece;
    }

    private void removePiece(PieceType piece, int sq) {
        if (piece == null) return;

        int color = piece.getColor().ordinal();

        long bit = 1L << sq;
        piecesBB[piece.ordinal()] ^= bit;
        occBB[color] ^= bit;
        occBB[COMBINED_OCC_BB_IDX] ^= bit;
        board[sq] = null;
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

        copy.piecesBB = this.piecesBB.clone();
        copy.occBB = this.occBB.clone();
        copy.castlingRights = this.castlingRights;

        copy.enPassantIdx = this.enPassantIdx;
        copy.isWhiteTurn = this.isWhiteTurn;
        copy.outcome = this.outcome;
        copy.legalMoves = new ArrayList<>(this.legalMoves);
        copy.halfmoveClock = this.halfmoveClock;
        copy.keyHistory = this.keyHistory.clone();
        copy.plyIndex = this.plyIndex;
        copy.simStackIndex = 0;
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

    // --- clock and time control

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