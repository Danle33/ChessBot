package driver;

import core.Arena;
import core.bots.*;

public class ArenaTests {
    static void main(String[] args) {
        Arena.playMatch(
                () -> new BotV16(10),
                () -> new BotV15(10),
                20,
                30,
                0,
                30,
                0
        );
    }
}
