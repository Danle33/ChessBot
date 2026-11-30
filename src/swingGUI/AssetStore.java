package swingGUI;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;

public class AssetStore {

    public enum PieceType {
        WHITE_PAWN, WHITE_ROOK, WHITE_KNIGHT, WHITE_BISHOP, WHITE_QUEEN, WHITE_KING,
        BLACK_PAWN, BLACK_ROOK, BLACK_KNIGHT, BLACK_BISHOP, BLACK_QUEEN, BLACK_KING
    }

    private static final String BOARD_IMAGE_PATH = "Assets/boards/board background.png";

    private static final Map<PieceType, String> PIECE_PATHS = Map.ofEntries(
            Map.entry(PieceType.WHITE_PAWN,   "Assets/pieces white/P.png"),
            Map.entry(PieceType.WHITE_ROOK,   "Assets/pieces white/R.png"),
            Map.entry(PieceType.WHITE_KNIGHT, "Assets/pieces white/N.png"),
            Map.entry(PieceType.WHITE_BISHOP, "Assets/pieces white/B.png"),
            Map.entry(PieceType.WHITE_QUEEN,  "Assets/pieces white/Q.png"),
            Map.entry(PieceType.WHITE_KING,   "Assets/pieces white/K.png"),

            Map.entry(PieceType.BLACK_PAWN,   "Assets/pieces black/p.png"),
            Map.entry(PieceType.BLACK_ROOK,   "Assets/pieces black/r.png"),
            Map.entry(PieceType.BLACK_KNIGHT, "Assets/pieces black/n.png"),
            Map.entry(PieceType.BLACK_BISHOP, "Assets/pieces black/b.png"),
            Map.entry(PieceType.BLACK_QUEEN,  "Assets/pieces black/q.png"),
            Map.entry(PieceType.BLACK_KING,   "Assets/pieces black/k.png")
    );

    private BufferedImage boardImage;
    private final Map<PieceType, BufferedImage> pieces = new EnumMap<>(PieceType.class);

    public void loadAll() {
        boardImage = loadImage(BOARD_IMAGE_PATH);
        for (Map.Entry<PieceType, String> entry : PIECE_PATHS.entrySet()) {
            pieces.put(entry.getKey(), loadImage(entry.getValue()));
        }
    }

    public BufferedImage getBoardImage() {
        return boardImage;
    }

    public BufferedImage getPieceImage(PieceType type) {
        return pieces.get(type);
    }

    private BufferedImage loadImage(String path) {
        try {
            File file = new File(path);
            if (file.exists()) {
                return ImageIO.read(file);
            }
            var stream = AssetStore.class.getResourceAsStream(path);
            if (stream != null) {
                return ImageIO.read(stream);
            }
            throw new IllegalArgumentException("Image not found at: " + path);
        } catch (IOException e) {
            throw new RuntimeException("Error while loading image: " + path, e);
        }
    }
}
