package com.acornhop.world;

import java.util.List;

/**
 * Handcrafted cozy stages — no mushrooms!
 *  - Main Goal: Find and turn OFF all 3-5 Light Poles ('L'/'Y'/'Z') using Water [E as Frog]
 *    hidden behind Bushes ('V'), Ice Blocks ('I'), and Magma ('K').
 *  - Secret Sky Areas: Hit drifting Sky Clouds ('C') with Frog's Grass Vine Shot [Q] to anchor
 *    them as solid vine-wrapped platforms and reach secret sky treasure perches!
 */
public final class LevelLibrary {

    private LevelLibrary() {}

    public static List<LevelData> allLevels() {
        return List.of(sunlitGlade(), fireflyCanopy(), lilypadLagoon());
    }

    private static LevelData sunlitGlade() {
        // 68 columns x 14 rows — 3 Light Poles + 2 drifting Sky Clouds ('C') leading to secret sky perches!
        //         0         1         2         3         4         5         6
        //         01234567890123456789012345678901234567890123456789012345678901234567
        String[] rows = {
            "....................................................................",
            ".............A.T.A..............................A.A.T...............",
            "............=======............................=======..............",
            ".........................F..........................................",
            "...........A.T....C....=====................F....C..................",
            "..........=====...........................=====........A.T..........",
            "......T..........A.A..........I.Y.I...................=====....F....",
            ".....===........=====..E.....=======.....===.......A...........=====",
            ".........................===....................===......Q..........",
            "........A...B...........A............=======...........R............",
            "..P..A.###.SSS..V.L.V.#####...A.....N.....X..V..T..V..L..V..###..G..",
            "##############..###########..###..#####..#######..##########..######",
            "DDDDDDDDDDDDDD..DDDDDDDDDDD..DDD..DDDDD..DDDDDDD..DDDDDDDDDD..DDDDDD",
            "DDDDDDDDDDDDDD..DDDDDDDDDDD..DDD..DDDDD..DDDDDDD..DDDDDDDDDD..DDDDDD"
        };
        return new LevelData(
            "1-1  Sunlit Glade",
            "Douse all 3 Light Poles! Vine-wrap sky clouds [Q as Frog] for secrets!",
            LevelData.Theme.SUNLIT,
            rows
        );
    }

    private static LevelData fireflyCanopy() {
        // 72 columns x 14 rows — 4 Light Poles + 2 drifting Sky Clouds ('C') leading to sky bonus loot!
        //         0         1         2         3         4         5         6         7
        //         012345678901234567890123456789012345678901234567890123456789012345678901
        String[] rows = {
            "........................................................................",
            ".......A.T.A..................................A.A.T.....................",
            "......=======................................=======....................",
            "...................F.....................................F..............",
            "............C....=====..........................C......=====............",
            "..........A.T...................V.Y.V.......A.A.......===...............",
            ".........=====..........A.A....=======.....=====.....I.Y.I..............",
            "....T........E.........=====......F.................=======....A.A......",
            "...===.........A.A.............===......===....................=====....",
            "..............=====....................SSS........R.....................",
            "..P..A..R..A..SSS..I.L.I..===..A..T..V.DDD...===.V.L.V..X..I...V..G.....",
            "############..DDD..#####...######..###.DDD.KKKKK.#####.###.##..#########",
            "DDDDDDDDDDDD..DDD..DDDDD...DDDDDD..DDD.DDD.KKKKK.DDDDD.DDD.DD..DDDDDDDDD",
            "DDDDDDDDDDDD..DDD..DDDDD...DDDDDD..DDD.DDD.KKKKK.DDDDD.DDD.DD..DDDDDDDDD"
        };
        return new LevelData(
            "1-2  Firefly Canopy",
            "Douse all 4 Light Poles! Vine-wrap drifting clouds to reach sky loot!",
            LevelData.Theme.TWILIGHT,
            rows
        );
    }

    private static LevelData lilypadLagoon() {
        // 76 columns x 14 rows — 5 Light Poles + 2 drifting Sky Clouds ('C') over the lagoon!
        //         0         1         2         3         4         5         6         7
        //         0123456789012345678901234567890123456789012345678901234567890123456789012345
        String[] rows = {
            "............................................................................",
            ".............A.T.A....................................A.A.T.................",
            "............=======..............................F...=======................",
            "......................F........................=====........................",
            "..............C.....=====...............................C..........F........",
            "...........A.A......................A.T....V.Y.V.................=====......",
            "..........=====............W.......=====..=======...E.......................",
            "...........................................A.A.............A.T..............",
            ".......T....V.Z.V...A.A...................=====....I.Z.I..=====.............",
            "......===..=======.=====.......B..................=======...................",
            "..P..A....A..U..A.......A.U..#.I.L.I.#..A..U..A.A...U..A...V...I..V.L.X.G...",
            "########~~~~~~~~~~~~~~~~~~~###########~~~~~~~~~~~~~#KKKKKKK#~~~#..##########",
            "DDDDDDDD~~~~~~~~~~~~~~~~~~~DDDDDDDDDDD~~~~~~~~~~~~~DKKKKKKKD~~~D..DDDDDDDDDD",
            "DDDDDDDD~~~~~~~~~~~~~~~~~~~DDDDDDDDDDD~~~~~~~~~~~~~DKKKKKKKD~~~D..DDDDDDDDDD"
        };
        return new LevelData(
            "1-3  Lilypad Lagoon",
            "Douse all 5 Light Poles & vine-wrap clouds to reach secret sky treasure!",
            LevelData.Theme.LAGOON,
            rows
        );
    }
}
