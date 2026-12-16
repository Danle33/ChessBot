package core;

public class Utils {

    public static int idx(int row, int col) {
        return row * 8 + col;
    }

    public static boolean betweenInclusive(int a, int b, int c){
        return a <= b && b <= c;
    }

    public static boolean inBoardBounds(int x){
        return betweenInclusive(0, x, 63);
    }

    private Utils() {};
}
