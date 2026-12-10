package core;

public enum PieceType {
    WHITE_PAWN(true, 100),
    WHITE_ROOK(true, 500),
    WHITE_KNIGHT(true, 320),
    WHITE_BISHOP(true, 330),
    WHITE_QUEEN(true, 900),
    WHITE_KING(true, 0),
    BLACK_PAWN(false, -100),
    BLACK_ROOK(false, -500),
    BLACK_KNIGHT(false, -320),
    BLACK_BISHOP(false, -330),
    BLACK_QUEEN(false, -900),
    BLACK_KING(false, 0);

    private final boolean white;
    public enum Color {
        WHITE, BLACK
    }

    private final Color color;
    private final int baseValue;
    private boolean moved = false;

    PieceType(boolean white, int baseValue) {
        this.white = white;
        if (white)
            this.color = Color.WHITE;
        else
            this.color = Color.BLACK;
        this.baseValue = baseValue;
    }

    public boolean isWhite() {
        return white;
    }
    public boolean isBlack() {
        return !white;
    }

    public Color getColor() {
        return color;
    }

    public int getBaseValue() {
        return baseValue;
    }
}
