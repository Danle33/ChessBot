package Driver;

import core.Arena;
import core.FenParser;
import core.bots.*;

import java.util.List;

public class ArenaTests {
    static void main(String[] args) {
        Arena.playMatch(
                () -> new BotV14(8),
                () -> new BotV13(8),
                50,
                30,
                0,
                30,
                0
        );
    }
}
