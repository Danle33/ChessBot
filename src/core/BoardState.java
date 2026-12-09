package core;

import Driver.Controller;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;

import static core.Utils.idx;

public class BoardState {

    public static final String FEN_BEGIN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
    public static final String FEN_KIWIPETE = "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1";
    public static final String FEN_ILLEGAL_ENPASSANT = "8/3p4/8/K1P4r/8/6k1/8/8 b - - 0 1";
    public static final String FEN_BLOCK_CHECK_DISCOVER_CHECK = "4k3/8/8/8/4N3/q3R3/4K3/8 b - - 0 1";
    public static final String FEN_DOUBLE_CHECK = "4k3/3N4/8/1Q3r2/1q6/8/4K3/8 w - - 0 1";
    public static final String FEN_ENPASSANT_HANDLES_CHECK = "8/8/8/4pP2/3K4/8/8/7k w - e6 0 1";
    public static final String FEN_ILLEGAL_ENPASSANT_2 = "7b/8/8/3pP3/8/8/1K6/7k w - d6 0 1";
    public static final String FEN_PAWN_PREVENTS_SHORT_CASTLE = "4k3/8/8/8/8/8/7p/R3K2R w KQ - 0 1";
    public static final String FEN_CASTLE_ALLOWED = "4k3/8/8/8/8/8/1r6/R3K2R w KQ - 0 1";
    public static final String FEN_CAPTURE_PROMOTION_ILLEGAL = "2b1k3/1P6/K7/8/8/8/8/8 w - - 0 1";
    public static final String FEN_LOSING_CASTLING_RIGHTS = "b3k3/8/8/8/8/8/8/R3K2R b KQ - 0 1";

    private Controller controller;
    private BotEngine botEngine;

    private PieceType[] board = new PieceType[64];
    private List<Move> legalMoves = new ArrayList<>();
    private boolean[] hasMoved = new boolean[64];
    private int enPassantIdx = -1;

    private boolean isWhiteTurn = true;

    private record SimSnapshot(
            PieceType[] board,
            boolean[] hasMoved,
            int enPassantIdx,
            boolean isWhiteTurn
    ) {}

    private final Deque<SimSnapshot> simStack = new ArrayDeque<>();

    public enum Outcome {
        CHECKMATE, STALEMATE, TIMEOUT, RESIGNATION, INSUFFICIENT_MATERIAL, THREEFOLD_REPETITION, FIFTY_MOVE_RULE
    }

    private Outcome outcome = null;

    // Headless constructor for standalone perft / engine tests without Swing UI
    public BoardState() {}

    public BoardState(Controller controller) {
        this.controller = controller;
        this.botEngine = controller.getBotEngine();
    }

    public void reset() {
        loadFromFen(FEN_LOSING_CASTLING_RIGHTS);
    }

    public List<Move> generateLegalMoves() {
        return MoveGenerator.generateLegalMoves(this, MoveGenerator.Mode.OFFICIAL);
    }

    // Checks and returns all moves that user wanted
    // Returns multiple moves only in case of a promotion, because they all have the same from and to indexes
    public List<Move> checkMove(int from, int to) {
        List<Move> wantedMoves = new ArrayList<>();
        for (Move legalMove : legalMoves) {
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
        } else {
            enPassantIdx = -1;
        }

        movePiece(move.from(), move.to());

        // Handle promotion
        if (move.moveType() == MoveType.PROMOTION || move.moveType() == MoveType.CAPTURE_AND_PROMOTION) {
            board[move.to()] = move.pieceTypePromotion();
        }

        // Handle castling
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

        if (!simulation) {
            postMoveUpdate();
        }
    }

    // Move a singular piece, gets called two times in case of castling
    private void movePiece(int from, int to) {
        board[to] = board[from];
        board[from] = null;
    }

    private void postMoveUpdate() {
        isWhiteTurn = !isWhiteTurn;
        legalMoves = generateLegalMoves();

        if (controller != null && controller.getBoardPanel() != null) {
            controller.getBoardPanel().fetchBoard();
        }

        decideOutcome();
        if (outcome != null) {
            switch (outcome) {
                case Outcome.CHECKMATE -> System.out.println("Checkmate, " + (isWhiteTurn ? "black" : "white") + " wins");
                case Outcome.STALEMATE -> System.out.println("Stalemate, draw");
                case Outcome.TIMEOUT -> System.out.println("Timeout, " + (isWhiteTurn ? "black" : "white") + " wins");
                case Outcome.RESIGNATION -> System.out.println("Resignation, " + (isWhiteTurn ? "black" : "white") + " wins");
                case Outcome.INSUFFICIENT_MATERIAL -> System.out.println("Insufficient material, draw");
                case Outcome.THREEFOLD_REPETITION -> System.out.println("Threefold repetition, draw");
                case Outcome.FIFTY_MOVE_RULE -> System.out.println("Fifty move rule, draw");
                default -> throw new IllegalArgumentException("Invalid outcome");
            }
            return;
        }

        if (botEngine != null && isBotTurn()) {
            // playMove(botEngine.fetchMove(), false);
        }
    }

