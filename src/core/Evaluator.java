package core;

public class Evaluator {
    public static double evaluate(BoardState boardState, PieceType[] board){
        double eval = 0.0;
        for (PieceType piece : board){
            eval += piece.getBaseValue();
        }
        return eval;
        // TODO: implement better eval algorithm
    }
}
