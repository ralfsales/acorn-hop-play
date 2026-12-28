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

    /**
     * Clean 2D ASCII blueprint builder for handcrafted stages.
     * Guarantees uniform row lengths and exact alignment for Iron Vaults,
     * Grate Chambers, Ice-Drop Shafts, and floating Sky Islands!
     */
    private static final class GridBuilder {
        private final int cols;
        private final int rows;
        private final char[][] g;

        GridBuilder(int cols, int rows) {
            this.cols = cols;
            this.rows = rows;
            this.g = new char[rows][cols];
            for (int r = 0; r < rows; r++) {
                java.util.Arrays.fill(g[r], '.');
            }
        }

        void put(int c, int r, char ch) {
            if (c >= 0 && c < cols && r >= 0 && r < rows) {
                g[r][c] = ch;
            }
        }

        void fillRect(int c1, int r1, int c2, int r2, char ch) {
            for (int r = Math.max(0, r1); r <= Math.min(rows - 1, r2); r++) {
                for (int c = Math.max(0, c1); c <= Math.min(cols - 1, c2); c++) {
                    g[r][c] = ch;
                }
            }
        }

        void island(int c1, int c2, int topRow, int bottomRow) {
            fillRect(c1, topRow, c2, topRow, '#');
            if (bottomRow > topRow) {
                fillRect(c1, topRow + 1, c2, bottomRow, 'D');
            }
        }

        /** Builds a 6-column indestructible Iron Vault with dual Iron-Bar Doors guarding a Light Pole. */
        void ironVault(int leftCol, int floorRow, char pole, char bonus) {
            fillRect(leftCol, floorRow - 4, leftCol + 5, floorRow - 4, 'H');
            fillRect(leftCol, floorRow - 3, leftCol, floorRow - 1, '|');
            fillRect(leftCol + 5, floorRow - 3, leftCol + 5, floorRow - 1, '|');
            fillRect(leftCol + 1, floorRow - 3, leftCol + 4, floorRow - 1, '.');
            fillRect(leftCol, floorRow, leftCol + 5, floorRow, 'H');
            put(leftCol + 2, floorRow - 1, pole);
            if (bonus != '.') {
                put(leftCol + 3, floorRow - 1, bonus);
            }
        }

        /** Builds a 3-tile recessed stone/dirt water basin with a submerged Water Token ('$') at its center! */
        void waterTokenBasin(int centerCol, int waterRow, char basinFloor) {
            fillRect(centerCol - 1, waterRow, centerCol + 1, waterRow, '~');
            fillRect(centerCol - 1, waterRow + 1, centerCol + 1, waterRow + 1, basinFloor);
            put(centerCol, waterRow, '$');
        }

        /**
         * Places the Sunflower Bud ('^') on the TOP-LEFT CORNER of an Iron Vault gate,
         * the buried Vapor Machine ('@') at the very first tile in front of the gate
         * (hidden behind bushes once the Sunflower vine climbs down!), plus a clean reach step.
         */
        void separatedElementalMechanisms(int vaultLeftCol, int floorRow, boolean solidStepOnly) {
            // Sunflower Bud perched directly on the TOP-LEFT CORNER of the Iron Gate
            put(vaultLeftCol, floorRow - 5, '^');
            // Buried Vapor Machine at the very first tile in front of the gate (emerges hidden behind bushes!)
            put(vaultLeftCol - 1, floorRow - 1, '@');
            // Clean reach step clear of the emerging bush cluster (leftCol-2..leftCol-1)
            if (solidStepOnly) {
                put(vaultLeftCol - 4, floorRow - 1, '#');
                put(vaultLeftCol - 3, floorRow - 2, '#');
                put(vaultLeftCol - 3, floorRow - 1, 'D');
            } else {
                put(vaultLeftCol - 3, floorRow - 2, '=');
            }
        }

        /** Builds a sealed 3-col Iron Tower holding an Ice-Drop Boulder ('O') on Ice ('I') behind a Grate ('+'). */
        void iceDropShaft(int centerCol, int iceRow, boolean sealedToFloor, int floorRow) {
            int top = iceRow - 3;
            fillRect(centerCol - 1, top, centerCol + 1, top, 'H');
            fillRect(centerCol - 1, top + 1, centerCol - 1, iceRow + 1, 'H');
            fillRect(centerCol + 1, top + 1, centerCol + 1, iceRow + 1, 'H');
            if (sealedToFloor) {
                fillRect(centerCol - 1, iceRow + 1, centerCol - 1, floorRow - 1, 'H');
                fillRect(centerCol + 1, iceRow + 1, centerCol + 1, floorRow - 1, 'H');
            }
            put(centerCol - 1, iceRow, '+');
            put(centerCol, iceRow - 1, 'O');
            put(centerCol, iceRow, 'I');
        }

        String[] toRows() {
            String[] out = new String[rows];
            for (int r = 0; r < rows; r++) {
                out[r] = new String(g[r]);
            }
            return out;
        }
    }

    public static List<LevelData> allLevels() {
        return List.of(
            sunlitGlade(),
            fireflyCanopy(),
            lilypadLagoon(),
            driftwoodRapids(),
            openAtoll(),
            skywardShoals(),
            skyIslands(),
            windwardIsles(),
            starlitStratosphere(),
            clockworkCitadel()
        );
    }

    private static LevelData sunlitGlade() {
        // 148 columns x 14 rows — Extended Fox Tutorial Adventure!
        //   Pip the Fox starts alone (no Hero Switch yet!) and learns every Fox mechanic step-by-step:
        //     Zone 1 (0..18)   : Move & 2-Block Jump
        //     Zone 2 (19..36)  : Fireball [F] (Tap arc / Hold straight / Up+F aim) & Burning Bushes
        //     Zone 3 (37..55)  : Ground Slam [SPACE -> DOWN] smashing Stone Bricks & Ice
        //     Zone 4 (56..77)  : Taming Robo-Bugs [D] & Unlocking Ally Slots via Crystals
        //     Zone 5 (78..101) : Riding Beetle-Bot [S] (Double Jump onto 3-block cliff & dismount boost)
        //     Zone 6 (102..126): Riding Wing-Bot [S] (Free Flight & auto-hover across the valley)
        //     Zone 7 (127..147): Meet Bramble the Frog waiting at the Cozy Cabin!
        String[] rows = {
            "....................................................................................................................................................",
            "....................................................................................................................................................",
            "....................................................................................................................................................",
            "....................................................................................................................................................",
            ".................................................................................................................A.F.A..............................",
            ".................................................................................................................=====..............................",
            "..................................................................A.F.A.............................................................................",
            "............................V.A...................................=====.................A.A.T.......................................................",
            "............A.A.........V..====..............................T........................#########...........E.........................................",
            ".......A....###.........VV.........................AA.......===.......................DDDDDDDDD....###..............................................",
            "..P..A.##...DDD.........VV.......B.....L....SSSSS..II...........B.......R......L.B....DDDDDDDDD....DDD..Y...........................V..V.A.A...G....",
            "#################..#########################.AFA.#####################################DDDDDDDDD....DDD######...................#####################",
            "DDDDDDDDDDDDDDDDD..DDDDDDDDDDDDDDDDDDDDDDDDD#####DDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDD....DDDDDDDDD...................DDDDDDDDDDDDDDDDDDDDD",
            "DDDDDDDDDDDDDDDDD..DDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDD....DDDDDDDDD...................DDDDDDDDDDDDDDDDDDDDD"
        };
        return new LevelData(
            "1-1  Sunlit Glade",
            "Learn Pip the Fox's powers & meet Bramble at the Cabin!",
            LevelData.Theme.SUNLIT,
            rows,
            true
        );
    }

    private static LevelData fireflyCanopy() {
        // 152 columns x 14 rows — Extended Frog & Hero-Swapping Tutorial Adventure!
        //   Introduces switching between Pip the Fox & Bramble the Frog [A], all Frog powers,
        //   Fox+Frog elemental combos, and the 4-Light-Pole main objective:
        //     Zone 1 (0..20)   : Switch to Frog [A] & Extinguish Fire Arch [F]
        //     Zone 2 (21..44)  : Douse Light Pole #1 ('L') with Water [F] (Fire re-lights!)
        //     Zone 3 (45..67)  : Grass Vine Shot [D] — Grow Bushes to climb the 4-block cliff & wrap foes!
        //     Zone 4 (68..94)  : Fox+Frog Combo — Grass [D] + Fire [F] through Roofed Brick Wall & Pole #2 ('3')
        //     Zone 5 (95..120) : Solidify Magma with Water [F] -> Obsidian & Hidden Bush Pole #3 ('1')
        //     Zone 6 (121..151): Freeze Pond Water with Water [F] -> Ice, Hidden Ice Pole #4 ('2') & Cabin!
        String[] rows = {
            ".....................................................bbbbb[[[[[[[[[[....................................................................................",
            ".....................................................bbbbb[[[[[[[[[[....................................................................................",
            ".....................................................bbbbb[[[[[[[[[[....................................................................................",
            ".....................................................bbbbb...A.T.A......................................................................................",
            ".....................................................bbbbb##########............................................F.......................................",
            "................................A.F.A................bbbbbDDDDDDDDDD...........................................===......................................",
            "................................=====................bbbbbDDDDDDDDDD...............................................E.......................F............",
            ".....................................................bbbbbDDDDDDDDDD.........SSSSSSS......................................................===...........",
            "..........SSSS...............===.....................bbbbbDDDDDDDDDD..........S.S.S............................T........................................",
            "...........SS...........===.....................A.A..bbbbbDDDDDDDDDD..........S.S.S....................A.A......................A.A.....................",
            "..P..A.....XX........R.....L......................N...V.V.DDDDDDDDDD....B.....S.3.S.......R....................V.1.V......................I2I..A..G.....",
            "##########################################################DDDDDDDDDD#################################KKKKKKK##################~~~~~~~###################",
            "DDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDKKKKKKKDDDDDDDDDDDDDDDDDD~~~~~~~DDDDDDDDDDDDDDDDDDD",
            "DDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDKKKKKKKDDDDDDDDDDDDDDDDDD~~~~~~~DDDDDDDDDDDDDDDDDDD"
        };
        return new LevelData(
            "1-2  Firefly Canopy",
            "Switch [A] & master Frog's Water & Grass powers!",
            LevelData.Theme.TWILIGHT,
            rows
        );
    }

    private static LevelData lilypadLagoon() {
        // 156 columns x 14 rows — Expanded Lagoon Puzzle Adventure (5 Light Poles)!
        //   Zone 1 (0..28)   : Lagoon bay, Strider-Bot ride & Light Pole #1 ('Z', col 19)
        //   Zone 2 (29..66)  : PUZZLE #1 — Freeze the lake [Frog F], burn right bush [Fox F] under seesaw '%' (col 36)
        //                      so the Acorn-Stone ball rolls across the Ice into socket '@' (col 57), opening Gate '|' (col 59) to Pole #2!
        //   Zone 3 (67..98)  : Magma Dam (solidify w/ Water) & Bush-Lift Canopy hiding Pole #3 ('1', col 88)
        //   Zone 4 (99..136) : PUZZLE #2 — Smash middle Brick 'S' (col 117), freeze BOTH pools, tilt seesaw '%' (col 104)
        //                      so the ball glides all the way to socket '@' (col 128), opening Gate '|' (col 130) to Pole #4!
        //   Zone 5 (137..155): Final bay crossing, Ice-hidden Pole #5 ('4', col 146) & Cozy Cabin!
        String[] rows = {
            "............................................................................................................................................................",
            "............................................................................................................................................................",
            "............................................................................................................................................................",
            "............................................................................................................................................................",
            "............................................................................................................................................................",
            "......................................................................................T.1.F.................................................................",
            ".....................................................................................=======................................................................",
            "...........................................................HHHHHH...............Q.................................................HHHHHH....................",
            "...........................................................|....|.................................................................|....|....................",
            "...........A.A......................%........A.A.A.........|....|....A.A................................%..A.........A............|....|.A..................",
            "..P..A......U......Z.A...U.........V.V.........U...........|.Z.A|.....B...........V.V..........U.......V.V......U....S....U.......|.Z.F|...U.....I4I.A.G....",
            "########~~~~~~~~~######~~~~~~#############~~~~~~~~~~~~#####HHHHHH#######KKKKKK###############~~~~~~##########~~~~~~~###~~~~~~~####HHHHHH#~~~~~~#############",
            "DDDDDDDD~~~~~~~~~DDDDDD~~~~~~DDDDDDDDDDDDD~~~~~~~~~~~~DDDDDDDDDDDDDDDDDDKKKKKKDDDDDDDDDDDDDDD~~~~~~DDDDDDDDDD~~~~~~~DDD~~~~~~~DDDDDDDDDDD~~~~~~DDDDDDDDDDDDD",
            "DDDDDDDD~~~~~~~~~DDDDDD~~~~~~DDDDDDDDDDDDD~~~~~~~~~~~~DDDDDDDDDDDDDDDDDDKKKKKKDDDDDDDDDDDDDDD~~~~~~DDDDDDDDDD~~~~~~~DDD~~~~~~~DDDDDDDDDDD~~~~~~DDDDDDDDDDDDD"
        };
        return new LevelData(
            "1-3  Lilypad Lagoon",
            "Freeze lakes & tilt platforms to roll balls into gates!",
            LevelData.Theme.LAGOON,
            rows
        );
    }

    private static LevelData driftwoodRapids() {
        // 144 columns x 14 rows — Expanded Flight-Proof Puzzle Rapids (4 Iron-Sealed Vaults, ALL 5 Mechanics!):
        //   Zone 1 (0..35)   : Gliding raft '>' + IRON GRATE SKYWALK ('+') Seesaw Puzzle -> Vault #1 (cols 28..33, Pole #1 'Z')
        //                      Stand on Grate Skywalk (row 7), shoot DOWN [Frog F] to freeze water & tilt seesaw '%'!
        //   Zone 2 (36..69)  : Raft 'M' + DOWN-DRAFT WIND ('v') + Separated 3-Element Gate Mechanisms
        //                      (Sunflower '^' top-left corner col 56, '@' front tile col 55, submerged '$' cove col 47) -> Vault #2!
        //   Zone 3 (70..103) : Raft '<' + DUAL WEIGHT PLATES ('_' cols 85 & 96) — Tame bot & park w/ [W]! -> Vault #3 (cols 88..93, Pole #3 '1')
        //   Zone 4 (104..143): Raft '>' + MULTI-STAGE ICE-DROP CHAIN ('O' on 'I' behind Grate '+') -> Vault #4 (cols 129..134, Pole #4 '4') + Cabin 'G'!
        //         0         1         2         3         4         5         6         7         8         9        10        11        12        13        14
        //         012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123
        String[] rows = {
            "................................................................................................................................................",
            "................................................................................................................................................",
            "........................................................vvvvvvvv................................................................................",
            "........................................................vvvvvvvv..................................................HHH...........................",
            "........................................................vvvvvvvv..................................................H.H...........................",
            "........................................................vvvvvvvv..................................................HOH...........................",
            ".........................A.A............................^.........................................................+IH...........................",
            "...............+++++++++++++HHHHHH......................HHHHHH..........................HHHHHH..................==H.H............HHHHHH.........",
            "...............H............|....|......................|....|..........................|....|...................................|....|.........",
            "........>....==H..%.........|....|......M............=..|....|............<...........=.|....|.=............>...==...............|....|.........",
            "..P..A...U.....H.V.V........|.ZF.|....U................@|..ZA|..........U..T.B..._......|.1F.|.._..N......U..............S.......|.4F.|..A.G....",
            "######~~~~~~##########~~~~~#HHHHHH##~~~~~~~~##~$~########HHHHHH#######~~~~~~~~##########HHHHHH##########~~~~~~~~####~~~~~#~~~~~##HHHHHH#########",
            "DDDDDD~~~~~~DDDDDDDDDD~~~~~DDDDDDDDD~~~~~~~~DDDDDDDDDDDDDDDDDDDDDDDDDD~~~~~~~~DDDDDDDDDDDDDDDDDDDDDDDDDD~~~~~~~~DDDD~~~~~D~~~~~DDDDDDDDDDDDDDDDD",
            "DDDDDD~~~~~~DDDDDDDDDD~~~~~DDDDDDDDD~~~~~~~~DDDDDDDDDDDDDDDDDDDDDDDDDD~~~~~~~~DDDDDDDDDDDDDDDDDDDDDDDDDD~~~~~~~~DDDD~~~~~D~~~~~DDDDDDDDDDDDDDDDD"
        };
        return new LevelData(
            "1-4  Driftwood Rapids",
            "Solve Iron-Sealed Grate, Switch, Plate & Ice-Drop Vaults!",
            LevelData.Theme.LAGOON,
            rows
        );
    }

    private static LevelData openAtoll() {
        // 152 columns x 14 rows — Expanded Pure Open-Water Atoll (0 floating/moving platforms, 4 Flight-Proof Vaults!):
        //   Cross open water channels by freezing Ice stepping stones [Frog F] or riding Strider-Bots!
        //   Atoll 1 (16..39)  : Down-Draft Wind ('v') + Dual Steam Boilers ('@', Fox Fire -> Frog Water) -> Vault #1 ('Z')
        //   Atoll 2 (48..77)  : Iron Grate Skywalk ('+') Seesaw-over-Lagoon Puzzle -> Vault #2 ('4')
        //   Atoll 3 (86..115) : Sealed Ice-Drop onto Weight Plate ('O' -> '_') + Plate #2 -> Vault #3 ('1')
        //   Atoll 4 (124..151): Timed 3-Element Combo Lock ('!', '$', '^') -> Vault #4 ('3') + Cozy Cabin ('G')
        GridBuilder b = new GridBuilder(152, 14);
        b.fillRect(0, 11, 151, 13, '~');

        // Start Atoll (0..7)
        b.island(0, 7, 11, 13);
        b.put(2, 10, 'P');
        b.put(5, 10, 'A');
        b.put(11, 10, 'U');

        // Atoll 1 (16..39): Separated 3-Element Gate Mechanisms -> Vault #1
        //   ('^' atop gate col 31, buried '@' col 25, submerged '$' in ocean AFTER gate col 41!)
        b.island(16, 39, 11, 13);
        b.fillRect(28, 2, 37, 5, 'v');
        b.put(18, 10, 'A');
        b.ironVault(30, 11, 'Z', 'A');
        b.separatedElementalMechanisms(30, 11, true);
        b.put(41, 11, '$');
        b.put(44, 10, 'U');

        // Atoll 2 (48..77): Grate Skywalk Seesaw-to-Ice Vault #2 (solid terrain steps, zero mossy logs!)
        b.island(48, 59, 11, 13);
        b.island(67, 77, 11, 13);
        b.put(51, 10, '#');
        b.island(52, 52, 9, 10);
        b.fillRect(53, 8, 53, 10, 'H');
        b.fillRect(53, 7, 67, 7, '+');
        b.put(55, 10, 'V');
        b.put(57, 10, 'V');
        b.put(56, 9, '%');
        b.put(61, 6, 'A');
        b.put(63, 6, 'A');
        b.ironVault(68, 11, '4', 'F');
        b.put(81, 10, 'U');

        // Atoll 3 (86..115): Sealed Ice-Drop onto Weight Plate #1 + Plate #2 -> Vault #3
        b.island(86, 115, 11, 13);
        b.put(88, 10, '#');
        b.island(89, 89, 8, 10);
        b.island(90, 90, 7, 10);
        b.iceDropShaft(92, 6, true, 11);
        b.put(92, 10, '_'); // Dropped boulder lands right on Plate #1 and holds it down!
        b.put(98, 10, '_'); // Hero stands on Plate #2!
        b.ironVault(102, 11, '1', 'F');
        b.put(119, 10, 'U');

        // Atoll 4 (125..151): Separated 3-Element Gate Mechanisms -> Vault #4 + Cabin
        //   (submerged '$' in ocean BEFORE gate col 123, buried '@' col 132, '^' atop gate col 138!)
        b.island(125, 151, 11, 13);
        b.put(123, 11, '$');
        b.put(126, 10, 'T');
        b.ironVault(137, 11, '3', 'F');
        b.separatedElementalMechanisms(137, 11, true);
        b.put(145, 10, 'A');
        b.put(147, 10, 'G');

        return new LevelData(
            "1-5  Open Atoll",
            "Cross pure open water & crack 4 Atoll Vaults!",
            LevelData.Theme.LAGOON,
            b.toRows()
        );
    }

    private static LevelData skywardShoals() {
        // 152 columns x 14 rows — 100% open water base (rows 11..13) + 10 moving platforms +
        // 4 HIGH floating-island Flight-Proof Puzzle Vaults (ALL 4 Light Poles at row 6 <= 7)!
        GridBuilder b = new GridBuilder(152, 14);
        b.fillRect(0, 11, 151, 13, '~');

        // Start floating islet (0..5)
        b.island(0, 5, 9, 10);
        b.put(2, 8, 'P');
        b.put(4, 8, 'A');
        b.put(8, 9, '>');
        b.put(12, 8, 'M');
        b.put(10, 10, 'U');

        // High Island 1 (16..37, row 7): Down-Draft Wind + Separated 3-Element Mechanisms -> Vault #1 ('1' at row 6!)
        b.island(16, 37, 7, 8);
        b.fillRect(28, 0, 35, 1, 'v');
        b.put(17, 6, 'T');
        b.waterTokenBasin(19, 7, 'D');
        b.ironVault(29, 7, '1', 'A');
        b.separatedElementalMechanisms(29, 7, false);

        b.put(41, 8, '>');
        b.put(46, 8, 'M');
        b.put(43, 10, 'U');

        // High Island 2 (50..73, row 7): Iron Grate Skywalk Seesaw over Sky Basin -> Vault #2 ('2' at row 6!)
        b.island(50, 58, 7, 8);
        b.fillRect(59, 7, 64, 7, '~');
        b.fillRect(59, 8, 64, 8, 'D');
        b.island(65, 73, 7, 8);
        b.fillRect(51, 5, 52, 5, '=');
        b.fillRect(53, 4, 53, 6, 'H');
        b.fillRect(53, 3, 65, 3, '+');
        b.put(55, 6, 'V');
        b.put(57, 6, 'V');
        b.put(56, 5, '%');
        b.put(60, 2, 'A');
        b.ironVault(66, 7, '2', 'F');

        b.put(77, 8, '<');
        b.put(81, 7, 'M');
        b.put(79, 10, 'U');

        // High Island 3 (85..110, row 7): Twin Ally Weight Plates ('_') -> Vault #3 ('Y' at row 6!)
        b.island(85, 110, 7, 8);
        b.put(86, 6, 'T');
        b.put(88, 6, 'B');
        b.put(92, 6, '_');
        b.put(93, 5, '=');
        b.ironVault(95, 7, 'Y', 'F');
        b.put(102, 5, '=');
        b.put(103, 6, '_');
        b.put(107, 6, 'R');

        b.put(114, 7, '<');
        b.put(117, 7, '>');
        b.put(115, 10, 'U');

        // High Island 4 (120..141, row 7): Separated 3-Element Mechanisms -> Vault #4 ('3' at row 6!)
        b.island(120, 141, 7, 8);
        b.waterTokenBasin(122, 7, 'D');
        b.ironVault(132, 7, '3', 'F');
        b.separatedElementalMechanisms(132, 7, false);

        // Final moving platform & High Cabin Islet (145..151, row 7)
        b.put(143, 7, '>');
        b.island(145, 151, 7, 8);
        b.put(146, 6, 'A');
        b.put(148, 6, 'G');

        return new LevelData(
            "1-6  Skyward Shoals",
            "Glide to 4 high sea-islets & unlock Sky Vaults!",
            LevelData.Theme.LAGOON,
            b.toRows()
        );
    }

    private static LevelData skyIslands() {
        // 156 columns x 14 rows — Expanded Floating Sky Islands with 4 Flight-Proof Sky Ruin Vaults!
        //   Island 2 (14..45)  : Brick Wall + Sealed Ice-Drop onto Weight Plate ('O' -> '_') -> Vault #1 ('3')
        //   Island 3 (49..81)  : Down-Draft Wind ('v') + Steam Boiler ('@') & Brazier/Cryo -> Vault #2 ('2')
        //   Island 4 (85..119) : Iron Grate Skywalk ('+') Seesaw-over-Sky-Basin -> Vault #3 ('Y')
        //   Island 5 (123..155): Magma Dam + Dual Ally Weight Plates ('_') -> Vault #4 ('1') + Cabin ('G')
        GridBuilder b = new GridBuilder(156, 14);

        // Island 1 (0..11, row 10)
        b.island(0, 11, 10, 11);
        b.put(2, 9, 'P');
        b.put(5, 9, 'A');
        b.fillRect(7, 8, 9, 8, '=');
        b.put(8, 7, 'T');

        // Island 2 (14..45, row 10): Roofed Brick Wall + Ice-Drop onto Sealed Plate #1 + Plate #2 -> Vault #1
        b.island(14, 45, 10, 11);
        b.put(15, 9, 'B');
        b.fillRect(17, 7, 19, 7, 'S');
        b.fillRect(18, 8, 18, 9, 'S');
        b.fillRect(22, 8, 23, 8, '=');
        b.fillRect(22, 6, 23, 6, '=');
        b.iceDropShaft(25, 5, true, 10);
        b.put(25, 9, '_'); // Dropped boulder weights Plate #1!
        b.put(31, 9, '_'); // Hero stands on Plate #2!
        b.ironVault(35, 10, '3', 'F');

        b.fillRect(46, 9, 48, 9, '=');

        // Island 3 (49..81, row 9): Down-Draft Wind + Separated 3-Element Mechanisms (Stone Sky-Basin!) -> Vault #2
        b.island(49, 81, 9, 10);
        b.fillRect(67, 1, 76, 3, 'v');
        b.put(51, 8, 'A');
        b.waterTokenBasin(56, 9, 'S');
        b.ironVault(69, 9, '2', 'A');
        b.separatedElementalMechanisms(69, 9, false);

        b.fillRect(82, 9, 84, 9, '=');

        // Island 4 (85..119, row 10): Iron Grate Skywalk Seesaw over Sky Water Basin -> Vault #3
        b.island(85, 96, 10, 11);
        b.fillRect(97, 10, 102, 10, '~');
        b.fillRect(97, 11, 102, 11, 'D');
        b.island(103, 119, 10, 11);
        b.fillRect(88, 8, 89, 8, '=');
        b.fillRect(90, 7, 90, 9, 'H');
        b.fillRect(90, 6, 104, 6, '+');
        b.put(92, 9, 'V');
        b.put(94, 9, 'V');
        b.put(93, 8, '%');
        b.put(98, 5, 'A');
        b.ironVault(105, 10, 'Y', 'F');

        b.fillRect(120, 10, 122, 10, '=');

        // Island 5 (123..155, row 10): Magma Dam + Dual Ally Weight Plates -> Vault #4 + Cabin
        b.island(123, 155, 10, 11);
        b.fillRect(125, 10, 127, 11, 'K');
        b.put(129, 9, 'T');
        b.put(130, 9, 'B');
        b.put(134, 9, '_');
        b.put(135, 8, '=');
        b.ironVault(137, 10, '1', 'F');
        b.put(144, 8, '=');
        b.put(145, 9, '_');
        b.put(148, 9, 'R');
        b.put(151, 9, 'G');

        return new LevelData(
            "1-7  Sky Islands",
            "Leap sky ruins & unlock 4 flight-proof Sky Vaults!",
            LevelData.Theme.SKY_ISLANDS,
            b.toRows()
        );
    }

    private static LevelData windwardIsles() {
        // 156 columns x 14 rows — Expanded Windward Isles (8 moving platforms + 4 Flight-Proof Sky Vaults!):
        //   Islet 1 (18..43)  : Down-Draft Wind ('v') + Timed 3-Element Combo ('!', '$', '^') -> Vault #1 ('1')
        //   Islet 2 (56..81)  : Dual Steam Boilers ('@') + Sprout ('^') -> Vault #2 ('Y')
        //   Islet 3 (94..123) : Multi-Stage Sky Ice-Drop Chain ('O' behind Grate '+' + Brick + Basin) -> Vault #3 ('2')
        //   Islet 4 (133..155): Dual Ally Weight Plates ('_') -> Vault #4 ('3') + Cabin ('G')
        GridBuilder b = new GridBuilder(156, 14);

        // Start islet (0..6, row 10)
        b.island(0, 6, 10, 11);
        b.put(2, 9, 'P');
        b.put(4, 9, 'A');
        b.put(10, 10, '>');
        b.put(15, 9, 'M');

        // Islet 1 (18..43, row 9): Down-Draft Wind + Separated 3-Element Mechanisms -> Vault #1
        b.island(18, 43, 9, 10);
        b.fillRect(32, 1, 41, 3, 'v');
        b.waterTokenBasin(22, 9, 'S');
        b.ironVault(34, 9, '1', 'A');
        b.separatedElementalMechanisms(34, 9, false);

        b.put(47, 9, '<');
        b.put(52, 8, 'M');

        // Islet 2 (56..81, row 8): Separated 3-Element Mechanisms -> Vault #2
        b.island(56, 81, 8, 9);
        b.put(57, 7, 'T');
        b.waterTokenBasin(61, 8, 'S');
        b.ironVault(72, 8, 'Y', 'F');
        b.separatedElementalMechanisms(72, 8, false);

        b.put(85, 8, '>');
        b.put(90, 9, 'M');

        // Islet 3 (94..123, row 10): Multi-Stage Ice-Drop Chain -> Vault #3
        b.island(94, 99, 10, 11);
        b.fillRect(100, 10, 103, 10, '~');
        b.fillRect(100, 11, 103, 11, 'D');
        b.island(104, 104, 10, 11);
        b.put(104, 9, 'S'); // Stone brick blocker to break before dropping boulder!
        b.fillRect(105, 10, 108, 10, '~');
        b.fillRect(105, 11, 108, 11, 'D');
        b.island(109, 123, 10, 11);
        b.fillRect(95, 8, 96, 8, '=');
        b.fillRect(95, 6, 96, 6, '=');
        b.iceDropShaft(98, 5, false, 10);
        b.ironVault(111, 10, '2', 'F');

        b.put(126, 9, '<');
        b.put(130, 9, '>');

        // Islet 4 (133..155, row 9): Ally Weight Plates -> Vault #4 + Cabin
        b.island(133, 155, 9, 10);
        b.put(135, 8, 'B');
        b.put(138, 8, '_');
        b.put(139, 7, '=');
        b.ironVault(141, 9, '3', 'F');
        b.put(148, 7, '=');
        b.put(149, 8, '_');
        b.put(152, 8, 'G');

        return new LevelData(
            "1-8  Windward Isles",
            "Time gliding platforms & crack 4 Windward Vaults!",
            LevelData.Theme.SKY_ISLANDS,
            b.toRows()
        );
    }

    private static LevelData starlitStratosphere() {
        // 140 columns x 22 rows — Expanded High-Altitude Vertical Ascent (4 Altitude-Tiered Flight-Proof Vaults!):
        //   Climbs 14 tiles skyward (row 19 -> 17 -> 13 -> 9 -> 5) into the starry stratosphere!
        //   Tier 1 (14..38, row 17) : Steam Boiler '@' + Fire '!' + Cryo '$' -> Vault #1 ('1')
        //   Tier 2 (48..75, row 13) : Sealed Ice-Drop onto Weight Plate ('O' -> '_') + Plate #2 -> Vault #2 ('2')
        //   Tier 3 (86..111, row 9) : Down-Draft Wind ('v') + 4-Switch Elemental Mastery ('!', '$', '^', '@') -> Vault #3 ('3')
        //   Tier 4 (118..139, row 5): Starlit Summit Ally Weight Plates ('_') -> Vault #4 ('Y') + Summit Cabin ('G')
        GridBuilder b = new GridBuilder(140, 22);

        // Start Sky Ledge (0..6, row 19)
        b.island(0, 6, 19, 20);
        b.put(2, 18, 'P');
        b.put(4, 18, 'A');
        b.put(10, 18, '>');

        // Tier 1 (14..38, row 17): Separated 3-Element Mechanisms -> Vault #1
        b.island(14, 38, 17, 18);
        b.put(15, 16, 'T');
        b.waterTokenBasin(19, 17, 'S');
        b.ironVault(30, 17, '1', 'F');
        b.separatedElementalMechanisms(30, 17, false);

        b.put(41, 16, '>');
        b.put(44, 14, '<');

        // Tier 2 (48..75, row 13): Cloud-Deck Grate Ice-Drop onto Plate #1 + Plate #2 -> Vault #2
        b.island(48, 75, 13, 14);
        b.fillRect(50, 11, 51, 11, '=');
        b.fillRect(50, 9, 51, 9, '=');
        b.iceDropShaft(53, 8, true, 13);
        b.put(53, 12, '_');
        b.put(59, 12, '_');
        b.ironVault(63, 13, '2', 'F');

        b.put(78, 12, 'M');
        b.put(82, 10, '<');

        // Tier 3 (86..111, row 9): Aurora Down-Draft Wind + Separated 3-Element Mechanisms -> Vault #3
        b.island(86, 111, 9, 10);
        b.fillRect(99, 1, 108, 3, 'v');
        b.waterTokenBasin(90, 9, 'S');
        b.ironVault(101, 9, '3', 'F');
        b.separatedElementalMechanisms(101, 9, false);

        b.put(114, 8, '>');
        b.put(116, 6, '<');

        // Tier 4 (118..139, row 5): Starlit Summit Ally Weight Plates -> Vault #4 + Summit Cabin!
        b.island(118, 139, 5, 6);
        b.put(119, 4, 'T');
        b.put(120, 4, 'B');
        b.put(123, 4, '_');
        b.put(124, 3, '=');
        b.ironVault(126, 5, 'Y', 'F');
        b.put(133, 3, '=');
        b.put(134, 4, '_');
        b.put(136, 4, 'G');

        return new LevelData(
            "1-9  Starlit Summit",
            "Ascend 4 starry vault tiers to reach the Boss!",
            LevelData.Theme.HIGH_SKY,
            b.toRows()
        );
    }

    private static LevelData clockworkCitadel() {
        // 34 columns x 14 rows — World-1 Boss Arena: The Clockwork Queen!
        //   Approach (cols 0..6): Spawn 'P', Acorns & Taming Crystal 'T'
        //   Grand Arena (cols 7..25): Elevated mossy perches (row 9 & row 7), side bushes 'V',
        //     and the Clockwork Queen ('C') with cycling FIRE -> WATER -> GRASS shields!
        //   Victory Vault (cols 26..33): Sealed by Iron-Bar Gate '|' until the Queen is defeated!
        //         0         1         2         3
        //         0123456789012345678901234567890123
        String[] rows = {
            "..................................",
            "..................................",
            "..................................",
            "..................................",
            "..................................",
            "..................................",
            "..................................",
            "...............===.C......HHHHHHHH",
            "..........................|......H",
            "..........===.......===...|......H",
            "..P.ATA.V...............V.|.F.G..H",
            "########H#####HHH#####H###HHHHHHHH",
            "DDDDDDDDHDDDDDHHHDDDDDHDDDHHHHHHHH",
            "DDDDDDDDHDDDDDHHHDDDDDHDDDHHHHHHHH"
        };
        return new LevelData(
            "1-10 Clockwork Queen",
            "Break her elemental shields & defeat the Queen!",
            LevelData.Theme.HIGH_SKY,
            rows,
            false,
            true
        );
    }
}
