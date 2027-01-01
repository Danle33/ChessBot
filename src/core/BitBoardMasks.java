package core;

public class BitBoardMasks {
    public static final long A_FILE_MASK = 0x0101010101010101L;

    // zones that exclude pawn from being a "passed one" (basically a cluster in front of him filled with 1s)
    public static final long[] WHITE_PASSED_EXCLUSION_MASK = new long[64];
    public static final long[] BLACK_PASSED_EXCLUSION_MASK = new long[64];

    static {
        for (int sq = 0; sq < 64; ++sq) {
            int row = sq / 8;
            int col = sq % 8;

            long whiteMask = 0L;
            for (int r = row - 1; r >= 0; --r) {
                for (int c = Math.max(0, col - 1); c <= Math.min(7, col + 1); ++c) {
                    whiteMask |= (1L << (r * 8 + c));
                }
            }
            WHITE_PASSED_EXCLUSION_MASK[sq] = whiteMask;

            long blackMask = 0L;
            for (int r = row + 1; r <= 7; ++r) {
                for (int c = Math.max(0, col - 1); c <= Math.min(7, col + 1); ++c) {
                    blackMask |= (1L << (r * 8 + c));
                }
            }
            BLACK_PASSED_EXCLUSION_MASK[sq] = blackMask;
        }
    }
}
