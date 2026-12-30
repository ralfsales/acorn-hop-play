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

        void putIfAir(int c, int r, char ch) {
            if (c >= 0 && c < cols && r >= 0 && r < rows && g[r][c] == '.') {
                g[r][c] = ch;
            }
        }

        /** Copies an existing ASCII blueprint into this taller grid shifted down by {@code topPad} rows. */
        void loadBaseRows(String[] base, int topPad) {
            for (int r = 0; r < base.length; r++) {
                String line = base[r];
                int dstRow = r + topPad;
                if (dstRow < 0 || dstRow >= rows) {
                    continue;
                }
                for (int c = 0; c < Math.min(cols, line.length()); c++) {
                    g[dstRow][c] = line.charAt(c);
                }
            }
        }

        /** Places a one-way mossy log platform across columns {@code c1..c2} at {@code row}. */
        void ledge(int c1, int c2, int row) {
            for (int c = Math.max(0, c1); c <= Math.min(cols - 1, c2); c++) {
                putIfAir(c, row, '=');
            }
        }

        /**
         * Builds a sculpted, tapered grassy mountain terrace/peak hovering cleanly above
         * the straight lower path so players can either go straight below or climb the mountain!
         */
        void mountainCrag(int c1, int c2, int topRow, int depth) {
            for (int c = Math.max(0, c1); c <= Math.min(cols - 1, c2); c++) {
                putIfAir(c, topRow, '#');
            }
            int span = c2 - c1 + 1;
            if (depth >= 2) {
                int inset = span >= 5 ? 1 : 0;
                for (int c = Math.max(0, c1 + inset); c <= Math.min(cols - 1, c2 - inset); c++) {
                    putIfAir(c, topRow + 1, 'D');
                }
            }
            if (depth >= 3 && span >= 6) {
                for (int c = Math.max(0, c1 + 2); c <= Math.min(cols - 1, c2 - 2); c++) {
                    putIfAir(c, topRow + 2, 'D');
                }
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

        /**
         * Places the Sunflower Bud ('^', Grass token) on the TOP-LEFT CORNER of an Iron Vault gate,
         * registers the linked Vapor Machine ('@', Water + Fire token — which relocates to a random
         * spot before or ahead of the chamber when the Sunflower blooms!), plus clean steps on BOTH
         * sides of the chamber so the hero can explore back and ahead freely!
         */
        void separatedElementalMechanisms(int vaultLeftCol, int floorRow, boolean solidStepOnly) {
            // Sunflower Bud perched directly on the TOP-LEFT CORNER of the Iron Gate
            put(vaultLeftCol, floorRow - 5, '^');
            // Linked buried Vapor Machine (relocates to a random before/ahead spot upon Sunflower activation)
            put(vaultLeftCol - 1, floorRow - 1, '@');
            // Clean reach step on the left side to climb onto the gate roof
            if (solidStepOnly) {
                put(vaultLeftCol - 4, floorRow - 1, '#');
                put(vaultLeftCol - 3, floorRow - 2, '#');
                put(vaultLeftCol - 3, floorRow - 1, 'D');
            } else {
                put(vaultLeftCol - 3, floorRow - 2, '=');
            }
            // Matching return step on the right side so players exploring ahead can always hop back over!
            putIfAir(vaultLeftCol + 7, floorRow - 2, '=');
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
        // 148 columns x 20 rows — Extended Fox Tutorial Adventure with Branching Mountain Paths!
        //   Lower straight route (row 17) teaches every Fox mechanic step-by-step, while TWO climbable
        //   high mountain paths (Emerald Crag & Sunlit Peak) let you climb above the canopy for extra
        //   platforming, extra foes, Golden Acorns, and a summit Firefly Jar!
        String[] baseRows = {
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
        GridBuilder b = new GridBuilder(148, 20);
        b.loadBaseRows(baseRows, 6);

        // Mountain Path #1 — Emerald Crag (cols 22..71, branch up from Bush zone & rejoin at Taming zone!)
        b.ledge(21, 24, 15);
        b.ledge(32, 35, 11);
        b.mountainCrag(36, 41, 9, 2);
        b.mountainCrag(43, 54, 7, 3);
        b.mountainCrag(56, 61, 9, 2);
        b.ledge(62, 65, 11);
        b.putIfAir(38, 8, 'A');
        b.putIfAir(45, 6, 'A');
        b.putIfAir(48, 6, 'F');
        b.putIfAir(51, 6, 'A');
        b.putIfAir(58, 8, 'A');

        // Mountain Path #2 — Sunlit Peak (cols 88..138, climb from Beetle Cliff over the Wing-Bot valley!)
        b.ledge(89, 93, 11);
        b.mountainCrag(95, 100, 9, 2);
        b.mountainCrag(102, 116, 6, 2);
        b.mountainCrag(118, 123, 8, 2);
        b.ledge(125, 128, 10);
        b.ledge(130, 133, 12);
        b.ledge(134, 137, 14);
        b.putIfAir(97, 8, 'A');
        b.putIfAir(105, 5, 'A');
        b.putIfAir(109, 5, 'A');
        b.putIfAir(112, 5, 'A');
        b.putIfAir(120, 7, 'A');

        // Extra wild foes along BOTH the straight lower path and the mountain peaks!
        b.putIfAir(16, 16, 'B');
        b.putIfAir(34, 16, 'R');
        b.putIfAir(55, 16, 'N');
        b.putIfAir(74, 16, 'B');
        b.putIfAir(127, 16, 'R');
        b.putIfAir(132, 16, 'N');
        b.putIfAir(39, 8, 'B');
        b.putIfAir(46, 6, 'R');
        b.putIfAir(50, 4, 'E');
        b.putIfAir(59, 8, 'N');
        b.putIfAir(98, 8, 'N');
        b.putIfAir(106, 5, 'B');
        b.putIfAir(110, 3, 'W');
        b.putIfAir(114, 5, 'R');
        b.putIfAir(122, 7, 'B');

        return new LevelData(
            "1-1  Sunlit Glade",
            "Take the valley road or climb Sunlit Peaks to Bramble!",
            LevelData.Theme.SUNLIT,
            b.toRows(),
            true
        );
    }

    private static LevelData fireflyCanopy() {
        // 152 columns x 20 rows — Frog Tutorial + Two High Canopy Mountain Routes!
        //   Preserves the Wind-guarded Bush Cliff (cols 53..67) while adding Twilight Ridge (cols 14..50)
        //   and Canopy Peak (cols 69..136) high above the brick vault & magma dam, plus extra foes!
        String[] baseRows = {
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
        GridBuilder b = new GridBuilder(152, 20);
        b.loadBaseRows(baseRows, 6);

        // Mountain Path #1 — Twilight Ridge (cols 14..50, cleanly before the Bush Cliff Wind Zone!)
        b.ledge(14, 17, 15);
        b.ledge(18, 21, 13);
        b.mountainCrag(22, 27, 10, 2);
        b.mountainCrag(29, 39, 7, 3);
        b.mountainCrag(41, 46, 9, 2);
        b.ledge(47, 50, 11);
        b.ledge(47, 50, 13);
        b.ledge(47, 50, 15);
        b.putIfAir(31, 6, 'A');
        b.putIfAir(35, 6, 'A');
        b.putIfAir(38, 6, 'A');
        b.putIfAir(44, 8, 'A');

        // Mountain Path #2 — Canopy Peak (cols 69..136, branching directly off top of the Bush Cliff!)
        b.ledge(69, 73, 9);
        b.mountainCrag(75, 88, 7, 3);
        b.ledge(90, 95, 8);
        b.mountainCrag(97, 109, 6, 3);
        b.ledge(111, 114, 7);
        b.mountainCrag(116, 126, 7, 2);
        b.ledge(128, 131, 9);
        b.ledge(132, 135, 11);
        b.putIfAir(79, 6, 'A');
        b.putIfAir(84, 6, 'A');
        b.putIfAir(103, 5, 'F');
        b.putIfAir(105, 5, 'A');
        b.putIfAir(119, 6, 'A');
        b.putIfAir(122, 6, 'A');

        // Extra wild foes along lower trail & mountain peaks
        b.putIfAir(19, 12, 'B');
        b.putIfAir(25, 9, 'N');
        b.putIfAir(33, 6, 'R');
        b.putIfAir(36, 4, 'W');
        b.putIfAir(43, 8, 'B');
        b.putIfAir(39, 16, 'N');
        b.putIfAir(46, 16, 'B');
        b.putIfAir(71, 8, 'R');
        b.putIfAir(77, 6, 'N');
        b.putIfAir(82, 4, 'Q');
        b.putIfAir(86, 6, 'B');
        b.putIfAir(100, 5, 'R');
        b.putIfAir(107, 5, 'N');
        b.putIfAir(113, 4, 'W');
        b.putIfAir(120, 6, 'B');
        b.putIfAir(124, 6, 'R');
        b.putIfAir(93, 16, 'B');
        b.putIfAir(124, 16, 'N');

        return new LevelData(
            "1-2  Firefly Canopy",
            "Master Frog powers & brave the high Canopy Mountains!",
            LevelData.Theme.TWILIGHT,
            b.toRows()
        );
    }

    private static LevelData lilypadLagoon() {
        // 156 columns x 20 rows — Lagoon Puzzles + Two Towering Sea-Mountain Paths!
        //   Keep both Seesaw-Boulder Iron Vault puzzles intact below while adding Coral Bluff (cols 15..71)
        //   and Lagoon Summit (cols 80..146) high overhead with extra platforms & elemental foes!
        String[] baseRows = {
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
        GridBuilder b = new GridBuilder(156, 20);
        b.loadBaseRows(baseRows, 6);

        // Sea-Mountain #1 — Coral Bluff (cols 15..71, arching cleanly over Seesaw #1 & Vault #1!)
        b.ledge(15, 18, 15);
        b.ledge(20, 23, 13);
        b.ledge(25, 28, 11);
        b.mountainCrag(30, 35, 9, 2);
        b.mountainCrag(37, 49, 7, 3);
        b.ledge(51, 55, 8);
        b.mountainCrag(57, 66, 9, 2);
        b.ledge(68, 71, 11);
        b.ledge(68, 71, 13);
        b.ledge(68, 71, 15);
        b.putIfAir(39, 6, 'A');
        b.putIfAir(43, 6, 'F');
        b.putIfAir(46, 6, 'A');
        b.putIfAir(61, 8, 'A');

        // Sea-Mountain #2 — Lagoon Summit (cols 80..146, climbing from Canopy Log over Seesaw #2 & Vault #2!)
        b.ledge(80, 83, 14);
        b.ledge(93, 97, 10);
        b.mountainCrag(99, 113, 7, 3);
        b.ledge(115, 119, 8);
        b.mountainCrag(121, 136, 9, 2);
        b.ledge(138, 141, 11);
        b.ledge(142, 145, 13);
        b.ledge(144, 147, 15);
        b.putIfAir(105, 6, 'A');
        b.putIfAir(108, 6, 'A');
        b.putIfAir(127, 8, 'A');
        b.putIfAir(130, 8, 'A');

        // Extra wild foes along lagoon shores & mountain ridges
        b.putIfAir(21, 12, 'N');
        b.putIfAir(32, 8, 'B');
        b.putIfAir(40, 6, 'R');
        b.putIfAir(45, 4, 'Q');
        b.putIfAir(47, 6, 'N');
        b.putIfAir(59, 8, 'B');
        b.putIfAir(64, 8, 'R');
        b.putIfAir(31, 16, 'B');
        b.putIfAir(68, 16, 'R');
        b.putIfAir(81, 13, 'R');
        b.putIfAir(95, 9, 'B');
        b.putIfAir(103, 6, 'N');
        b.putIfAir(108, 4, 'W');
        b.putIfAir(111, 6, 'R');
        b.putIfAir(124, 8, 'B');
        b.putIfAir(132, 8, 'N');
        b.putIfAir(139, 8, 'E');
        b.putIfAir(83, 16, 'R');
        b.putIfAir(121, 16, 'N');

        return new LevelData(
            "1-3  Lilypad Lagoon",
            "Cross the lagoon puzzles or scale Coral Bluff Peaks!",
            LevelData.Theme.LAGOON,
            b.toRows()
        );
    }

    private static LevelData driftwoodRapids() {
        // 144 columns x 20 rows — Flight-Proof Rapids Vaults + High Mountain Cliffs!
        //   Preserves Down-Draft Wind (cols 56..63) & Ice-Drop Shaft (cols 114..116) while adding
        //   Rapids Bluff (cols 17..53) and Driftwood Crest (cols 65..140) overhead!
        String[] baseRows = {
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
            "######~~~~~~##########~~~~~#HHHHHH##~~~~~~~~#############HHHHHH#######~~~~~~~~##########HHHHHH##########~~~~~~~~####~~~~~#~~~~~##HHHHHH#########",
            "DDDDDD~~~~~~DDDDDDDDDD~~~~~DDDDDDDDD~~~~~~~~DDDDDDDDDDDDDDDDDDDDDDDDDD~~~~~~~~DDDDDDDDDDDDDDDDDDDDDDDDDD~~~~~~~~DDDD~~~~~D~~~~~DDDDDDDDDDDDDDDDD",
            "DDDDDD~~~~~~DDDDDDDDDD~~~~~DDDDDDDDD~~~~~~~~DDDDDDDDDDDDDDDDDDDDDDDDDD~~~~~~~~DDDDDDDDDDDDDDDDDDDDDDDDDD~~~~~~~~DDDD~~~~~D~~~~~DDDDDDDDDDDDDDDDD"
        };
        GridBuilder b = new GridBuilder(144, 20);
        b.loadBaseRows(baseRows, 6);

        // Return step on the right side of Vault #2 so heroes searching ahead can hop back over cleanly!
        b.ledge(63, 64, 15);

        // Mountain Path #1 — Rapids Bluff (cols 17..53, climbing from the Grate Skywalk before Wind Zone!)
        b.ledge(17, 20, 11);
        b.mountainCrag(22, 35, 8, 3);
        b.ledge(37, 41, 9);
        b.mountainCrag(43, 50, 10, 2);
        b.ledge(51, 53, 12);
        b.ledge(51, 53, 14);
        b.putIfAir(27, 7, 'A');
        b.putIfAir(29, 7, 'F');
        b.putIfAir(31, 7, 'A');
        b.putIfAir(48, 9, 'A');

        // Mountain Path #2 — Driftwood Crest (cols 65..140, arching cleanly over Vault #3, Ice-Drop Shaft & Vault #4!)
        b.ledge(65, 68, 15);
        b.ledge(70, 73, 13);
        b.ledge(75, 78, 11);
        b.mountainCrag(80, 84, 9, 2);
        b.mountainCrag(86, 98, 7, 3);
        b.ledge(100, 104, 8);
        b.mountainCrag(106, 111, 7, 2);
        b.ledge(113, 119, 6);
        b.mountainCrag(121, 135, 8, 3);
        b.ledge(137, 140, 10);
        b.ledge(137, 140, 12);
        b.ledge(137, 140, 14);
        b.putIfAir(91, 6, 'A');
        b.putIfAir(94, 6, 'A');
        b.putIfAir(127, 7, 'A');
        b.putIfAir(130, 7, 'A');

        // Extra wild foes along rapids & mountain crests
        b.putIfAir(25, 7, 'N');
        b.putIfAir(33, 7, 'R');
        b.putIfAir(39, 6, 'Q');
        b.putIfAir(46, 9, 'B');
        b.putIfAir(46, 16, 'R');
        b.putIfAir(50, 16, 'B');
        b.putIfAir(71, 12, 'B');
        b.putIfAir(82, 8, 'N');
        b.putIfAir(89, 6, 'R');
        b.putIfAir(94, 4, 'W');
        b.putIfAir(96, 6, 'B');
        b.putIfAir(108, 6, 'N');
        b.putIfAir(116, 4, 'Q');
        b.putIfAir(124, 7, 'R');
        b.putIfAir(132, 7, 'B');
        b.putIfAir(104, 16, 'R');
        b.putIfAir(124, 16, 'N');

        return new LevelData(
            "1-4  Driftwood Rapids",
            "Crack the Rapids Vaults or climb Driftwood Mountain!",
            LevelData.Theme.LAGOON,
            b.toRows()
        );
    }

    private static LevelData openAtoll() {
        // 152 columns x 20 rows — Open-Water Atoll + Towering Sea-Mountain Crag Paths!
        //   Cross straight over open water (freezing ice / riding Strider-Bots) OR climb the rocky
        //   Sea-Mountain archways above the channels & atolls to battle extra foes!
        GridBuilder base = new GridBuilder(152, 14);
        base.fillRect(0, 11, 151, 13, '~');

        // Start Atoll (0..7)
        base.island(0, 7, 11, 13);
        base.put(2, 10, 'P');
        base.put(5, 10, 'A');
        base.put(11, 10, 'U');

        // Atoll 1 (16..39): Sunflower (Grass) + Bush-Hidden Vapor Machine (Water + Fire) -> Vault #1
        base.island(16, 39, 11, 13);
        base.fillRect(28, 2, 37, 5, 'v');
        base.put(18, 10, 'A');
        base.ironVault(30, 11, 'Z', 'A');
        base.separatedElementalMechanisms(30, 11, true);
        base.put(44, 10, 'U');

        // Atoll 2 (48..77): Grate Skywalk Seesaw-to-Ice Vault #2
        base.island(48, 59, 11, 13);
        base.island(67, 77, 11, 13);
        base.put(51, 10, '#');
        base.island(52, 52, 9, 10);
        base.fillRect(53, 8, 53, 10, 'H');
        base.fillRect(53, 7, 67, 7, '+');
        base.put(55, 10, 'V');
        base.put(57, 10, 'V');
        base.put(56, 9, '%');
        base.put(61, 6, 'A');
        base.put(63, 6, 'A');
        base.ironVault(68, 11, '4', 'F');
        base.put(81, 10, 'U');

        // Atoll 3 (86..115): Sealed Ice-Drop onto Weight Plate #1 + Plate #2 -> Vault #3
        base.island(86, 115, 11, 13);
        base.put(88, 10, '#');
        base.island(89, 89, 8, 10);
        base.island(90, 90, 7, 10);
        base.iceDropShaft(92, 6, true, 11);
        base.put(92, 10, '_');
        base.put(98, 10, '_');
        base.ironVault(102, 11, '1', 'F');
        base.put(119, 10, 'U');

        // Atoll 4 (125..151): Sunflower + Vapor Machine -> Vault #4 + Cabin
        base.island(125, 151, 11, 13);
        base.put(126, 10, 'T');
        base.ironVault(137, 11, '3', 'F');
        base.separatedElementalMechanisms(137, 11, true);
        base.put(145, 10, 'A');
        base.put(147, 10, 'G');

        GridBuilder b = new GridBuilder(152, 20);
        b.loadBaseRows(base.toRows(), 6);

        // Sea-Mountain #1 — Coral Arch over the first channel (cols 4..25, clear of Wind Zone!)
        b.ledge(4, 6, 15);
        b.mountainCrag(8, 16, 12, 2);
        b.ledge(18, 24, 12);
        b.ledge(22, 25, 14);
        b.putIfAir(12, 11, 'A');

        // Sea-Mountain #2 — Atoll Peak over Vault #2 (cols 54..88)
        b.ledge(54, 57, 11);
        b.mountainCrag(59, 74, 8, 3);
        b.ledge(76, 81, 9);
        b.mountainCrag(83, 88, 11, 2);
        b.putIfAir(64, 7, 'A');
        b.putIfAir(66, 7, 'F');
        b.putIfAir(68, 7, 'A');

        // Sea-Mountain #3 — Horizon Ridge over Vault #3 & Vault #4 (cols 96..147)
        b.ledge(96, 99, 15);
        b.ledge(98, 101, 13);
        b.ledge(100, 103, 11);
        b.mountainCrag(105, 118, 8, 3);
        b.ledge(120, 124, 8);
        b.mountainCrag(126, 142, 7, 3);
        b.ledge(144, 147, 10);
        b.ledge(144, 147, 12);
        b.ledge(144, 147, 14);
        b.putIfAir(111, 7, 'A');
        b.putIfAir(132, 6, 'A');
        b.putIfAir(135, 6, 'A');

        // Extra wild foes along atolls & sea-mountains
        b.putIfAir(10, 11, 'N');
        b.putIfAir(15, 11, 'B');
        b.putIfAir(21, 16, 'R');
        b.putIfAir(43, 12, 'Q');
        b.putIfAir(50, 16, 'B');
        b.putIfAir(62, 7, 'B');
        b.putIfAir(66, 5, 'W');
        b.putIfAir(70, 7, 'R');
        b.putIfAir(76, 16, 'R');
        b.putIfAir(85, 10, 'N');
        b.putIfAir(108, 7, 'R');
        b.putIfAir(112, 16, 'B');
        b.putIfAir(115, 7, 'N');
        b.putIfAir(122, 5, 'E');
        b.putIfAir(129, 16, 'N');
        b.putIfAir(130, 6, 'B');
        b.putIfAir(134, 4, 'W');
        b.putIfAir(138, 6, 'R');

        return new LevelData(
            "1-5  Open Atoll",
            "Cross open water or scale towering Sea-Mountains!",
            LevelData.Theme.LAGOON,
            b.toRows()
        );
    }

    private static LevelData skywardShoals() {
        // 152 columns x 20 rows — High Floating Islets + Upper Sky-Mountain Paths!
        GridBuilder base = new GridBuilder(152, 14);
        base.fillRect(0, 11, 151, 13, '~');

        // Start floating islet (0..5)
        base.island(0, 5, 9, 10);
        base.put(2, 8, 'P');
        base.put(4, 8, 'A');
        base.put(8, 9, '>');
        base.put(12, 8, 'M');
        base.put(10, 10, 'U');

        // High Island 1 (16..37, row 7): Down-Draft Wind + Sunflower & Vapor Machine -> Vault #1
        base.island(16, 37, 7, 8);
        base.fillRect(28, 0, 35, 1, 'v');
        base.put(18, 6, 'T');
        base.ironVault(29, 7, '1', 'A');
        base.separatedElementalMechanisms(29, 7, false);

        base.put(41, 8, '>');
        base.put(46, 8, 'M');
        base.put(43, 10, 'U');

        // High Island 2 (50..73, row 7): Iron Grate Skywalk Seesaw -> Vault #2
        base.island(50, 58, 7, 8);
        base.fillRect(59, 7, 64, 7, '~');
        base.fillRect(59, 8, 64, 8, 'D');
        base.island(65, 73, 7, 8);
        base.fillRect(51, 5, 52, 5, '=');
        base.fillRect(53, 4, 53, 6, 'H');
        base.fillRect(53, 3, 65, 3, '+');
        base.put(55, 6, 'V');
        base.put(57, 6, 'V');
        base.put(56, 5, '%');
        base.put(60, 2, 'A');
        base.ironVault(66, 7, '2', 'F');

        base.put(77, 8, '<');
        base.put(81, 7, 'M');
        base.put(79, 10, 'U');

        // High Island 3 (86..110, row 7): Twin Ally Weight Plates -> Vault #3 (Waterfall spills off left lip!)
        base.island(86, 110, 7, 8);
        base.put(86, 6, 'T');
        base.put(88, 6, 'B');
        base.put(92, 6, '_');
        base.put(93, 5, '=');
        base.ironVault(95, 7, 'Y', 'F');
        base.put(102, 5, '=');
        base.put(103, 6, '_');
        base.put(107, 6, 'R');

        base.put(114, 7, '<');
        base.put(117, 7, '>');
        base.put(115, 10, 'U');

        // High Island 4 (120..141, row 7): Sunflower & Vapor Machine -> Vault #4
        base.island(120, 141, 7, 8);
        base.ironVault(132, 7, '3', 'F');
        base.separatedElementalMechanisms(132, 7, false);

        // Final moving platform & High Cabin Islet (145..151, row 7)
        base.put(143, 7, '>');
        base.island(145, 151, 7, 8);
        base.put(146, 6, 'A');
        base.put(148, 6, 'G');

        GridBuilder b = new GridBuilder(152, 20);
        b.loadBaseRows(base.toRows(), 6);

        // Upper perch on Island 1 left (cleanly left of Wind Zone!)
        b.ledge(17, 23, 10);
        b.putIfAir(18, 9, 'A');
        b.putIfAir(22, 9, 'A');

        // Sky-Mountain #1 — Shoal Crest (cols 39..84, soaring cleanly above Island 2's Grate Skywalk!)
        b.ledge(39, 43, 11);
        b.ledge(45, 49, 8);
        b.ledge(48, 50, 6);
        b.mountainCrag(52, 72, 4, 3);
        b.ledge(74, 77, 6);
        b.ledge(78, 81, 8);
        b.ledge(81, 84, 10);
        b.putIfAir(58, 3, 'A');
        b.putIfAir(61, 3, 'F');
        b.putIfAir(65, 3, 'A');

        // Sky-Mountain #2 — Cloudbreak Ridge (cols 86..148, arching high over Vault #3 & Vault #4!)
        b.ledge(86, 89, 10);
        b.ledge(89, 92, 8);
        b.mountainCrag(94, 108, 5, 3);
        b.ledge(110, 114, 6);
        b.putIfAir(117, 6, '>');
        b.mountainCrag(122, 138, 5, 3);
        b.ledge(140, 143, 7);
        b.ledge(143, 146, 9);
        b.ledge(145, 148, 11);
        b.putIfAir(100, 4, 'A');
        b.putIfAir(128, 4, 'A');
        b.putIfAir(131, 4, 'A');

        // Extra wild foes along sea-islets & upper sky-mountains
        b.putIfAir(20, 9, 'B');
        b.putIfAir(22, 12, 'R');
        b.putIfAir(52, 12, 'R');
        b.putIfAir(55, 3, 'R');
        b.putIfAir(62, 3, 'N');
        b.putIfAir(67, 2, 'W');
        b.putIfAir(70, 3, 'B');
        b.putIfAir(79, 5, 'Q');
        b.putIfAir(97, 4, 'N');
        b.putIfAir(104, 4, 'R');
        b.putIfAir(112, 3, 'E');
        b.putIfAir(125, 4, 'B');
        b.putIfAir(130, 2, 'W');
        b.putIfAir(134, 4, 'N');
        b.putIfAir(123, 12, 'B');
        b.putIfAir(128, 12, 'R');

        // Secret Waterfall & Hidden Under-Island Cave Tunnel beneath High Island 3 (cols 74..110)!
        //   - Sea-rock approach islet (75..76) + return mossy step (74..75, row 15) lead toward the Waterfall (84..85).
        //   - A nearby wild Wing-Bot ('E' at 75,11) flutters over the approach — tame a Wing-Bot (glows in the dark!)
        //     to illuminate a 4-tile radius through the tunnel; otherwise ONLY the cave entrance is illuminated!
        b.island(75, 76, 17, 19);
        b.ledge(74, 75, 15);
        b.putIfAir(75, 16, 'A');
        b.putIfAir(75, 11, 'E');
        // Unbroken 2-tile-wide Waterfall curtain pouring off High Island 3 straight into the ocean!
        b.fillRect(84, 13, 85, 16, '&');
        // Shadowed sea-cave tunnel (cols 86..108, rows 15..16) sealed on the east by solid cliff (cols 109..110)!
        b.fillRect(86, 15, 108, 16, ',');
        b.fillRect(109, 15, 110, 19, 'D');
        // Interior cavern ledges (91..96 and 102..108) separated by an inner water channel (97..101)
        b.island(91, 96, 17, 19);
        b.put(92, 16, 'A');
        b.put(94, 16, 'N');
        b.put(95, 16, 'A');
        b.island(102, 108, 17, 19);
        b.put(103, 16, 'R');
        b.put(104, 16, 'A');
        b.put(105, 16, 'F');
        b.put(106, 16, 'T');
        b.put(107, 16, 'A');

        return new LevelData(
            "1-6  Skyward Shoals",
            "Glide across shoals, scale peaks & freeze into the Waterfall Cave!",
            LevelData.Theme.LAGOON,
            b.toRows()
        );
    }

    private static LevelData skyIslands() {
        // 156 columns x 20 rows — Floating Sky Islands + High Sky-Mountain Crags!
        GridBuilder base = new GridBuilder(156, 14);

        // Island 1 (0..11, row 10)
        base.island(0, 11, 10, 11);
        base.put(2, 9, 'P');
        base.put(5, 9, 'A');
        base.fillRect(7, 8, 9, 8, '=');
        base.put(8, 7, 'T');

        // Island 2 (14..45, row 10): Roofed Brick Wall + Ice-Drop onto Plate #1 + Plate #2 -> Vault #1
        base.island(14, 45, 10, 11);
        base.put(15, 9, 'B');
        base.fillRect(17, 7, 19, 7, 'S');
        base.fillRect(18, 8, 18, 9, 'S');
        base.fillRect(22, 8, 23, 8, '=');
        base.fillRect(22, 6, 23, 6, '=');
        base.iceDropShaft(25, 5, true, 10);
        base.put(25, 9, '_');
        base.put(31, 9, '_');
        base.ironVault(35, 10, '3', 'F');

        base.fillRect(46, 9, 48, 9, '=');

        // Island 3 (49..81, row 9): Down-Draft Wind + Sunflower & Vapor Machine -> Vault #2
        base.island(49, 81, 9, 10);
        base.fillRect(67, 1, 76, 3, 'v');
        base.put(51, 8, 'A');
        base.ironVault(69, 9, '2', 'A');
        base.separatedElementalMechanisms(69, 9, false);

        base.fillRect(82, 9, 84, 9, '=');

        // Island 4 (85..119, row 10): Iron Grate Skywalk Seesaw -> Vault #3
        base.island(85, 96, 10, 11);
        base.fillRect(97, 10, 102, 10, '~');
        base.fillRect(97, 11, 102, 11, 'D');
        base.island(103, 119, 10, 11);
        base.fillRect(88, 8, 89, 8, '=');
        base.fillRect(90, 7, 90, 9, 'H');
        base.fillRect(90, 6, 104, 6, '+');
        base.put(92, 9, 'V');
        base.put(94, 9, 'V');
        base.put(93, 8, '%');
        base.put(98, 5, 'A');
        base.ironVault(105, 10, 'Y', 'F');

        base.fillRect(120, 10, 122, 10, '=');

        // Island 5 (123..155, row 10): Magma Dam + Dual Ally Weight Plates -> Vault #4 + Cabin
        base.island(123, 155, 10, 11);
        base.fillRect(125, 10, 127, 11, 'K');
        base.put(129, 9, 'T');
        base.put(130, 9, 'B');
        base.put(134, 9, '_');
        base.put(135, 8, '=');
        base.ironVault(137, 10, '1', 'F');
        base.put(144, 8, '=');
        base.put(145, 9, '_');
        base.put(148, 9, 'R');
        base.put(151, 9, 'G');

        GridBuilder b = new GridBuilder(156, 20);
        b.loadBaseRows(base.toRows(), 6);

        // Sky-Mountain #1 — Ruin Crag (cols 28..65, cleanly right of Ice-Drop Shaft & left of Wind Zone!)
        b.ledge(28, 31, 13);
        b.ledge(29, 32, 11);
        b.mountainCrag(33, 45, 8, 3);
        b.ledge(47, 50, 9);
        b.mountainCrag(52, 63, 7, 3);
        b.ledge(63, 65, 10);
        b.ledge(63, 65, 12);
        b.putIfAir(38, 7, 'A');
        b.putIfAir(57, 6, 'F');
        b.putIfAir(59, 6, 'A');

        // Sky-Mountain #2 — Nimbus Peak (cols 80..152, soaring over Grate Skywalk, Magma Dam & Vault #4!)
        b.ledge(80, 83, 13);
        b.ledge(84, 87, 11);
        b.ledge(88, 91, 9);
        b.mountainCrag(93, 109, 6, 3);
        b.ledge(111, 116, 7);
        b.mountainCrag(118, 143, 6, 3);
        b.ledge(145, 148, 9);
        b.ledge(147, 150, 11);
        b.ledge(149, 152, 13);
        b.putIfAir(99, 5, 'A');
        b.putIfAir(124, 5, 'A');
        b.putIfAir(135, 5, 'A');

        // Extra wild foes along lower sky ruins & mountain peaks
        b.putIfAir(36, 7, 'R');
        b.putIfAir(42, 7, 'N');
        b.putIfAir(48, 6, 'Q');
        b.putIfAir(55, 6, 'B');
        b.putIfAir(61, 6, 'R');
        b.putIfAir(54, 14, 'B');
        b.putIfAir(60, 14, 'N');
        b.putIfAir(96, 5, 'N');
        b.putIfAir(102, 3, 'W');
        b.putIfAir(106, 5, 'R');
        b.putIfAir(121, 5, 'B');
        b.putIfAir(129, 5, 'N');
        b.putIfAir(134, 3, 'E');
        b.putIfAir(139, 5, 'R');
        b.putIfAir(87, 15, 'R');
        b.putIfAir(114, 15, 'B');

        return new LevelData(
            "1-7  Sky Islands",
            "Leap sky ruins or scale the high Nimbus Mountains!",
            LevelData.Theme.SKY_ISLANDS,
            b.toRows()
        );
    }

    private static LevelData windwardIsles() {
        // 156 columns x 20 rows — Windward Isles + High Mountain Ridges!
        GridBuilder base = new GridBuilder(156, 14);

        // Start islet (0..6, row 10)
        base.island(0, 6, 10, 11);
        base.put(2, 9, 'P');
        base.put(4, 9, 'A');
        base.put(10, 10, '>');
        base.put(15, 9, 'M');

        // Islet 1 (18..43, row 9): Down-Draft Wind + Sunflower & Vapor Machine -> Vault #1
        base.island(18, 43, 9, 10);
        base.fillRect(32, 1, 41, 3, 'v');
        base.ironVault(34, 9, '1', 'A');
        base.separatedElementalMechanisms(34, 9, false);

        base.put(47, 9, '<');
        base.put(52, 8, 'M');

        // Islet 2 (56..81, row 8): Sunflower & Vapor Machine -> Vault #2
        base.island(56, 81, 8, 9);
        base.put(57, 7, 'T');
        base.ironVault(72, 8, 'Y', 'F');
        base.separatedElementalMechanisms(72, 8, false);

        base.put(85, 8, '>');
        base.put(90, 9, 'M');

        // Islet 3 (94..123, row 10): Multi-Stage Ice-Drop Chain -> Vault #3
        base.island(94, 99, 10, 11);
        base.fillRect(100, 10, 103, 10, '~');
        base.fillRect(100, 11, 103, 11, 'D');
        base.island(104, 104, 10, 11);
        base.put(104, 9, 'S');
        base.fillRect(105, 10, 108, 10, '~');
        base.fillRect(105, 11, 108, 11, 'D');
        base.island(109, 123, 10, 11);
        base.fillRect(95, 8, 96, 8, '=');
        base.fillRect(95, 6, 96, 6, '=');
        base.iceDropShaft(98, 5, false, 10);
        base.ironVault(111, 10, '2', 'F');

        base.put(126, 9, '<');
        base.put(130, 9, '>');

        // Islet 4 (133..155, row 9): Ally Weight Plates -> Vault #4 + Cabin
        base.island(133, 155, 9, 10);
        base.put(135, 8, 'B');
        base.put(138, 8, '_');
        base.put(139, 7, '=');
        base.ironVault(141, 9, '3', 'F');
        base.put(148, 7, '=');
        base.put(149, 8, '_');
        base.put(152, 8, 'G');

        GridBuilder b = new GridBuilder(156, 20);
        b.loadBaseRows(base.toRows(), 6);

        // Elevated perch on Islet 1 left (cleanly left of Wind Zone!)
        b.ledge(19, 26, 12);
        b.putIfAir(24, 11, 'A');

        // Windward Mountain #1 — Gale Crest (cols 44..95, cleanly above Islet 2 & Vault #2!)
        b.ledge(44, 47, 12);
        b.ledge(49, 52, 10);
        b.ledge(54, 57, 8);
        b.mountainCrag(59, 78, 5, 3);
        b.ledge(80, 84, 7);
        b.mountainCrag(86, 93, 8, 2);
        b.ledge(93, 95, 11);
        b.ledge(93, 95, 13);
        b.putIfAir(65, 4, 'A');
        b.putIfAir(69, 4, 'F');
        b.putIfAir(71, 4, 'A');

        // Windward Mountain #2 — Zephyr Summit (cols 102..153, cleanly right of Ice-Drop Shaft!)
        b.ledge(102, 105, 13);
        b.ledge(106, 109, 11);
        b.ledge(110, 113, 9);
        b.mountainCrag(115, 131, 6, 3);
        b.ledge(133, 136, 7);
        b.mountainCrag(138, 148, 6, 3);
        b.ledge(149, 152, 9);
        b.ledge(150, 153, 11);
        b.ledge(150, 153, 13);
        b.putIfAir(122, 5, 'A');
        b.putIfAir(143, 5, 'A');

        // Extra wild foes along lower islets & windward mountains
        b.putIfAir(22, 11, 'B');
        b.putIfAir(21, 14, 'R');
        b.putIfAir(62, 4, 'N');
        b.putIfAir(68, 2, 'W');
        b.putIfAir(74, 4, 'R');
        b.putIfAir(82, 4, 'Q');
        b.putIfAir(89, 7, 'B');
        b.putIfAir(61, 13, 'N');
        b.putIfAir(66, 13, 'R');
        b.putIfAir(118, 5, 'R');
        b.putIfAir(126, 5, 'B');
        b.putIfAir(134, 4, 'E');
        b.putIfAir(141, 5, 'N');
        b.putIfAir(145, 3, 'W');
        b.putIfAir(119, 15, 'R');
        b.putIfAir(121, 15, 'B');

        return new LevelData(
            "1-8  Windward Isles",
            "Time gliding platforms or conquer Zephyr Peaks!",
            LevelData.Theme.SKY_ISLANDS,
            b.toRows()
        );
    }

    private static LevelData starlitStratosphere() {
        // 140 columns x 26 rows — Expanded High-Altitude Vertical Ascent + Parallel Starry Mountain Paths!
        //   Climbs skyward across 4 vault tiers with branching high-crag mountain routes over EVERY tier!
        GridBuilder base = new GridBuilder(140, 22);

        // Start Sky Ledge (0..6, row 19)
        base.island(0, 6, 19, 20);
        base.put(2, 18, 'P');
        base.put(4, 18, 'A');
        base.put(10, 18, '>');

        // Tier 1 (14..38, row 17): Sunflower & Vapor Machine -> Vault #1
        base.island(14, 38, 17, 18);
        base.put(16, 16, 'T');
        base.ironVault(30, 17, '1', 'F');
        base.separatedElementalMechanisms(30, 17, false);

        base.put(41, 16, '>');
        base.put(44, 14, '<');

        // Tier 2 (48..75, row 13): Cloud-Deck Grate Ice-Drop onto Plate #1 + Plate #2 -> Vault #2
        base.island(48, 75, 13, 14);
        base.fillRect(50, 11, 51, 11, '=');
        base.fillRect(50, 9, 51, 9, '=');
        base.iceDropShaft(53, 8, true, 13);
        base.put(53, 12, '_');
        base.put(59, 12, '_');
        base.ironVault(63, 13, '2', 'F');

        base.put(78, 12, 'M');
        base.put(82, 10, '<');

        // Tier 3 (86..111, row 9): Aurora Down-Draft Wind + Sunflower & Vapor Machine -> Vault #3
        base.island(86, 111, 9, 10);
        base.fillRect(99, 1, 108, 3, 'v');
        base.ironVault(101, 9, '3', 'F');
        base.separatedElementalMechanisms(101, 9, false);

        base.put(114, 8, '>');
        base.put(116, 6, '<');

        // Tier 4 (118..139, row 5): Starlit Summit Ally Weight Plates -> Vault #4 + Summit Cabin!
        base.island(118, 139, 5, 6);
        base.put(119, 4, 'T');
        base.put(120, 4, 'B');
        base.put(123, 4, '_');
        base.put(124, 3, '=');
        base.ironVault(126, 5, 'Y', 'F');
        base.put(133, 3, '=');
        base.put(134, 4, '_');
        base.put(136, 4, 'G');

        GridBuilder b = new GridBuilder(140, 26);
        b.loadBaseRows(base.toRows(), 4);

        // Starlit Crag #1 (cols 15..45, parallel mountain route above Tier 1 -> links straight to Tier 2!)
        b.ledge(15, 18, 18);
        b.ledge(20, 23, 16);
        b.mountainCrag(25, 38, 13, 3);
        b.ledge(40, 45, 14);
        b.putIfAir(31, 12, 'A');
        b.putIfAir(33, 12, 'A');

        // Starlit Crag #2 (cols 56..84, parallel mountain route above Tier 2 -> links right onto Tier 3!)
        b.ledge(56, 59, 14);
        b.ledge(58, 61, 12);
        b.mountainCrag(62, 75, 9, 3);
        b.ledge(77, 83, 10);
        b.putIfAir(68, 8, 'A');
        b.putIfAir(71, 8, 'A');

        // Starlit Crag #3 (Tier 3 West Cliff left of Wind Zone + High Summit Overlook Arch above Tier 4!)
        b.ledge(87, 90, 10);
        b.mountainCrag(91, 97, 8, 2);
        b.ledge(118, 120, 6);
        b.ledge(120, 122, 4);
        b.ledge(124, 134, 3);
        b.putIfAir(126, 2, 'A');
        b.putIfAir(129, 2, 'F');
        b.putIfAir(132, 2, 'A');

        // Extra wild foes across all 4 tiers & starry mountain crags
        b.putIfAir(21, 20, 'B');
        b.putIfAir(25, 20, 'N');
        b.putIfAir(28, 12, 'R');
        b.putIfAir(35, 12, 'N');
        b.putIfAir(42, 11, 'Q');
        b.putIfAir(57, 16, 'B');
        b.putIfAir(72, 16, 'R');
        b.putIfAir(65, 8, 'R');
        b.putIfAir(70, 6, 'W');
        b.putIfAir(73, 8, 'N');
        b.putIfAir(80, 9, 'B');
        b.putIfAir(90, 12, 'B');
        b.putIfAir(94, 7, 'R');
        b.putIfAir(95, 5, 'E');
        b.putIfAir(129, 1, 'W');
        b.putIfAir(132, 8, 'R');

        return new LevelData(
            "1-9  Starlit Summit",
            "Ascend 4 starry tiers & mountain crags to the Boss!",
            LevelData.Theme.HIGH_SKY,
            b.toRows()
        );
    }

    private static LevelData clockworkCitadel() {
        // 44 columns x 18 rows — World-1 Boss Citadel with High Battlement Mountain Tiers & Guardians!
        //   Approach (cols 0..11): Straight lower gatehouse OR upper mountain battlement ramp with foes!
        //   Grand Arena (cols 12..34): Multi-tiered platforms (rows 13, 11, 8) to dodge & Ground Slam the Queen!
        //   Victory Vault (cols 35..43): Sealed by Iron-Bar Gate '|' until the Clockwork Queen is defeated!
        GridBuilder b = new GridBuilder(44, 18);

        // Floor & Citadel foundation (rows 15..17)
        b.island(0, 43, 15, 17);
        b.fillRect(12, 15, 12, 17, 'H');
        b.fillRect(21, 15, 23, 17, 'H');
        b.fillRect(32, 15, 32, 17, 'H');
        b.fillRect(35, 15, 43, 17, 'H');

        // Spawn & Approach (cols 0..11): straight lower road OR climb the Citadel Crag above!
        b.put(2, 14, 'P');
        b.put(4, 14, 'A');
        b.put(5, 14, 'T');
        b.put(6, 14, 'A');
        b.ledge(3, 5, 12);
        b.mountainCrag(6, 11, 10, 2);
        b.put(7, 9, 'A');
        b.put(10, 9, 'A');
        // Guardian foes on both the lower gatehouse & upper battlement approach!
        b.put(8, 14, 'B');
        b.put(10, 14, 'N');
        b.put(9, 9, 'R');

        // Grand Arena (cols 12..34): side bushes + 3 tiers of battle platforms + high Citadel Peak!
        b.put(13, 14, 'V');
        b.put(33, 14, 'V');
        b.ledge(14, 17, 13);
        b.ledge(29, 32, 13);
        b.ledge(18, 21, 11);
        b.ledge(25, 28, 11);
        b.ledge(20, 26, 8);
        b.put(22, 7, 'A');
        b.put(24, 7, 'A');
        b.put(15, 10, 'Q');

        // The Clockwork Queen ('C') hovering centrally at col 24, row 11
        b.put(24, 11, 'C');

        // Victory Iron Vault (cols 35..43)
        b.fillRect(35, 11, 43, 11, 'H');
        b.fillRect(35, 12, 35, 14, '|');
        b.fillRect(43, 12, 43, 14, 'H');
        b.put(37, 14, 'F');
        b.put(39, 14, 'G');

        return new LevelData(
            "1-10 Clockwork Queen",
            "Scale the Citadel tiers & vanquish the Clockwork Queen!",
            LevelData.Theme.HIGH_SKY,
            b.toRows(),
            false,
            true
        );
    }
}
