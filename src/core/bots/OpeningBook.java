package core.bots;

import core.BoardState;
import core.Move;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class OpeningBook {

    private OpeningBook() {}

    public record BookMove(int from, int to) {}

    public static final BookMove[] ITALIAN_GAME = line("e2e4", "e7e5", "g1f3", "b8c6", "f1c4", "f8c5");
    public static final BookMove[] RUY_LOPEZ = line("e2e4", "e7e5", "g1f3", "b8c6", "f1b5", "a7a6");
    public static final BookMove[] SICILIAN_OPEN = line("e2e4", "c7c5", "g1f3", "d7d6", "d2d4", "c5d4");
    public static final BookMove[] SICILIAN_CLASSICAL = line("e2e4", "c7c5", "g1f3", "b8c6", "d2d4", "c5d4");
    public static final BookMove[] FRENCH_1 = line("e2e4", "e7e6", "d2d4", "d7d5", "b1c3", "g8f6");
    public static final BookMove[] FRENCH_2 = line("e2e4", "e7e6", "d2d4", "d7d5", "e4e5", "c7c5");
    public static final BookMove[] CARO_KANN_1 = line("e2e4", "c7c6", "d2d4", "d7d5", "b1c3", "d5e4");
    public static final BookMove[] CARO_KANN_2 = line("e2e4", "c7c6", "d2d4", "d7d5", "e4e5", "c8f5");
    public static final BookMove[] SCANDINAVIAN = line("e2e4", "d7d5", "e4d5", "d8d5", "b1c3", "d5a5");
    public static final BookMove[] QUEENS_GAMBIT_1 = line("d2d4", "d7d5", "c2c4", "e7e6", "b1c3", "g8f6");
    public static final BookMove[] QUEENS_GAMBIT_2 = line("d2d4", "d7d5", "c2c4", "c7c6", "g1f3", "g8f6");
    public static final BookMove[] KINGS_INDIAN = line("d2d4", "g8f6", "c2c4", "g7g6", "b1c3", "f8g7");
    public static final BookMove[] LONDON_SYSTEM = line("d2d4", "d7d5", "c1f4", "g8f6", "e2e3", "c7c5");
    public static final BookMove[] ENGLISH_OPENING = line("c2c4", "e7e5", "b1c3", "g8f6", "g2g3", "d7d5");
    public static final BookMove[] RETI_OPENING = line("g1f3", "d7d5", "c2c4", "e7e6", "g2g3", "g8f6");

    public static final List<BookMove[]> ALL_OPENINGS = List.of(
            ITALIAN_GAME,
            RUY_LOPEZ,
            SICILIAN_OPEN,
            SICILIAN_CLASSICAL,
            FRENCH_1,
            FRENCH_2,
            CARO_KANN_1,
            CARO_KANN_2,
            SCANDINAVIAN,
            QUEENS_GAMBIT_1,
            QUEENS_GAMBIT_2,
            KINGS_INDIAN,
            LONDON_SYSTEM,
            ENGLISH_OPENING,
            RETI_OPENING
    );

    public static BookMove[] getRandomOpening(Random rng) {
        return ALL_OPENINGS.get(rng.nextInt(ALL_OPENINGS.size()));
    }

    public static Move getBookMove(List<Move> playedMoves, BoardState boardState, Random rng) {
        int ply = playedMoves.size();
        List<BookMove> candidates = new ArrayList<>();

        for (BookMove[] opening : ALL_OPENINGS) {
            if (opening.length <= ply) continue;
            if (matchesPrefix(opening, playedMoves)) {
                candidates.add(opening[ply]);
            }
        }

        if (candidates.isEmpty()) {
            return null;
        }

        BookMove chosen = candidates.get(rng.nextInt(candidates.size()));
        return convertToLegalMove(chosen, boardState);
    }

    public static Move convertToLegalMove(BookMove bookMove, BoardState boardState) {
        for (Move legal : boardState.getLegalMoves()) {
            if (legal.from() == bookMove.from() && legal.to() == bookMove.to()) {
                return legal;
            }
        }
        return null;
    }

    private static boolean matchesPrefix(BookMove[] opening, List<Move> playedMoves) {
        for (int i = 0; i < playedMoves.size(); i++) {
            Move played = playedMoves.get(i);
            if (opening[i].from() != played.from() || opening[i].to() != played.to()) {
                return false;
            }
        }
        return true;
    }

    private static BookMove[] line(String... uciMoves) {
        BookMove[] result = new BookMove[uciMoves.length];
        for (int i = 0; i < uciMoves.length; i++) {
            result[i] = parse(uciMoves[i]);
        }
        return result;
    }

    private static BookMove parse(String uci) {
        int from = squareToIndex(uci.charAt(0), uci.charAt(1));
        int to = squareToIndex(uci.charAt(2), uci.charAt(3));
        return new BookMove(from, to);
    }

    private static int squareToIndex(char file, char rank) {
        int col = file - 'a';
        int row = 8 - (rank - '0');
        return row * 8 + col;
    }
}