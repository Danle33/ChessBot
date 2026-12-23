package Driver;

import core.Arena;
import core.FenParser;
import core.bots.*;

import java.util.List;

public class ArenaTests {
    static void main(String[] args) {
        Arena.playMatch(
                () -> new BotV12(10),
                () -> new BotV11(10),
                100,
                45,
                0,
                45,
                0
        );
    }
}
