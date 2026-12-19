package com.acornhop.world;

import java.util.List;

/**
 * Handcrafted cozy stages — no mushrooms!
 * Main Goal: Find and turn OFF all 3-5 Light Poles using Water [F as Frog].
 * Some Light Poles are hidden directly behind Bushes ('1'), Ice Blocks ('2'/'4'),
 * or Stone Bricks ('3') — watch for their golden glow and destroy the covering blocks
 * (burn bushes, evaporate/slam ice, slam or Grass+Fire stone bricks!) to uncover them!
 */
public final class LevelLibrary {

    private LevelLibrary() {}

    public static List<LevelData> allLevels() {
        return List.of(sunlitGlade(), fireflyCanopy(), lilypadLagoon(), skyIslands(), windwardIsles());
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

    private static LevelData skyIslands() {
        // 76 columns x 14 rows — Floating Sky Islands with 4 Light Poles ('3','2','Y','1')
        // and roofed destructible Stone Brick, Ice, Bush & Magma walls you MUST break to pass!
        //         0         1         2         3         4         5         6         7
        //         0123456789012345678901234567890123456789012345678901234567890123456789012345
        String[] rows = {
            "............................................................................",
            "............................................................................",
            "............................................................................",
            ".................F..............F.............................F.............",
            "................===............===.........A.T.A.............===............",
            "..........................................=======...........................",
            "................SSSSS..........SSSSS........SSSS............................",
            ".....T..........S.S.S....W.....I.I.I..Q.....V.V.Y....E....SSSSS.............",
            "....===......B..S.3.S..........I.I.I......############....S.V.S.............",
            "..P..A...A..#############..A...I.2.I..===..DDDDDDDDDD.===.S.1.S..X...G......",
            "##########..DDDDDDDDDDDDD..###########....############...##KKK##############",
            ".DDDDDDDD....DDDDDDDDDDD....DDDDDDDDD......DDDDDDDDDD.....DKKKDDDDDDDDDDDDDD",
            "............................................................................",
            "............................................................................"
        };
        // Fix exact column alignments on rows 8-11 so all islands, walls & Magma sit cleanly:
        // Island 1: cols 0-9 (row 10 '#', row 11 'D') -> P(2,9), A(5,9), A(9,9)
        // Island 2: cols 12-24 (row 9 '#', row 10 'D') -> B(13,8), Stone Wall S(16,18,20) rows 7-8 under SSSSS(16-20) row 6, pole '3'(18,8)
        // Island 3: cols 27-37 (row 10 '#', row 11 'D') -> Ice Wall I(31,33,35) rows 7-9 under SSSSS(31-35) row 6, pole '2'(33,9)
        // Bridge: cols 38-40 row 9 '===' -> climbs 1 tile to Island 4!
        // Island 4: cols 42-53 (row 8 '#', row 9 'D') -> Bush Wall V(44,46) row 7 under SSSS(44-47) row 6, pole 'Y'(48,7)
        // Bridge: cols 54-56 row 9 '===' -> drops 1 tile to Island 5!
        // Island 5: cols 57-75 (row 10 '#', row 11 'D') with Magma KKK at cols 59-61, Stone/Bush Wall cols 63-67 (S at 63,67 rows 8-9, V at 65 row 8, '1' at 65 row 9, SSSSS roof at row 7), Fire X(69,9), Cabin G(71,9)
        rows[6]  = "................SSSSS..........SSSSS........SSSS............................";
        rows[7]  = ".....T..........S.S.S....W.....I.I.I..Q.....V.V.Y....E.........SSSSS........";
        rows[8]  = "....===......B..S.3.S..........I.I.I......############.........S.V.S........";
        rows[9]  = "..P..A...A..#############..A...I.2.I..===..DDDDDDDDDD.===......S.1.S.X.G....";
        rows[10] = "##########..DDDDDDDDDDDDD..###########...................##KKK##############";
        rows[11] = ".DDDDDDDD....DDDDDDDDDDD....DDDDDDDDD.....................DKKKDDDDDDDDDDDDDD";
        return new LevelData(
            "1-4  Sky Islands",
            "Leap across floating islands & blast through block walls to reach the poles!",
            LevelData.Theme.SKY_ISLANDS,
            rows
        );
    }

    private static LevelData windwardIsles() {
        // 83 columns x 14 rows — Sparse floating islets connected by 6 sideways-moving sky platforms!
        //   4 Light Poles: '1' (Bush, col 16), 'Y' (Sky perch, col 29), '2' (Ice, col 52), '3' (Bricks, col 66)
        //   Moving platforms: '>' (col 9, row 10), '<' (col 23, row 8), 'M' (col 37, row 9),
        //                     '<' (col 45, row 8), '>' (col 59, row 8), '<' (col 72, row 8)
        //         0         1         2         3         4         5         6         7         8
        //         01234567890123456789012345678901234567890123456789012345678901234567890123456789012
        String[] rows = {
            "...................................................................................",
            "...................................................................................",
            "...................................................................................",
            "...................................................................................",
            ".......................F............................F..............................",
            "......................===.W...........Q............===.....E.......................",
            ".............................Y.A.............T..........................F..........",
            ".........T..................####...A.A.A...........................................",
            "........A.A...V.1.B....<.....DD..............<.....I2I.....>.....S3S....<....A.G...",
            "..P.A.........#####..................M............#####.........#####........#####.",
            ".#####...>.....DDD.................................DDD...........DDD..........DDD..",
            "..DDD..............................................................................",
            "...................................................................................",
            "..................................................................................."
        };
        return new LevelData(
            "1-5  Windward Isles",
            "Tiny islets & gliding platforms — time your leaps!",
            LevelData.Theme.SKY_ISLANDS,
            rows
        );
    }
}
