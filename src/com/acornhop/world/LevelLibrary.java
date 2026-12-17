package com.acornhop.world;

import java.util.List;

/**
 * Handcrafted cozy stages — no mushrooms!
 * Main Goal: Find and turn OFF all 3-5 Light Poles using Water [E as Frog].
 * Some Light Poles are hidden directly behind Bushes ('1'), Ice Blocks ('2'/'4'),
 * or Stone Bricks ('3') — watch for their golden glow and destroy the covering blocks
 * (burn bushes, evaporate/slam ice, slam or Grass+Fire stone bricks!) to uncover them!
 */
public final class LevelLibrary {

    private LevelLibrary() {}

    public static List<LevelData> allLevels() {
        return List.of(sunlitGlade(), fireflyCanopy(), lilypadLagoon());
    }

    private static LevelData sunlitGlade() {
        // 68 columns x 14 rows — 3 Light Poles:
        //   '1' hidden inside Bushes (col 18), '2' hidden inside Ice (col 34), 'L' behind Stone/Bush (col 55)
        //         0         1         2         3         4         5         6
        //         01234567890123456789012345678901234567890123456789012345678901234567
        String[] rows = {
            "....................................................................",
            ".............A.T.A..............................A.A.T...............",
            "............=======............................=======..............",
            ".........................F..........................................",
            "...........A.T.........=====................F.......................",
            "..........=====...........................=====........A.T..........",
            "......T..........A.A..........I.2.I...................=====....F....",
            ".....===........=====..E.....=======.....===.......A...........=====",
            ".........................===....................===......Q..........",
            "........A...B...........A............=======...........R............",
            "..P..A.###.SSS..V.1.V.#####...A.....N.....X..V..T..S..L..S..###..G..",
            "##############..###########..###..#####..#######..##########..######",
            "DDDDDDDDDDDDDD..DDDDDDDDDDD..DDD..DDDDD..DDDDDDD..DDDDDDDDDD..DDDDDD",
            "DDDDDDDDDDDDDD..DDDDDDDDDDD..DDD..DDDDD..DDDDDDD..DDDDDDDDDD..DDDDDD"
        };
        return new LevelData(
            "1-1  Sunlit Glade",
            "Some Light Poles hide behind Bushes, Ice & Bricks — destroy them to reach!",
            LevelData.Theme.SUNLIT,
            rows
        );
    }

    private static LevelData fireflyCanopy() {
        // 72 columns x 14 rows — 4 Light Poles:
        //   '3' hidden in Stone Bricks (col 21), '1' hidden in canopy Bush (col 34),
        //   'L' past Magma behind Bushes (col 51), '2' hidden in Ice (col 61)
        //         0         1         2         3         4         5         6         7
        //         012345678901234567890123456789012345678901234567890123456789012345678901
        String[] rows = {
            "........................................................................",
            ".......A.T.A..................................A.A.T.....................",
            "......=======................................=======....................",
            "...................F.....................................F..............",
            ".................=====.................................=====............",
            "..........A.T...................V.1.V.......A.A.......===...............",
            ".........=====..........A.A....=======.....=====.....I.2.I..............",
            "....T........E.........=====......F.................=======....A.A......",
            "...===.........A.A.............===......===....................=====....",
            "..............=====....................SSS........R.....................",
            "..P..A..R..A..SSS..S.3.S..===..A..T..V.DDD...===.V.L.V..X..I...V..G.....",
            "############..DDD..#####...######..###.DDD.KKKKK.#####.###.##..#########",
            "DDDDDDDDDDDD..DDD..DDDDD...DDDDDD..DDD.DDD.KKKKK.DDDDD.DDD.DD..DDDDDDDDD",
            "DDDDDDDDDDDD..DDD..DDDDD...DDDDDD..DDD.DDD.KKKKK.DDDDD.DDD.DD..DDDDDDDDD"
        };
        return new LevelData(
            "1-2  Firefly Canopy",
            "Break glowing Bricks, Bushes & Ice to uncover all 4 Light Poles!",
            LevelData.Theme.TWILIGHT,
            rows
        );
    }

    private static LevelData lilypadLagoon() {
        // 76 columns x 14 rows — 5 Light Poles:
        //   '1' hidden in Bush on pier (col 14), '3' hidden in Stone Bricks (col 33),
        //   'Y' behind Bushes in sky (col 45), '4' Lagoon pole hidden in Ice (col 53),
        //   '2' hidden in Ice near cabin (col 69)
        //         0         1         2         3         4         5         6         7
        //         0123456789012345678901234567890123456789012345678901234567890123456789012345
        String[] rows = {
            "............................................................................",
            ".............A.T.A....................................A.A.T.................",
            "............=======..............................F...=======................",
            "......................F........................=====........................",
            "....................=====..........................................F........",
            "...........A.A......................A.T....V.Y.V.................=====......",
            "..........=====............W.......=====..=======...E.......................",
            "...........................................A.A.............A.T..............",
            ".......T....V.1.V...A.A...................=====....I.4.I..=====.............",
            "......===..=======.=====.......B..................=======...................",
            "..P..A....A..U..A.......A.U..#.S.3.S.#..A..U..A.A...U..A...V...I..V.2.X.G...",
            "########~~~~~~~~~~~~~~~~~~~###########~~~~~~~~~~~~~#KKKKKKK#~~~#..##########",
            "DDDDDDDD~~~~~~~~~~~~~~~~~~~DDDDDDDDDDD~~~~~~~~~~~~~DKKKKKKKD~~~D..DDDDDDDDDD",
            "DDDDDDDD~~~~~~~~~~~~~~~~~~~DDDDDDDDDDD~~~~~~~~~~~~~DKKKKKKKD~~~D..DDDDDDDDDD"
        };
        return new LevelData(
            "1-3  Lilypad Lagoon",
            "Uncover & douse all 5 Light Poles hidden in Bushes, Ice & Stone Bricks!",
            LevelData.Theme.LAGOON,
            rows
        );
    }
}
