package core;

public class Move {
    private final int from;
    private final int to;
    private MoveType moveType = MoveType.CLASSIC;
    private PieceTypePromotion pieceTypePromotion = null;

    public Move(int from, int to) {
        this.from = from;
        this.to = to;
    }

    public Move(int from, int to, MoveType moveType) {
        this.from = from;
        this.to = to;
        this.moveType = moveType;
    }

    public Move(int from, int to, MoveType moveType, PieceTypePromotion pieceTypePromotion) {
        this.from = from;
        this.to = to;
        this.moveType = moveType;
        this.pieceTypePromotion = pieceTypePromotion;
    }

    public int from() { return from; }
    public int to() { return to; }
    public MoveType moveType() { return moveType; }
    public PieceTypePromotion pieceTypePromotion() { return pieceTypePromotion; }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof Move))
            throw new IllegalArgumentException("obj argument is not a Move type");

        Move other = (Move) obj;

        return from == other.from && to == other.to;
    }

    @Override
    public String toString() {
        return "(" + Integer.toString(from) + ", " + Integer.toString(to) + ")";
    }
}
