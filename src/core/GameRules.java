package core;

import java.util.List;

public class GameRules {

    public enum Outcome {
        CHECKMATE,
        STALEMATE,
        TIMEOUT,
        RESIGNATION,
        INSUFFICIENT_MATERIAL,
        THREEFOLD_REPETITION,
        FIFTY_MOVE_RULE
    }

    public static Outcome evaluateOutcome(BoardState boardState, List<Move> legalMoves) {
        if (legalMoves.isEmpty()) {
            return isKingInCheck(boardState) ? Outcome.CHECKMATE : Outcome.STALEMATE;
        }
        if (boardState.getCurrentPositionCount() >= 3) {
            return Outcome.THREEFOLD_REPETITION;
        }
        if (boardState.getHalfmoveClock() >= 100) {
            return Outcome.FIFTY_MOVE_RULE;
        }
        return null;
    }

    public static boolean isCheckmate(BoardState boardState, List<Move> legalMoves) {
        return legalMoves.isEmpty() && isKingInCheck(boardState);
    }

    public static boolean isStalemate(BoardState boardState, List<Move> legalMoves) {
        return legalMoves.isEmpty() && !isKingInCheck(boardState);
    }

    public static boolean isKingInCheck(BoardState boardState) {
        PieceType[] board = boardState.getBoard();
        boolean isWhiteTurn = boardState.isWhiteTurn();
        PieceType targetKing = isWhiteTurn ? PieceType.WHITE_KING : PieceType.BLACK_KING;

        int kingIdx = -1;
        for (int i = 0; i < 64; ++i) {
            if (board[i] == targetKing) {
                kingIdx = i;
                break;
            }
        }

        if (kingIdx == -1) {
            throw new RuntimeException("Could not find king on the board");
        }

        // Generate opponent's pseudo-legal attacks (even pinned pieces still give check)
        boardState.setWhiteTurn(!isWhiteTurn);
        List<Move> opponentAttacks = MoveGenerator.generateLegalMoves(boardState, MoveGenerator.Mode.KING_CHECK_SIMULATION);
        boardState.setWhiteTurn(isWhiteTurn);

        for (Move move : opponentAttacks) {
            if ((move.moveType() == MoveType.CAPTURE || move.moveType() == MoveType.CAPTURE_AND_PROMOTION)
                    && move.to() == kingIdx) {
                return true;
            }
        }

        return false;
    }
}