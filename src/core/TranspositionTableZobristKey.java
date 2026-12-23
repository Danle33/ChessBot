package core;

import java.util.Arrays;

public class TranspositionTableZobristKey {

    public static final byte EXACT = 0;
    public static final byte LOWERBOUND = 1;
    public static final byte UPPERBOUND = 2;

    private static final int CAPACITY = 1 << 20; // ~48 MB
    private static final int MASK = CAPACITY - 1;

    public static final class Entry {
        public long key;
        public final double eval;
        public final int depthSearched;
        public final byte flag;
        public final Move bestMove;

        public Entry(double eval, int depth, byte flag, Move bestMove) {
            this.eval = eval;
            this.depthSearched = depth;
            this.flag = flag;
            this.bestMove = bestMove;
        }
    }

    private final Entry[] table = new Entry[CAPACITY];
    private int usedEntries = 0;

    public TranspositionTableZobristKey() {
    }

    public Entry get(long key) {
        Entry entry = table[(int) (key & MASK)];
        return (entry != null && entry.key == key) ? entry : null;
    }

    public void put(long key, Entry entry) {
        int index = (int) (key & MASK);
        Entry old = table[index];

        if (old == null) {
            entry.key = key;
            table[index] = entry;
            usedEntries++;
        } else if (entry.depthSearched >= old.depthSearched) {
            entry.key = key;
            table[index] = entry;
        }
    }

    public void clear() {
        Arrays.fill(table, null);
        usedEntries = 0;
    }

    public int size() {
        return usedEntries;
    }
}