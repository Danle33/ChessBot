package core;

import java.util.List;

public class Perft {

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
    public static final String FEN_SMOTHERED_MATE = "1k6/8/6q1/8/8/n7/PN6/K6R b - - 0 1";

    public static long perft(BoardState boardState, int depth) {
        if (depth == 0) return 1;

        List<Move> moves = MoveGenerator.generateLegalMoves(boardState, MoveGenerator.Mode.OFFICIAL);
        if (depth == 1) return moves.size();

        long nodes = 0;
        for (Move move : moves) {
            boardState.simulateMove(move);
            boardState.assertBitboardsSync();
            nodes += perft(boardState, depth - 1);
            boardState.unsimulateMove();
            boardState.assertBitboardsSync();
        }
        return nodes;
    }

    public static void perftDivide(BoardState boardState, int depth) {
        List<Move> moves = MoveGenerator.generateLegalMoves(boardState, MoveGenerator.Mode.OFFICIAL);
        long total = 0;

        for (Move move : moves) {
            boardState.simulateMove(move);
            long nodes = perft(boardState, depth - 1);
            boardState.unsimulateMove();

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

    private static void runPerftSuite(BoardState bs, String label, String fen, long... expectedNodes) {
        boolean allPassed = true;

        for (int i = 0; i < expectedNodes.length; i++) {
            int d = i + 1;
            long expected = expectedNodes[i];

            bs.loadFromFen(fen);
            long t0 = System.nanoTime();
            long nodes = perft(bs, d);
            double elapsedMs = (System.nanoTime() - t0) / 1_000_000.0;

            boolean ok = (nodes == expected);
            if (!ok) {
                allPassed = false;
            }

            if (ok) {
                System.out.printf("%s d%d = %d (%.1f ms) [OK]%n", label, d, nodes, elapsedMs);
            } else {
                System.out.printf("%s d%d = %d (expected %d) (%.1f ms) [FAIL]%n", label, d, nodes, expected, elapsedMs);
            }
        }

        System.out.printf("=> %s: %s%n%n", label, allPassed ? "PASSED" : "FAILED");
    }

    public static void main(String[] args) {
        BoardState bs = new BoardState();

        runPerftSuite(bs, "Start", FenParser.FEN_BEGIN,
                20L, 400L, 8_902L, 197_281L, 4_865_609L);

        runPerftSuite(bs, "Kiwipete", FEN_KIWIPETE,
                48L, 2_039L, 97_862L, 4_085_603L);
    }
}