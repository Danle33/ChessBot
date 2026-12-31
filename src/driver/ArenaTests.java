package driver;

import core.Arena;
import core.bots.*;

public class ArenaTests {
    static void main(String[] args) {
        Arena.playMatch(
                () -> new BotV17(10),
                () -> new BotV17(10),
                5,
                15,
                0,
                15,
                0
        );
    }
}
