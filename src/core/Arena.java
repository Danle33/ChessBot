package core;

import core.bots.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

public class Arena {

    private static final int MAX_PLIES = 150;
    private static final int EXTRA_RANDOM_PLIES = 2;

    public static void playMatch(Supplier<ChessBot> botAFactory, Supplier<ChessBot> botBFactory, int totalGames) {
        int pairs = totalGames / 2;
        int threads = Math.max(1, Runtime.getRuntime().availableProcessors() - 2);

        String nameA = botAFactory.get().getName();
        String nameB = botBFactory.get().getName();

        System.out.printf("Starting match: %s vs %s (%d games on %d threads)...%n",
                nameA, nameB, pairs * 2, threads);

        AtomicInteger winsA = new AtomicInteger();
        AtomicInteger winsB = new AtomicInteger();
        AtomicInteger draws = new AtomicInteger();
        AtomicInteger completed = new AtomicInteger();

        AtomicLong totalTimeA = new AtomicLong();
        AtomicLong totalTimeB = new AtomicLong();
        AtomicInteger movesA = new AtomicInteger();
        AtomicInteger movesB = new AtomicInteger();

        long matchStart = System.currentTimeMillis();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Future<?>> tasks = new ArrayList<>();

        for (int p = 0; p < pairs; p++) {
            final int pairIndex = p;
            final long seed = 42L + p;

            tasks.add(pool.submit(() -> {
                ChessBot botA = botAFactory.get();
                ChessBot botB = botBFactory.get();

                BoardState opening = createBookOpening(pairIndex, seed);

                for (int side = 0; side < 2; side++) {
                    boolean aIsWhite = (side == 0);
                    ChessBot white = aIsWhite ? botA : botB;
                    ChessBot black = aIsWhite ? botB : botA;

                    BoardState bs = opening.copyForSearch();
                    int plies = 0;

                    while (!bs.terminalPosition() && plies < MAX_PLIES) {
                        ChessBot current = bs.isWhiteTurn() ? white : black;

                        long t0 = System.nanoTime();
                        Move move = current.chooseMove(bs);
                        long elapsed = System.nanoTime() - t0;

                        if (current == botA) {
                            totalTimeA.addAndGet(elapsed);
                            movesA.incrementAndGet();
                        } else {
                            totalTimeB.addAndGet(elapsed);
                            movesB.incrementAndGet();
                        }

                        bs.playMove(move, false);
                        plies++;
                    }

                    if (bs.getOutcome() == GameRules.Outcome.CHECKMATE) {
                        boolean whiteWon = !bs.isWhiteTurn();
                        if (whiteWon == aIsWhite) winsA.incrementAndGet();
                        else winsB.incrementAndGet();
                    } else {
                        draws.incrementAndGet();
                    }

                    int done = completed.incrementAndGet();
                    if (done % 5 == 0 || done == pairs * 2) {
                        System.out.printf("Progress: %d / %d (Wins: %d, Losses: %d, Draws: %d)%n",
                                done, pairs * 2, winsA.get(), winsB.get(), draws.get());
                    }
                }
            }));
        }

        for (Future<?> task : tasks) {
            try {
                task.get();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        pool.shutdown();

        long matchMs = System.currentTimeMillis() - matchStart;
        int wA = winsA.get(), wB = winsB.get(), d = draws.get();
        int played = wA + wB + d;
        double scorePctA = played > 0 ? ((wA + 0.5 * d) / played) * 100.0 : 0.0;
        double avgMsA = movesA.get() > 0 ? (totalTimeA.get() / 1_000_000.0) / movesA.get() : 0;
        double avgMsB = movesB.get() > 0 ? (totalTimeB.get() / 1_000_000.0) / movesB.get() : 0;

        System.out.println("==================================================");
        System.out.printf("%s vs %s (%d games in %.1f s)%n", nameA, nameB, played, matchMs / 1000.0);
        System.out.printf("Score for %s: Wins: %d, Losses: %d, Draws: %d (%.1f%%)%n",
                nameA, wA, wB, d, scorePctA);
        System.out.printf("Avg move time: %s = %.2f ms | %s = %.2f ms%n", nameA, avgMsA, nameB, avgMsB);
        System.out.println("==================================================");
    }

    public static void playEndgameMatch(
            Supplier<ChessBot> botAFactory,
            Supplier<ChessBot> botBFactory,
            List<String> fens
    ) {
        int pairs = fens.size() / 2;

        String nameA = botAFactory.get().getName();
        String nameB = botBFactory.get().getName();

        System.out.printf("Starting match: %s vs %s (%d games)...%n",
                nameA, nameB, pairs * 2);
        int winsA = 0, winsB = 0, draws = 0;
        int totalPliesToMateA = 0, totalPliesToMateB = 0;

        for (String fen : fens) {
            for (int side = 0; side < 2; side++) {
                boolean aAttacks = (side == 0);
                ChessBot white = aAttacks ? botAFactory.get() : botBFactory.get();
                ChessBot black = aAttacks ? botBFactory.get() : botAFactory.get();

                BoardState bs = new BoardState();
                bs.loadFromFen(fen);

                int plies = 0;
                while (!bs.terminalPosition() && plies < 100) {
                    ChessBot current = bs.isWhiteTurn() ? white : black;
                    bs.playMove(current.chooseMove(bs), false);
                    plies++;
                }

                if (bs.getOutcome() == GameRules.Outcome.CHECKMATE && !bs.isWhiteTurn()) {
                    // white (attacked) mated
                    if (aAttacks) {
                        winsA++;
                        totalPliesToMateA += plies;
                    } else {
                        winsB++;
                        totalPliesToMateB += plies;
                    }
                } else {
                    draws++;
                }
            }
        }

        int total = fens.size();
        System.out.printf("BotA mated: %d / %d (avg %.1f plies)%n",
                winsA, total, winsA > 0 ? (double) totalPliesToMateA / winsA : 0.0);
        System.out.printf("BotB mated: %d / %d (avg %.1f plies)%n",
                winsB, total, winsB > 0 ? (double) totalPliesToMateB / winsB : 0.0);
        System.out.printf("Failed conversions (draws/stalemates): %d%n", draws);
    }

    private static BoardState createBookOpening(int pairIndex, long seed) {
        BoardState bs = new BoardState();
        bs.loadFromFen(FenParser.FEN_BEGIN);

        OpeningBook.BookMove[] line = OpeningBook.ALL_OPENINGS.get(pairIndex % OpeningBook.ALL_OPENINGS.size());
        for (OpeningBook.BookMove bm : line) {
            Move legal = OpeningBook.convertToLegalMove(bm, bs);
            if (legal == null) break;
            bs.playMove(legal, false);
        }

        if (EXTRA_RANDOM_PLIES > 0) {
            Random rng = new Random(seed);
            for (int i = 0; i < EXTRA_RANDOM_PLIES; i++) {
                List<Move> moves = bs.getLegalMoves();
                if (moves.isEmpty()) break;
                bs.playMove(moves.get(rng.nextInt(moves.size())), false);
            }
        }

        return bs;
    }
}