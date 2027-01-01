package core;

import core.bots.ChessBot;
import core.bots.DepthReportingBot;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Arena {

    private static final int MAX_PLIES = 150;
    private static final int EXTRA_RANDOM_PLIES = 2;
    private static final Pattern DEPTH_PATTERN = Pattern.compile("\\(d=(\\d+)\\)");

    // =========================================================================
    // 1. MEČEVI IZ KNJIGE OTVARANJA
    // =========================================================================

    public static void playMatch(Supplier<ChessBot> botA, Supplier<ChessBot> botB, int totalGames) {
        playMatch(botA, botB, totalGames, 300, 0, 300, 0);
    }

    public static void playMatch(
            Supplier<ChessBot> botA, Supplier<ChessBot> botB,
            int totalGames, int secs, int increment
    ) {
        playMatch(botA, botB, totalGames, secs, increment, secs, increment);
    }

    public static void playMatch(
            Supplier<ChessBot> botA, Supplier<ChessBot> botB,
            int totalGames, int whiteSecs, int whiteInc, int blackSecs, int blackInc
    ) {
        int pairs = Math.max(1, totalGames / 2);
        List<BoardState> openings = new ArrayList<>(pairs);
        for (int p = 0; p < pairs; p++) {
            openings.add(createBookOpening(p, 42L + p));
        }
        runMatch(botA, botB, openings, whiteSecs, whiteInc, blackSecs, blackInc);
    }

    // =========================================================================
    // 2. MEČEVI IZ ZADATE LISTE FEN-OVA (otvaranja, središnjice, završnice)
    // =========================================================================

    public static void playMatchFromFens(
            Supplier<ChessBot> botA, Supplier<ChessBot> botB,
            List<String> fens, int secs, int increment
    ) {
        playMatchFromFens(botA, botB, fens, secs, increment, secs, increment);
    }

    public static void playMatchFromFens(
            Supplier<ChessBot> botA, Supplier<ChessBot> botB,
            List<String> fens, int whiteSecs, int whiteInc, int blackSecs, int blackInc
    ) {
        if (fens.isEmpty()) return;
        List<BoardState> positions = new ArrayList<>(fens.size());
        for (String fen : fens) {
            BoardState bs = new BoardState();
            bs.loadFromFen(fen);
            positions.add(bs);
        }
        runMatch(botA, botB, positions, whiteSecs, whiteInc, blackSecs, blackInc);
    }

    // =========================================================================
    // ZAJEDNIČKI ENGINE ZA MEČEVE (svaka pozicija se igra 2x sa zamenom boja)
    // =========================================================================

    private static void runMatch(
            Supplier<ChessBot> botAFactory,
            Supplier<ChessBot> botBFactory,
            List<BoardState> startPositions,
            int whiteSecs, int whiteInc, int blackSecs, int blackInc
    ) {
        int pairs = startPositions.size();
        int totalGames = pairs * 2;
        int threads = Math.max(1, Runtime.getRuntime().availableProcessors() / 2);

        String nameA = botAFactory.get().getName();
        String nameB = botBFactory.get().getName();

        System.out.printf("Starting match: %s vs %s (%d games, W: %ds+%ds ; B: %ds+%ds, %d threads)...%n",
                nameA, nameB, totalGames, whiteSecs, whiteInc, blackSecs, blackInc, threads);

        AtomicInteger winsA = new AtomicInteger(), winsB = new AtomicInteger(), draws = new AtomicInteger();
        AtomicInteger flagsA = new AtomicInteger(), flagsB = new AtomicInteger(), completed = new AtomicInteger();
        AtomicLong totalTimeA = new AtomicLong(), totalTimeB = new AtomicLong();
        AtomicInteger movesA = new AtomicInteger(), movesB = new AtomicInteger();
        AtomicLong depthSumA = new AtomicLong(), depthSumB = new AtomicLong();
        AtomicInteger depthCountA = new AtomicInteger(), depthCountB = new AtomicInteger();

        long matchStart = System.currentTimeMillis();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Future<?>> tasks = new ArrayList<>(pairs);

        for (BoardState startPos : startPositions) {
            tasks.add(pool.submit(() -> {
                ChessBot botA = botAFactory.get();
                ChessBot botB = botBFactory.get();

                for (int side = 0; side < 2; side++) {
                    boolean aIsWhite = (side == 0);
                    ChessBot white = aIsWhite ? botA : botB;
                    ChessBot black = aIsWhite ? botB : botA;

                    BoardState bs = startPos.copyForSearch();
                    bs.setTimeControl(whiteSecs, whiteInc);

                    int plies = 0;
                    boolean timedOut = false;
                    boolean whiteFlagged = false;

                    while (!bs.terminalPosition() && plies < MAX_PLIES) {
                        boolean whiteTurn = bs.isWhiteTurn();
                        ChessBot current = whiteTurn ? white : black;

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

                        if (bs.consumeTimeAndCheckFlag(whiteTurn, elapsed)) {
                            timedOut = true;
                            whiteFlagged = whiteTurn;
                            break;
                        }

                        bs.playMove(move);
                        bs.addIncrement(whiteTurn);
                        plies++;
                    }

                    if (timedOut) {
                        boolean whiteWon = !whiteFlagged;
                        if (whiteWon == aIsWhite) {
                            winsA.incrementAndGet();
                            flagsB.incrementAndGet();
                        } else {
                            winsB.incrementAndGet();
                            flagsA.incrementAndGet();
                        }
                    } else if (bs.getOutcome() == GameRules.Outcome.CHECKMATE) {
                        boolean whiteWon = !bs.isWhiteTurn();
                        if (whiteWon == aIsWhite) winsA.incrementAndGet();
                        else winsB.incrementAndGet();
                    } else {
                        draws.incrementAndGet();
                    }

                    int done = completed.incrementAndGet();
                    if (done % 5 == 0 || done == totalGames) {
                        System.out.printf("Progress: %d / %d (Wins: %d, Losses: %d, Draws: %d | Flags A: %d, B: %d)%n",
                                done, totalGames, winsA.get(), winsB.get(), draws.get(), flagsA.get(), flagsB.get());
                    }
                }

                if (botA instanceof DepthReportingBot drbA && drbA.hasDepthReport()) {
                    depthSumA.addAndGet(drbA.getDepthsSum());
                    depthCountA.addAndGet(drbA.getNumOfSearches());
                }
                if (botB instanceof DepthReportingBot drbB && drbB.hasDepthReport()) {
                    depthSumB.addAndGet(drbB.getDepthsSum());
                    depthCountB.addAndGet(drbB.getNumOfSearches());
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
        System.out.printf("Score for %s: Wins: %d, Losses: %d, Draws: %d (%.1f%%)%n", nameA, wA, wB, d, scorePctA);
        System.out.printf("Timeouts (flags): %s = %d | %s = %d%n", nameA, flagsA.get(), nameB, flagsB.get());
        System.out.printf("Avg move time: %s = %.2f ms | %s = %.2f ms%n", nameA, avgMsA, nameB, avgMsB);
        System.out.printf("Avg depth: %s = %s | %s = %s%n",
                nameA, formatDepthLabel(nameA, depthSumA.get(), depthCountA.get()),
                nameB, formatDepthLabel(nameB, depthSumB.get(), depthCountB.get()));
        System.out.println("==================================================");
    }

    // =========================================================================
    // 3. BRZINSKI BENCHMARK (1 potez po FEN-u, bez cele partije)
    // =========================================================================

    @SafeVarargs
    public static void benchmarkSpeed(List<String> fens, Supplier<ChessBot>... botFactories) {
        if (fens.isEmpty() || botFactories.length == 0) return;

        int numBots = botFactories.length;
        String[] names = new String[numBots];
        long[] totalNanos = new long[numBots];
        Move[][] chosenMoves = new Move[numBots][fens.size()];

        int nameColWidth = "Bot".length();
        for (int b = 0; b < numBots; b++) {
            names[b] = botFactories[b].get().getName();
            nameColWidth = Math.max(nameColWidth, names[b].length());
        }

        // Warmup JIT
        BoardState warmupBs = new BoardState();
        warmupBs.loadFromFen(fens.getFirst());
        for (Supplier<ChessBot> factory : botFactories) {
            factory.get().chooseMove(warmupBs.copyForSearch());
        }

        System.out.printf("Benchmarking %d bots on %d FEN positions (single-threaded)...%n%n", numBots, fens.size());
        String detailFormat = "  %-" + nameColWidth + "s | %-12s | %8.2f ms%s%n";

        for (int i = 0; i < fens.size(); i++) {
            BoardState baseState = new BoardState();
            baseState.loadFromFen(fens.get(i));
            System.out.printf("[FEN #%d] %s%n", i + 1, fens.get(i));

            for (int b = 0; b < numBots; b++) {
                ChessBot bot = botFactories[b].get();
                long t0 = System.nanoTime();
                Move move = bot.chooseMove(baseState.copyForSearch());
                long elapsed = System.nanoTime() - t0;

                totalNanos[b] += elapsed;
                chosenMoves[b][i] = move;

                String flag = (b > 0 && (move == null || !move.equals(chosenMoves[0][i]))) ? "  <-- DIFF" : "";
                System.out.printf(detailFormat, names[b], move != null ? move : "null", elapsed / 1_000_000.0, flag);
            }
            System.out.println();
        }

        double baselineMs = totalNanos[0] / 1_000_000.0;
        String headerFormat = "%-" + nameColWidth + "s | %10s | %10s | %8s | %s%n";
        String rowFormat = "%-" + nameColWidth + "s | %10.1f | %10.2f | %7.2fx | %d/%d (%.1f%%)%n";
        String separator = "=".repeat(nameColWidth + 52);

        System.out.println(separator);
        System.out.printf(headerFormat, "Bot", "Total (ms)", "Avg (ms)", "Speedup", "Move Match");
        System.out.println("-".repeat(nameColWidth + 52));

        for (int b = 0; b < numBots; b++) {
            double totalMs = totalNanos[b] / 1_000_000.0;
            double avgMs = totalMs / fens.size();
            double speedup = totalMs > 0 ? baselineMs / totalMs : 0.0;

            int matches = 0;
            for (int i = 0; i < fens.size(); i++) {
                if (chosenMoves[b][i] != null && chosenMoves[b][i].equals(chosenMoves[0][i])) matches++;
            }
            System.out.printf(rowFormat, names[b], totalMs, avgMs, speedup, matches, fens.size(), (matches * 100.0) / fens.size());
        }
        System.out.println(separator);
    }

    // =========================================================================
    // POMOĆNE METODE
    // =========================================================================

    private static String formatDepthLabel(String botName, long depthSum, int depthCount) {
        if (depthCount > 0) return String.format("%.2f", (double) depthSum / depthCount);
        Matcher m = DEPTH_PATTERN.matcher(botName);
        return m.find() ? m.group(1) + " (FIXED)" : "N/A";
    }

    private static BoardState createBookOpening(int pairIndex, long seed) {
        BoardState bs = new BoardState();
        bs.loadFromFen(FenParser.FEN_BEGIN);

        OpeningBook.BookMove[] line = OpeningBook.ALL_OPENINGS.get(pairIndex % OpeningBook.ALL_OPENINGS.size());
        for (OpeningBook.BookMove bm : line) {
            Move legal = OpeningBook.convertToLegalMove(bm, bs);
            if (legal == null) break;
            bs.playMove(legal);
        }

        if (EXTRA_RANDOM_PLIES > 0) {
            Random rng = new Random(seed);
            for (int i = 0; i < EXTRA_RANDOM_PLIES; i++) {
                List<Move> moves = bs.getLegalMoves();
                if (moves.isEmpty()) break;
                bs.playMove(moves.get(rng.nextInt(moves.size())));
            }
        }

        return bs;
    }
}