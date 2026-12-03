package core;

public class Utils {

    public static int idx(int row, int col) {
        return row * 8 + col;
    }

    public static boolean betweenInclusive(int a, int b, int c){
        return a <= b && b <= c;
    }
}
