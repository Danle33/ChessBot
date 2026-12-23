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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Arena {

    private static final int MAX_PLIES = 150;
    private static final int EXTRA_RANDOM_PLIES = 2;
    private static final Pattern DEPTH_PATTERN = Pattern.compile("\\(d=(\\d+)\\)");

    public static void playMatch(Supplier<ChessBot> botAFactory, Supplier<ChessBot> botBFactory, int totalGames) {
        playMatch(botAFactory, botBFactory, totalGames, 300, 0, 300, 0);
    }

    public static void playMatch(
            Supplier<ChessBot> botAFactory,
            Supplier<ChessBot> botBFactory,
            int totalGames,
            int whiteSecs,
            int whiteIncrement,
            int blackSecs,
            int blackIncrement
    ) {
        int pairs = totalGames / 2;
        int threads = Math.max(1, Runtime.getRuntime().availableProcessors() / 2);

        String nameA = botAFactory.get().getName();
        String nameB = botBFactory.get().getName();

        System.out.printf("Starting match: %s vs %s (%d games, W: %ds+%ds ; B: %ds+%ds, %d threads)...%n",
                nameA, nameB, pairs * 2, whiteSecs, whiteIncrement, blackSecs, blackIncrement, threads);

        AtomicInteger winsA = new AtomicInteger();
        AtomicInteger winsB = new AtomicInteger();
        AtomicInteger draws = new AtomicInteger();
        AtomicInteger flagsA = new AtomicInteger();
        AtomicInteger flagsB = new AtomicInteger();
        AtomicInteger completed = new AtomicInteger();

        AtomicLong totalTimeA = new AtomicLong();
        AtomicLong totalTimeB = new AtomicLong();
        AtomicInteger movesA = new AtomicInteger();
        AtomicInteger movesB = new AtomicInteger();

        AtomicLong depthSumA = new AtomicLong();
        AtomicInteger depthCountA = new AtomicInteger();
        AtomicLong depthSumB = new AtomicLong();
        AtomicInteger depthCountB = new AtomicInteger();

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
                    bs.setTimeControl(whiteSecs, whiteIncrement, blackSecs, blackIncrement);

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

                        bs.playMove(move, false);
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
                    if (done % 5 == 0 || done == pairs * 2) {
                        System.out.printf("Progress: %d / %d (Wins: %d, Losses: %d, Draws: %d | Flags A: %d, B: %d)%n",
                                done, pairs * 2, winsA.get(), winsB.get(), draws.get(), flagsA.get(), flagsB.get());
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

        String avgDepthA = formatDepthLabel(nameA, depthSumA.get(), depthCountA.get());
        String avgDepthB = formatDepthLabel(nameB, depthSumB.get(), depthCountB.get());

        System.out.println("==================================================");
        System.out.printf("%s vs %s (%d games in %.1f s)%n", nameA, nameB, played, matchMs / 1000.0);
        System.out.printf("Score for %s: Wins: %d, Losses: %d, Draws: %d (%.1f%%)%n",
                nameA, wA, wB, d, scorePctA);
        System.out.printf("Timeouts (flags): %s = %d | %s = %d%n", nameA, flagsA.get(), nameB, flagsB.get());
        System.out.printf("Avg move time: %s = %.2f ms | %s = %.2f ms%n", nameA, avgMsA, nameB, avgMsB);
        System.out.printf("Avg depth: %s = %s | %s = %s%n", nameA, avgDepthA, nameB, avgDepthB);
        System.out.println("==================================================");
    }

    private static String formatDepthLabel(String botName, long depthSum, int depthCount) {
        if (depthCount > 0) {
            return String.format("%.2f", (double) depthSum / depthCount);
        }
        Matcher m = DEPTH_PATTERN.matcher(botName);
        if (m.find()) {
            return m.group(1) + " (FIXED)";
        }
        return "N/A";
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

    @SafeVarargs
    public static void benchmarkBots(List<String> fens, Supplier<ChessBot>... botFactories) {
        if (fens.isEmpty() || botFactories.length == 0) return;

        int numBots = botFactories.length;
        String[] names = new String[numBots];
        long[] totalNanos = new long[numBots];
        long[][] elapsedNanos = new long[numBots][fens.size()];
        Move[][] chosenMoves = new Move[numBots][fens.size()];

        int nameColWidth = "Bot".length();
        for (int b = 0; b < numBots; b++) {
            names[b] = botFactories[b].get().getName();
            if (names[b].length() > nameColWidth) {
                nameColWidth = names[b].length();
            }
        }

        BoardState warmupBs = new BoardState();
        warmupBs.loadFromFen(fens.getFirst());
        for (Supplier<ChessBot> factory : botFactories) {
            factory.get().chooseMove(warmupBs.copyForSearch());
        }

        System.out.printf("Benchmarking %d bots on %d FEN positions (single-threaded)...%n%n",
                numBots, fens.size());

        String detailFormat = "  %-" + nameColWidth + "s | %-12s | %8.2f ms%s%n";

        for (int i = 0; i < fens.size(); i++) {
            BoardState baseState = new BoardState();
            baseState.loadFromFen(fens.get(i));

            System.out.printf("[FEN #%d] %s%n", i + 1, fens.get(i));

            for (int b = 0; b < numBots; b++) {
                ChessBot bot = botFactories[b].get();
                BoardState bs = baseState.copyForSearch();

                long t0 = System.nanoTime();
                Move move = bot.chooseMove(bs);
                long elapsed = System.nanoTime() - t0;

                totalNanos[b] += elapsed;
                elapsedNanos[b][i] = elapsed;
                chosenMoves[b][i] = move;

                boolean differs = (b > 0) && (move == null || !move.equals(chosenMoves[0][i]));
                String flag = differs ? "  <-- DIFF" : "";

                System.out.printf(detailFormat,
                        names[b],
                        move != null ? move.toString() : "null",
                        elapsed / 1_000_000.0,
                        flag);
            }
            System.out.println();
        }

        double baselineMs = totalNanos[0] / 1_000_000.0;

        String headerFormat = "%-" + nameColWidth + "s | %10s | %10s | %8s | %s%n";
        String rowFormat = "%-" + nameColWidth + "s | %10.1f | %10.2f | %7.2fx | %d/%d (%.1f%%)%n";
        String separator = "=".repeat(nameColWidth + 52);
        String dashLine = "-".repeat(nameColWidth + 52);

        System.out.println(separator);
        System.out.printf(headerFormat, "Bot", "Total (ms)", "Avg (ms)", "Speedup", "Move Match");
        System.out.println(dashLine);

        for (int b = 0; b < numBots; b++) {
            double totalMs = totalNanos[b] / 1_000_000.0;
            double avgMs = totalMs / fens.size();
            double speedup = totalMs > 0 ? baselineMs / totalMs : 0.0;

            int matches = 0;
            for (int i = 0; i < fens.size(); i++) {
                if (chosenMoves[b][i] != null && chosenMoves[b][i].equals(chosenMoves[0][i])) {
                    matches++;
                }
            }
            double matchPct = (matches * 100.0) / fens.size();

            System.out.printf(rowFormat,
                    names[b], totalMs, avgMs, speedup, matches, fens.size(), matchPct);
        }
        System.out.println(separator);
    }
}