    private void decideOutcome() {
        if (legalMoves.isEmpty()) {
            if (kingInCheck()) {
                outcome = Outcome.CHECKMATE;
            } else {
                outcome = Outcome.STALEMATE;
            }
        }

        // TODO: handle other outcomes
    }

    private boolean kingInCheck() {
        int kingIdx = -1;
        PieceType targetKing = isWhiteTurn ? PieceType.WHITE_KING : PieceType.BLACK_KING;

        for (int i = 0; i < 64; ++i) {
            if (board[i] == targetKing) {
                kingIdx = i;
                break;
            }
        }

        if (kingIdx == -1) throw new RuntimeException("Could not find king on the board");

        // Generate opponents pseudo legal attacks (even pinned opponent pieces still give check)
        isWhiteTurn = !isWhiteTurn;
        List<Move> opponentAttacks = MoveGenerator.generateLegalMoves(this, MoveGenerator.Mode.KING_CHECK_SIMULATION);
        isWhiteTurn = !isWhiteTurn;

        for (Move move : opponentAttacks) {
            if ((move.moveType() == MoveType.CAPTURE || move.moveType() == MoveType.CAPTURE_AND_PROMOTION)
                    && move.to() == kingIdx) {
                return true;
            }
        }

        return false;
    }

    private boolean isBotTurn() {
        return (isWhiteTurn && botEngine.isWhite()) || (!isWhiteTurn && !botEngine.isWhite());
    }

    public void simulateMove(Move move) {
        simStack.push(new SimSnapshot(
                this.board.clone(),
                this.hasMoved.clone(),
                this.enPassantIdx,
                this.isWhiteTurn
        ));

        playMove(move, true);
        isWhiteTurn = !isWhiteTurn;
    }

    public void unsimulateMove() {
        if (simStack.isEmpty()) return;

        SimSnapshot snap = simStack.pop();
        System.arraycopy(snap.board(), 0, this.board, 0, 64);
        System.arraycopy(snap.hasMoved(), 0, this.hasMoved, 0, 64);
        this.enPassantIdx = snap.enPassantIdx();
        this.isWhiteTurn = snap.isWhiteTurn();
    }

    public long perft(int depth) {
        if (depth == 0) return 1;

        List<Move> moves = MoveGenerator.generateLegalMoves(this, MoveGenerator.Mode.OFFICIAL);
        if (depth == 1) return moves.size();

        long nodes = 0;
        for (Move move : moves) {
            simulateMove(move);
            nodes += perft(depth - 1);
            unsimulateMove();
        }
        return nodes;
    }

    public void perftDivide(int depth) {
        List<Move> moves = MoveGenerator.generateLegalMoves(this, MoveGenerator.Mode.OFFICIAL);
        long total = 0;

        for (Move move : moves) {
            simulateMove(move);
            long nodes = perft(depth - 1);
            unsimulateMove();

            String promo = (move.moveType() == MoveType.PROMOTION || move.moveType() == MoveType.CAPTURE_AND_PROMOTION)
                    ? "=" + move.pieceTypePromotion().name()
                    : "";
            System.out.println(idxToSquare(move.from()) + idxToSquare(move.to()) + promo + ": " + nodes);
            total += nodes;
        }

        System.out.println("Total (depth " + depth + "): " + total);
    }

    private static String idxToSquare(int idx) {
        int row = idx / 8;
        int col = idx % 8;
        return "" + (char) ('a' + col) + (8 - row);
    }

    public void loadFromFen(String fen) {
        Arrays.fill(board, null);
        hasMoved = new boolean[64];
        enPassantIdx = -1;
        isWhiteTurn = true;
        outcome = null;
        simStack.clear();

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

        legalMoves = generateLegalMoves();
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
            if (legalMove.from() == from) {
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

    public Outcome getOutcome() { return outcome; }
}