package core;

import java.util.HashMap;
import java.util.Map;

public class TranspositionTableStringKey {

    public static final byte EXACT = 0;
    public static final byte LOWERBOUND = 1;
    public static final byte UPPERBOUND = 2;

    public static final class Entry {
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

    private final Map<String, Entry> map = new HashMap<>();

    public Entry get(String key) {
        return map.get(key);
    }

    public void put(String key, Entry entry) {
        Entry old = map.get(key);
        if (old == null || entry.depthSearched >= old.depthSearched) {
            map.put(key, entry);
        }
    }

    public void clear() {
        map.clear();
    }

    public int size() {
        return map.size();
    }
}