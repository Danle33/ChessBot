package core;

public class Evaluator {
    public static double evaluate(BoardState boardState){
        double material = 0.0;
        for (PieceType piece : boardState.getBoard()){
            if (piece != null)
                material += (double) piece.getBaseValue() / 100;
        }
        return boardState.isWhiteTurn() ? material : -material;
        // TODO: improve eval algorithm
    }
}
