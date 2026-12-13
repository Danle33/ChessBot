package Driver;

import core.Arena;
import core.FenParser;
import core.bots.*;

public class ArenaTests {

    private static void playAllVersions(){
        ChessBot[] bots = new ChessBot[] {
                new BotV1(3),
                new BotV2(3),
                new BotV3(3),
                new BotV4(3),
                new BotV5(4),
                new BotV6(4),

        };

        for (int i = 0; i < 4; ++i){
            ChessBot op = bots[i];
            Arena.playMatch(
                    () -> new BotV7(3),
                    () -> op,
                    200
            );
        }

        for (int i = 4; i < bots.length; ++i){
            ChessBot op = bots[i];
            Arena.playMatch(
                    () -> new BotV7(4),
                    () -> op,
                    200
            );
        }
    }

    static void main() {
        Arena.playEndgameMatch(
                () -> new BotV8(4),
                () -> new BotV7(4),
                FenParser.ENDGAME_FENS
        );

        Arena.playEndgameMatch(
                () -> new BotV8(5),
                () -> new BotV7(5),
                FenParser.ENDGAME_FENS
        );


    }
}
