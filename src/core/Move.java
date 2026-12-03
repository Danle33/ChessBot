package core;

public class Move {
    private final int from;
    private final int to;

    public Move(int from, int to) {
        this.from = from;
        this.to = to;
    }

    public int from() { return from; }
    public int to() { return to; }

    @Override
    public boolean equals(Object obj) {
        assert (obj instanceof Move);

        Move other = (Move) obj;

        return from == other.from && to == other.to;
    }

    @Override
    public String toString() {
        return "(" + Integer.toString(from) + ", " + Integer.toString(to) + ")";
    }
}
