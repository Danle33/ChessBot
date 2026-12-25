package Driver;

import core.Arena;
import core.FenParser;
import core.bots.*;

import java.util.List;

public class ArenaTests {
    static void main(String[] args) {
        Arena.playMatch(
                () -> new BotV13(8),
                () -> new BotV12(8),
                10,
                15,
                0,
                15,
                0
        );
    }
}
