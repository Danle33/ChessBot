package Driver;

import core.Arena;
import core.FenParser;
import core.bots.*;

import java.util.List;

public class ArenaTests {
    static void main(String[] args) {
        Arena.playMatch(
                () -> new BotV11(10),
                () -> new BotV10(4),
                100,
                45,
                0,
                45,
                0
        );
    }
}
