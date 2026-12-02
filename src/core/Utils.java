package core;

public class Utils {
    public static final int BOARD_WIDTH = 8;
    public static final int TILE_COUNT = 64;

    public static int idx(int row, int col) {
        return row * BOARD_WIDTH + col;
    }
}
