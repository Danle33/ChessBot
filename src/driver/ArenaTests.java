package driver;

import core.Arena;
import core.bots.*;

import java.util.List;

public class ArenaTests {
    static void main(String[] args) {

        String[] BENCHMARK_FENS = {
                // --- Opšta otvaranja i središnjice ---
                // 1. Sicilijanska (oštra središnjica, borba za inicijativu)
                "rnbqkb1r/1p2pppp/p2p1n2/8/3NP3/2N5/PPP2PPP/R1BQKB1R w KQkq - 0 6",

                // 2. Španska partija (poziciona igra, manevrisanje)
                "r1bqkbnr/1ppp1ppp/p1n5/1B2p3/4P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 0 4",

                // 3. Damin gambit (centralna tenzija, pešačka struktura)
                "rnbqkb1r/ppp2ppp/4pn2/3p4/2PP4/2N5/PP2PPPP/R1BQKBNR w KQkq - 2 4",

                // 4. Kraljeva indijska (asimetrični napadi na krilima)
                "rnbq1rk1/ppp1ppbp/3p1np1/8/2PPP3/2N2N2/PP2BPPP/R1BQK2R b KQ - 3 6",

                // 5. Francuska struktura (zatvoreniji centar, planovi na krilima)
                "r1bqk2r/pp1nbppp/2p1pn2/3p4/2PP4/2N1PN2/PP3PPP/R1BQKB1R w KQkq - 2 7",

                // --- Testovi za slobodne pešake i završnice (regresija za BotV18) ---
                // 6. Topovska završnica — trka slobodnih pešaka
                "2r3k1/p4ppp/8/2P5/8/8/5PPP/2R3K1 w - - 0 1",

                // 7. Skakačka završnica — centralni slobodan pešak
                "8/1p3pk1/p4np1/3P4/P7/5NP1/5PK1/8 w - - 0 1",

                // 8. Središnjica ka završnici — izolovani d-pešak i otvorene linije
                "r2q1rk1/pp2bppp/2n1pn2/3p4/3P4/2NB1N2/PP3PPP/R1BQR1K1 w - - 0 11",

                // --- Testovi za bezbednost kralja (direktan test za BotV19) ---
                // 9. Sicilijanska Zmajeva — suprotne rokade, direktan napad na pešački štit
                "r2q1rk1/pp2ppbp/2np1np1/8/3NP3/2N1BP2/PPPQ2PP/2KR1B1R w - - 2 10",

                // 10. Kraljeva indijska — napad na kraljevo krilo (oba kralja rokirana)
                "r1bq1rk1/pppn2bp/3p1np1/4pp2/2PPP3/2N2NP1/PP2BP1P/R1BQ1RK1 w - - 0 9",

                // 11. Oslabljen pešački štit crnog (g6) sa damama na tabli
                "r2q1rk1/ppp2p1p/2n2np1/3p4/3P2b1/2N2N2/PPP1BPPP/R1BQ1RK1 w - - 0 9",

                // 12. Oba kralja još u centru — odluka kada i gde u rokadu
                "r1bqk2r/pp2bppp/2n1pn2/2pp4/3P4/2PBPN2/PP1N1PPP/R1BQK2R w KQkq - 2 7"
        };

        Arena.playMatch(
                () -> new BotV21(10),
                () -> new BotV20(10),
                100, 30, 0
        );

        Arena.playMatch(
                () -> new BotV21(10),
                () -> new BotV19(10),
                50, 20, 0
        );
    }
}