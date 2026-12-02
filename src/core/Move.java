package core;

public record Move(int from, int to, PieceTypePromotion piecePromotion, MoveType moveType) {}
