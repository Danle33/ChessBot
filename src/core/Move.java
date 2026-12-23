package core;

public class Move {
    private final int from;
    private final int to;
    private MoveType moveType = MoveType.CLASSIC;
    private PieceType pieceTypePromotion = null;
    private boolean eating = true;

    public Move(int from, int to) {
        this.from = from;
        this.to = to;
    }

    public Move(int from, int to, MoveType moveType) {
        this.from = from;
        this.to = to;
        this.moveType = moveType;
    }

    public Move(int from, int to, MoveType moveType, PieceType pieceTypePromotion) {
        this.from = from;
        this.to = to;
        this.moveType = moveType;
        this.pieceTypePromotion = pieceTypePromotion;
    }

    public int from() { return from; }
    public int to() { return to; }
    public MoveType moveType() { return moveType; }
    public PieceType pieceTypePromotion() { return pieceTypePromotion; }
    public boolean eating() { return eating; }

    public Move setEating(boolean eating) {
        this.eating = eating;
        return this;
    }

    @Override
    public String toString() {
        return "(" + Integer.toString(from) + ", " + Integer.toString(to) + ")";
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) return false;
        Move other = (Move) obj;
        return from == other.from
                && to == other.to
                && moveType == other.moveType
                && pieceTypePromotion == other.pieceTypePromotion;
    }

    public boolean isNoisy(){
        return eating || pieceTypePromotion != null;
    }
}
