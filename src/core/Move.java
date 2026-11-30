package core;

enum PieceType {
    NONE,
    KNIGHT,
    BISHOP,
    ROOK,
    QUEEN
}

enum MoveType {
    CLASSIC,
    CAPTURE,
    PAWN_2_SQUARES,
    EN_PASSANT,
    CASTLE_SHORT,
    CASTLE_LONG,
    PROMOTION
}

public record Move(int from, int to, PieceType piecePromotion, MoveType moveType) {}
