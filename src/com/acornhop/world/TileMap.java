package com.acornhop.world;

import com.acornhop.core.ElementType;
import com.acornhop.entity.ClockworkQueen;
import com.acornhop.entity.Collectible;
import com.acornhop.entity.Critter;
import com.acornhop.entity.LightPole;
import com.acornhop.entity.MovingPlatform;
import com.acornhop.entity.PuzzleGate;
import com.acornhop.entity.PuzzleSwitch;
import com.acornhop.entity.RollingBoulder;
import com.acornhop.entity.SeesawPlatform;
import com.acornhop.gfx.PixelSprite;
import com.acornhop.gfx.SpriteBank;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * 2D tile grid parsed from a {@link LevelData} ASCII blueprint.
 * Handles tile collision queries, elemental scenery transformations
 * (burn bushes, extinguish fire, solidify magma -> obsidian, freeze water -> ice),
 * mushroom squash animations, and camera-culled rendering.
 */
public final class TileMap {

    public static final int TILE_SIZE = 16;

    public enum Reaction {
        NONE,
        BUSH_IGNITED,
        BUSH_GROWN,
        FIRE_EXTINGUISHED,
        MAGMA_SOLIDIFIED,
        WATER_FROZEN,
        ICE_MELTED,
        ICE_EVAPORATED,
        BLOCK_VINED,
        VINED_BLOCK_DESTROYED
    }

    public record ReactionOutcome(Reaction reaction, int col, int row) {
        public static final ReactionOutcome NONE = new ReactionOutcome(Reaction.NONE, -1, -1);
    }

    private record WindZone(TileType type, int minCol, int maxCol, int minRow, int maxRow) {}

    private static final int MAX_BUSH_STACK_HEIGHT = 5;
    public static final double BUSH_REGROW_DURATION = 10.0;
    private static final Color WIND_CURL_OUTER = new Color(225, 250, 255, 130);
    private static final Color WIND_CURL_INNER = new Color(185, 240, 255, 80);
    private static final Color[] WIND_COLORS = new Color[16];
    static {
        for (int i = 0; i < WIND_COLORS.length; i++) {
            double t = i / (double) (WIND_COLORS.length - 1);
            double envelope = Math.sin(t * Math.PI);
            int alpha = (int) Math.round(45 + 165 * Math.pow(envelope, 0.7));
            if (t > 0.62 && t < 0.90) {
                WIND_COLORS[i] = new Color(245, 253, 255, Math.min(220, alpha));
            } else {
                WIND_COLORS[i] = new Color(185, 240, 255, Math.max(35, Math.min(185, alpha)));
            }
        }
    }

    private final LevelData levelData;
    private final TileType[][] grid;
    private final boolean[][] originallyWater;
    private final boolean[][] hiddenCaveArea;
    private final int cols;
    private final int rows;
    private boolean hasHiddenCave;
    private boolean hasCaveEntrance;
    private double caveEntranceX;
    private double caveEntranceY;

    private final Point2D.Double spawnPoint = new Point2D.Double(32, 128);
    private Rectangle2D.Double goalBounds = new Rectangle2D.Double(0, 0, 32, 32);
    private final List<Collectible> initialCollectibles = new ArrayList<>();
    private final List<Critter> initialCritters = new ArrayList<>();
    private final List<LightPole> initialLightPoles = new ArrayList<>();
    private final List<MovingPlatform> initialMovingPlatforms = new ArrayList<>();
    private final List<SeesawPlatform> initialSeesaws = new ArrayList<>();
    private final List<int[]> initialIceBoulders = new ArrayList<>();
    private final List<PuzzleSwitch> initialSwitches = new ArrayList<>();
    private final List<PuzzleGate> puzzleGates = new ArrayList<>();
    private final List<int[]> parsedGateTiles = new ArrayList<>();
    private final List<WindZone> windZones = new ArrayList<>();
    private int bossSpawnCol = -1;
    private int bossSpawnRow = -1;

    private final Map<Long, Double> burnTimers = new HashMap<>();
    private final Map<Long, Double> bushRegrowTimers = new HashMap<>();
    private final List<int[]> recentFloodedCells = new ArrayList<>();
    private final List<int[]> recentRegrownBushes = new ArrayList<>();
    private double waterFloodTimer;
    private double animTime;

    public TileMap(LevelData levelData) {
        this.levelData = levelData;
        String[] lines = levelData.rows();
        this.rows = lines.length;
        int maxCols = 0;
        for (String line : lines) {
            maxCols = Math.max(maxCols, line.length());
        }
        this.cols = maxCols;
        this.grid = new TileType[rows][cols];
        this.originallyWater = new boolean[rows][cols];
        this.hiddenCaveArea = new boolean[rows][cols];

        for (int r = 0; r < rows; r++) {
            String line = lines[r];
            for (int c = 0; c < cols; c++) {
                char ch = c < line.length() ? line.charAt(c) : '.';
                grid[r][c] = parseCell(ch, c, r);
            }
        }
        buildPuzzleGates();
        linkPuzzleSwitchesToVaults();
        fillCaveWallBehindEntities();
        extendWindZonesToSky();
        buildWindZones();

        // Snapshot all original water body cells so water can reclaim empty spaces
        // when Ice dams break or an entire water layer's Ice is melted/destroyed!
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                originallyWater[r][c] = (grid[r][c] == TileType.WATER);
            }
        }
    }

    private void linkPuzzleSwitchesToVaults() {
        if (initialSwitches.isEmpty() || puzzleGates.isEmpty()) {
            return;
        }
        for (PuzzleSwitch sw : initialSwitches) {
            int bestGroup = 0;
            int bestDist = Integer.MAX_VALUE;
            for (PuzzleGate gate : puzzleGates) {
                int dist = Math.abs(gate.getGateCol() - sw.getTileCol());
                if (dist < bestDist) {
                    bestDist = dist;
                    bestGroup = gate.getVaultGroupId();
                }
            }
            sw.setVaultGroupId(bestGroup);
        }

        // Configure separated elemental mechanism behaviors automatically from level geometry:
        // 1. Any CRYO_CRYSTAL ('$') placed inside a water body becomes a Submerged Water Token
        //    (restoring WATER tile behind it until Frog Water freezes an Ice Block under it!).
        for (PuzzleSwitch sw : initialSwitches) {
            if (sw.getKind() == PuzzleSwitch.Kind.CRYO_CRYSTAL) {
                int c = sw.getTileCol();
                int r = sw.getTileRow();
                boolean inWaterBody = getTile(c - 1, r).isWater()
                    || getTile(c + 1, r).isWater()
                    || getTile(c, r + 1).isWater();
                if (inWaterBody) {
                    grid[r][c] = TileType.WATER;
                    sw.setSubmergedInWater(true);
                }
            }
        }

        // 2. Any STEAM_BOILER ('@') sharing a vault group with a SPROUT_PEDESTAL ('^') starts
        //    submerged underground until the Sunflower's vines finish spreading across the roof blocks it sits on!
        for (PuzzleSwitch sw : initialSwitches) {
            if (sw.getKind() == PuzzleSwitch.Kind.STEAM_BOILER) {
                for (PuzzleSwitch other : initialSwitches) {
                    if (other.getVaultGroupId() == sw.getVaultGroupId()
                            && other.getKind() == PuzzleSwitch.Kind.SPROUT_PEDESTAL) {
                        sw.setSubmergedUnderground(true);
                        int span = countContiguousRoofSpan(other.getTileCol(), other.getTileRow() + 1);
                        other.setVineSpreadTiles(span);
                        break;
                    }
                }
            }
        }
    }

    /**
     * Ensures tunnel entities/collectibles inherit the cave backdrop directly above them,
     * and marks the entire hidden cave footprint (interior + floor beneath) so it stays
     * concealed as a solid cliff wall until the hero reaches the last tile under the waterfall!
     */
    private void fillCaveWallBehindEntities() {
        for (int r = 1; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (grid[r][c] == TileType.AIR && grid[r - 1][c] == TileType.CAVE_BG) {
                    grid[r][c] = TileType.CAVE_BG;
                }
            }
        }
        double entranceSumX = 0.0;
        double entranceSumY = 0.0;
        int entranceCount = 0;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (grid[r][c] == TileType.CAVE_BG) {
                    hasHiddenCave = true;
                    hiddenCaveArea[r][c] = true;
                    if (getTile(c - 1, r) == TileType.WATERFALL) {
                        entranceSumX += c * TILE_SIZE;
                        entranceSumY += (r + 0.5) * TILE_SIZE;
                        entranceCount++;
                    } else if (getTile(c + 1, r) == TileType.WATERFALL) {
                        entranceSumX += (c + 1) * TILE_SIZE;
                        entranceSumY += (r + 0.5) * TILE_SIZE;
                        entranceCount++;
                    }
                    // Also mask the cavern floor/ocean strip directly underneath the tunnel from outside view!
                    for (int br = r + 1; br < rows; br++) {
                        hiddenCaveArea[br][c] = true;
                    }
                }
            }
        }
        if (entranceCount > 0) {
            hasCaveEntrance = true;
            caveEntranceX = entranceSumX / entranceCount;
            caveEntranceY = entranceSumY / entranceCount;
        }
    }

    /**
     * Returns true iff the hero is inside a hidden waterfall tunnel OR standing on the exact
     * last waterfall tile directly touching the tunnel mouth!
     */
    public boolean isHeroAtOrInsideHiddenCave(double heroCenterX, double heroCenterY) {
        if (!hasHiddenCave) {
            return false;
        }
        int hc = (int) Math.floor(heroCenterX / TILE_SIZE);
        int hr = (int) Math.floor(heroCenterY / TILE_SIZE);
        if (hr < 0 || hr >= rows || hc < 0 || hc >= cols) {
            return false;
        }
        if (grid[hr][hc] == TileType.CAVE_BG) {
            return true;
        }
        if (grid[hr][hc] == TileType.WATERFALL) {
            return getTile(hc + 1, hr) == TileType.CAVE_BG || getTile(hc - 1, hr) == TileType.CAVE_BG;
        }
        return false;
    }

    /**
     * Extends every air-current column all the way up to the top of the sky (row 0)
     * so flying Wing-Bots can never soar over the top of a wind current to bypass it!
     */
    private void extendWindZonesToSky() {
        for (int c = 0; c < cols; c++) {
            int topWindRow = -1;
            for (int r = 0; r < rows; r++) {
                if (grid[r][c].isWind()) {
                    topWindRow = r;
                    break;
                }
            }
            if (topWindRow > 0) {
                TileType windType = grid[topWindRow][c];
                for (int r = topWindRow - 1; r >= 0; r--) {
                    if (grid[r][c] == TileType.AIR) {
                        grid[r][c] = windType;
                    } else if (grid[r][c].isSolid()) {
                        break;
                    }
                }
            }
        }
    }

    /** Groups connected wind cells of the same direction into seamless world-space WindZones for curvy line rendering. */
    private void buildWindZones() {
        windZones.clear();
        boolean[][] visited = new boolean[rows][cols];
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (visited[r][c] || !grid[r][c].isWind()) {
                    continue;
                }
                TileType type = grid[r][c];
                int minC = c, maxC = c, minR = r, maxR = r;
                java.util.ArrayDeque<int[]> q = new java.util.ArrayDeque<>();
                q.add(new int[]{c, r});
                visited[r][c] = true;
                while (!q.isEmpty()) {
                    int[] cell = q.poll();
                    int cc = cell[0], cr = cell[1];
                    minC = Math.min(minC, cc);
                    maxC = Math.max(maxC, cc);
                    minR = Math.min(minR, cr);
                    maxR = Math.max(maxR, cr);
                    for (int[] d : dirs) {
                        int nc = cc + d[0], nr = cr + d[1];
                        if (nc >= 0 && nc < cols && nr >= 0 && nr < rows
                                && !visited[nr][nc] && grid[nr][nc] == type) {
                            visited[nr][nc] = true;
                            q.add(new int[]{nc, nr});
                        }
                    }
                }
                windZones.add(new WindZone(type, minC, maxC, minR, maxR));
            }
        }
    }

    private void buildPuzzleGates() {
        if (parsedGateTiles.isEmpty()) {
            return;
        }
        // Group contiguous vertical '|' tiles per column, pairing iron doors within 8 cols into one vault!
        Map<Integer, List<Integer>> byCol = new HashMap<>();
        for (int[] gt : parsedGateTiles) {
            byCol.computeIfAbsent(gt[0], k -> new ArrayList<>()).add(gt[1]);
        }
        List<Integer> sortedGateCols = new ArrayList<>(byCol.keySet());
        sortedGateCols.sort(Integer::compareTo);
        int groupId = 0;
        int prevCol = -100;
        for (int gateCol : sortedGateCols) {
            if (prevCol >= 0 && gateCol - prevCol > 8) {
                groupId++;
            }
            List<Integer> rs = byCol.get(gateCol);
            rs.sort(Integer::compareTo);
            int topRow = rs.get(0);
            int span = rs.get(rs.size() - 1) - topRow + 1;
            puzzleGates.add(new PuzzleGate(gateCol, topRow, span, groupId));
            prevCol = gateCol;
        }
    }

    private TileType parseCell(char ch, int c, int r) {
        double wx = c * TILE_SIZE;
        double wy = r * TILE_SIZE;
        return switch (ch) {
            case '#' -> TileType.GRASS;
            case 'D' -> TileType.DIRT;
            case 'S' -> TileType.STONE;
            case 'H' -> TileType.IRON;
            case '+' -> TileType.IRON_GRATE;
            case 'v' -> TileType.WIND_DOWN;
            case '[' -> TileType.WIND_LEFT;
            case 'b' -> TileType.WIND_BACK_DOWN;
            case '=' -> TileType.MOSSY_LOG;
            case '~' -> TileType.WATER;
            case '&' -> TileType.WATERFALL;
            case ',' -> TileType.CAVE_BG;
            case 'I' -> TileType.ICE;
            case 'V' -> TileType.BUSH;
            case 'X' -> TileType.FIRE_HAZARD;
            case 'K' -> TileType.MAGMA;
            case 'P' -> {
                spawnPoint.setLocation(wx + 3, wy + 3);
                yield TileType.AIR;
            }
            case 'A' -> {
                initialCollectibles.add(new Collectible(wx + 2, wy + 2, Collectible.Type.ACORN));
                yield TileType.AIR;
            }
            case 'F' -> {
                initialCollectibles.add(new Collectible(wx, wy, Collectible.Type.FIREFLY_JAR));
                yield TileType.AIR;
            }
            case 'T' -> {
                initialCollectibles.add(new Collectible(wx, wy, Collectible.Type.TAMING_CRYSTAL));
                yield TileType.AIR;
            }
            // Elemental Hopper Beetles (Green=Grass, Red=Fire, Blue=Water)
            case 'B' -> {
                initialCritters.add(new Critter(wx + 1, wy + 4, Critter.Variant.HOPPER, ElementType.GRASS));
                yield TileType.AIR;
            }
            case 'R' -> {
                initialCritters.add(new Critter(wx + 1, wy + 4, Critter.Variant.HOPPER, ElementType.FIRE));
                yield TileType.AIR;
            }
            case 'N' -> {
                initialCritters.add(new Critter(wx + 1, wy + 4, Critter.Variant.HOPPER, ElementType.WATER));
                yield TileType.AIR;
            }
            // Elemental Winged Beetles
            case 'W' -> {
                initialCritters.add(new Critter(wx + 1, wy + 2, Critter.Variant.FLYER, ElementType.FIRE));
                yield TileType.AIR;
            }
            case 'E' -> {
                initialCritters.add(new Critter(wx + 1, wy + 2, Critter.Variant.FLYER, ElementType.GRASS));
                yield TileType.AIR;
            }
            case 'Q' -> {
                initialCritters.add(new Critter(wx + 1, wy + 2, Critter.Variant.FLYER, ElementType.WATER));
                yield TileType.AIR;
            }
            // Water Spiders (Water element)
            case 'U' -> {
                initialCritters.add(new Critter(wx + 1, wy + 4, Critter.Variant.WATER_STRIDER, ElementType.WATER));
                yield TileType.AIR;
            }
            case 'L' -> {
                initialLightPoles.add(new LightPole(wx, wy, Critter.Variant.HOPPER));
                yield TileType.AIR;
            }
            case 'Y' -> {
                initialLightPoles.add(new LightPole(wx, wy, Critter.Variant.FLYER));
                yield TileType.AIR;
            }
            case 'Z' -> {
                initialLightPoles.add(new LightPole(wx, wy, Critter.Variant.WATER_STRIDER));
                yield TileType.AIR;
            }
            case '1' -> {
                initialLightPoles.add(new LightPole(wx, wy, Critter.Variant.HOPPER));
                yield TileType.BUSH;
            }
            case '2' -> {
                initialLightPoles.add(new LightPole(wx, wy, Critter.Variant.FLYER));
                yield TileType.ICE;
            }
            case '3' -> {
                initialLightPoles.add(new LightPole(wx, wy, Critter.Variant.HOPPER));
                yield TileType.STONE;
            }
            case '4' -> {
                initialLightPoles.add(new LightPole(wx, wy, Critter.Variant.WATER_STRIDER));
                yield TileType.ICE;
            }
            case '<' -> {
                double startX = wx - (MovingPlatform.DEFAULT_WIDTH - TILE_SIZE) * 0.5;
                double minX = Math.max(0, startX - 32.0);
                double maxX = Math.min(cols * TILE_SIZE - MovingPlatform.DEFAULT_WIDTH, startX + 32.0);
                initialMovingPlatforms.add(new MovingPlatform(startX, wy, minX, maxX, 34.0, -1));
                yield TileType.AIR;
            }
            case '>' -> {
                double startX = wx - (MovingPlatform.DEFAULT_WIDTH - TILE_SIZE) * 0.5;
                double minX = Math.max(0, startX - 32.0);
                double maxX = Math.min(cols * TILE_SIZE - MovingPlatform.DEFAULT_WIDTH, startX + 32.0);
                initialMovingPlatforms.add(new MovingPlatform(startX, wy, minX, maxX, 34.0, 1));
                yield TileType.AIR;
            }
            case 'M' -> {
                double startX = wx - (MovingPlatform.DEFAULT_WIDTH - TILE_SIZE) * 0.5;
                double minX = Math.max(0, startX - 48.0);
                double maxX = Math.min(cols * TILE_SIZE - MovingPlatform.DEFAULT_WIDTH, startX + 48.0);
                initialMovingPlatforms.add(new MovingPlatform(startX, wy, minX, maxX, 42.0, 1));
                yield TileType.AIR;
            }
            case '%' -> {
                initialSeesaws.add(new SeesawPlatform(c, r));
                yield TileType.AIR;
            }
            case 'O' -> {
                initialIceBoulders.add(new int[]{c, r});
                yield TileType.AIR;
            }
            case '!' -> {
                initialSwitches.add(new PuzzleSwitch(c, r, PuzzleSwitch.Kind.FIRE_BRAZIER, 0));
                yield TileType.AIR;
            }
            case '$' -> {
                initialSwitches.add(new PuzzleSwitch(c, r, PuzzleSwitch.Kind.CRYO_CRYSTAL, 0));
                yield TileType.AIR;
            }
            case '^' -> {
                initialSwitches.add(new PuzzleSwitch(c, r, PuzzleSwitch.Kind.SPROUT_PEDESTAL, 0));
                yield TileType.AIR;
            }
            case '@' -> {
                initialSwitches.add(new PuzzleSwitch(c, r, PuzzleSwitch.Kind.STEAM_BOILER, 0));
                yield TileType.AIR;
            }
            case '_' -> {
                initialSwitches.add(new PuzzleSwitch(c, r, PuzzleSwitch.Kind.PRESSURE_PLATE, 0));
                yield TileType.AIR;
            }
            case '|' -> {
                parsedGateTiles.add(new int[]{c, r});
                yield TileType.AIR;
            }
            case 'C' -> {
                bossSpawnCol = c;
                bossSpawnRow = r;
                yield TileType.AIR;
            }
            case 'G' -> {
                goalBounds = new Rectangle2D.Double(wx, wy - TILE_SIZE, 32, 32);
                yield TileType.AIR;
            }
            default -> TileType.AIR;
        };
    }

    /**
     * Applies an elemental projectile hit to tile (col, row), returning the resulting scenery reaction
     * and the exact affected tile coordinates (e.g., the newly sprouted top tile when growing a bush).
     */
    public ReactionOutcome reactToElementWithTarget(int col, int row, ElementType element) {
        if (col < 0 || col >= cols || row < 0 || row >= rows || element == null) {
            return ReactionOutcome.NONE;
        }
        TileType current = grid[row][col];

        if (element == ElementType.FIRE) {
            if (current == TileType.BUSH) {
                grid[row][col] = TileType.BURNING_BUSH;
                burnTimers.put(pack(col, row), 1.65);
                return new ReactionOutcome(Reaction.BUSH_IGNITED, col, row);
            }
            if (current == TileType.VINED_STONE || current == TileType.VINED_OBSIDIAN) {
                grid[row][col] = TileType.AIR;
                return new ReactionOutcome(Reaction.VINED_BLOCK_DESTROYED, col, row);
            }
            if (current == TileType.ICE) {
                if (hasSideWater(col, row)) {
                    grid[row][col] = TileType.WATER;
                    return new ReactionOutcome(Reaction.ICE_MELTED, col, row);
                }
                grid[row][col] = TileType.AIR;
                return new ReactionOutcome(Reaction.ICE_EVAPORATED, col, row);
            }
        } else if (element == ElementType.GRASS) {
            if (current == TileType.BUSH) {
                // Find the top and bottom of this bush stack so shooting any part grows it 1 block taller!
                int topRow = row;
                while (topRow > 0 && grid[topRow - 1][col] == TileType.BUSH) {
                    topRow--;
                }
                int bottomRow = row;
                while (bottomRow + 1 < rows && grid[bottomRow + 1][col] == TileType.BUSH) {
                    bottomRow++;
                }
                int stackHeight = bottomRow - topRow + 1;
                int growRow = topRow - 1;
                if (stackHeight < MAX_BUSH_STACK_HEIGHT && growRow >= 1
                        && (grid[growRow][col] == TileType.AIR || grid[growRow][col].isWind())) {
                    grid[growRow][col] = TileType.BUSH;
                    return new ReactionOutcome(Reaction.BUSH_GROWN, col, growRow);
                }
                return ReactionOutcome.NONE;
            }
            if (current == TileType.STONE) {
                grid[row][col] = TileType.VINED_STONE;
                return new ReactionOutcome(Reaction.BLOCK_VINED, col, row);
            }
            if (current == TileType.OBSIDIAN) {
                grid[row][col] = TileType.VINED_OBSIDIAN;
                return new ReactionOutcome(Reaction.BLOCK_VINED, col, row);
            }
        } else if (element == ElementType.WATER) {
            if (current == TileType.FIRE_HAZARD) {
                grid[row][col] = TileType.AIR;
                return new ReactionOutcome(Reaction.FIRE_EXTINGUISHED, col, row);
            }
            if (current == TileType.BURNING_BUSH) {
                grid[row][col] = TileType.BUSH;
                burnTimers.remove(pack(col, row));
                return new ReactionOutcome(Reaction.FIRE_EXTINGUISHED, col, row);
            }
            if (current == TileType.MAGMA) {
                grid[row][col] = TileType.OBSIDIAN;
                return new ReactionOutcome(Reaction.MAGMA_SOLIDIFIED, col, row);
            }
            if (current == TileType.WATER) {
                grid[row][col] = TileType.ICE;
                return new ReactionOutcome(Reaction.WATER_FROZEN, col, row);
            }
        }
        return ReactionOutcome.NONE;
    }

    /** Convenience overload returning just the {@link Reaction} enum. */
    public Reaction reactToElement(int col, int row, ElementType element) {
        return reactToElementWithTarget(col, row, element).reaction();
    }

    /**
     * Applies a Strider-Bot mounted Elemental Surface Trail transformation at tile (col, row):
     *  - WATER: WATER -> ICE, MAGMA -> OBSIDIAN
     *  - FIRE : ICE -> WATER (always turns ice into water as usual for smooth skating!),
     *           VINED_STONE/VINED_OBSIDIAN -> destroyed (AIR), BUSH -> burnt down (BURNING_BUSH -> AIR)
     *  - GRASS: STONE/OBSIDIAN -> VINED_STONE/VINED_OBSIDIAN
     */
    public ReactionOutcome applyStriderTrail(int col, int row, ElementType element) {
        if (col < 0 || col >= cols || row < 0 || row >= rows || element == null) {
            return ReactionOutcome.NONE;
        }
        TileType current = grid[row][col];

        if (element == ElementType.WATER) {
            if (current == TileType.WATER) {
                grid[row][col] = TileType.ICE;
                return new ReactionOutcome(Reaction.WATER_FROZEN, col, row);
            }
            if (current == TileType.MAGMA) {
                grid[row][col] = TileType.OBSIDIAN;
                return new ReactionOutcome(Reaction.MAGMA_SOLIDIFIED, col, row);
            }
            return ReactionOutcome.NONE;
        }

        if (element == ElementType.FIRE) {
            if (current == TileType.ICE) {
                grid[row][col] = TileType.WATER;
                return new ReactionOutcome(Reaction.ICE_MELTED, col, row);
            }
            if (current == TileType.VINED_STONE || current == TileType.VINED_OBSIDIAN) {
                grid[row][col] = TileType.AIR;
                return new ReactionOutcome(Reaction.VINED_BLOCK_DESTROYED, col, row);
            }
            if (current == TileType.BUSH) {
                grid[row][col] = TileType.BURNING_BUSH;
                burnTimers.put(pack(col, row), 1.35);
                return new ReactionOutcome(Reaction.BUSH_IGNITED, col, row);
            }
            return ReactionOutcome.NONE;
        }

        if (element == ElementType.GRASS) {
            if (current == TileType.STONE) {
                grid[row][col] = TileType.VINED_STONE;
                return new ReactionOutcome(Reaction.BLOCK_VINED, col, row);
            }
            if (current == TileType.OBSIDIAN) {
                grid[row][col] = TileType.VINED_OBSIDIAN;
                return new ReactionOutcome(Reaction.BLOCK_VINED, col, row);
            }
        }
        return ReactionOutcome.NONE;
    }

    /** Gently regrows a support bush if its cell is AIR or still burning (prevents seesaw puzzle soft-locks). */
    public boolean restoreBushIfAir(int col, int row) {
        if (col >= 0 && col < cols && row >= 0 && row < rows
                && (grid[row][col] == TileType.AIR || grid[row][col] == TileType.BURNING_BUSH)) {
            grid[row][col] = TileType.BUSH;
            long key = pack(col, row);
            burnTimers.remove(key);
            bushRegrowTimers.remove(key);
            return true;
        }
        return false;
    }

    /**
     * Resets both support bushes of a seesaw back to their original 1-block level form
     * (clearing any burn timers AND trimming any grown bush blocks above them).
     */
    public void resetSeesawSupports(int leftCol, int rightCol, int supportRow) {
        int[] colsToReset = {leftCol, rightCol};
        for (int c : colsToReset) {
            if (c < 0 || c >= cols || supportRow < 0 || supportRow >= rows) {
                continue;
            }
            grid[supportRow][c] = TileType.BUSH;
            long supportKey = pack(c, supportRow);
            burnTimers.remove(supportKey);
            bushRegrowTimers.remove(supportKey);
            // Clear any stacked bushes grown above the base support row
            for (int r = supportRow - 1; r >= 0; r--) {
                if (grid[r][c] == TileType.BUSH || grid[r][c] == TileType.BURNING_BUSH) {
                    grid[r][c] = TileType.AIR;
                    burnTimers.remove(pack(c, r));
                } else {
                    break;
                }
            }
        }
    }

    public TileType getTile(int col, int row) {
        if (col < 0 || col >= cols) {
            return TileType.STONE;
        }
        if (row < 0 || row >= rows) {
            return TileType.AIR;
        }
        return grid[row][col];
    }

    public void restoreIceTile(int col, int row) {
        if (col >= 0 && col < cols && row >= 0 && row < rows) {
            grid[row][col] = TileType.ICE;
        }
    }

    /** Freezes a water cell into solid ICE (used when a submerged Water Token floats up onto Ice!). */
    public boolean freezeWaterAt(int col, int row) {
        if (col >= 0 && col < cols && row >= 0 && row < rows && grid[row][col] == TileType.WATER) {
            grid[row][col] = TileType.ICE;
            return true;
        }
        return false;
    }

    /** Counts the maximum horizontal distance (in tiles, inclusive of origin) of contiguous vineable roof blocks. */
    public int countContiguousRoofSpan(int startCol, int roofRow) {
        if (roofRow < 0 || roofRow >= rows || startCol < 0 || startCol >= cols) {
            return 1;
        }
        int right = 0;
        while (startCol + right + 1 < cols && isSunflowerVineable(grid[roofRow][startCol + right + 1])) {
            right++;
        }
        int left = 0;
        while (startCol - left - 1 >= 0 && isSunflowerVineable(grid[roofRow][startCol - left - 1])) {
            left++;
        }
        return Math.max(1, Math.max(left, right) + 1);
    }

    private static boolean isSunflowerVineable(TileType t) {
        return t == TileType.IRON || t == TileType.VINED_IRON
            || t == TileType.STONE || t == TileType.VINED_STONE
            || t == TileType.OBSIDIAN || t == TileType.VINED_OBSIDIAN;
    }

    /**
     * Wraps the block at (col, row) in Sunflower vines just like a Frog Grass attack!
     * IRON -> VINED_IRON (stays indestructible), STONE -> VINED_STONE, OBSIDIAN -> VINED_OBSIDIAN.
     * Returns true if the block was newly wrapped.
     */
    public boolean spreadSunflowerVineTo(int col, int row) {
        if (col < 0 || col >= cols || row < 0 || row >= rows) {
            return false;
        }
        TileType current = grid[row][col];
        if (current == TileType.IRON) {
            grid[row][col] = TileType.VINED_IRON;
            return true;
        }
        if (current == TileType.STONE) {
            grid[row][col] = TileType.VINED_STONE;
            return true;
        }
        if (current == TileType.OBSIDIAN) {
            grid[row][col] = TileType.VINED_OBSIDIAN;
            return true;
        }
        return false;
    }

    /**
     * Sprouts Bush tiles directly covering & flanking an emerging Vapor Machine at (col, row),
     * hiding it behind bushes until the player burns them away! Flanking bushes only sprout
     * onto supported ground tiles clear of the Goal Cabin and closed Iron Gates.
     */
    public List<int[]> spawnBushesAround(int col, int row) {
        List<int[]> sprouted = new ArrayList<>();
        if (col >= 0 && col < cols && row >= 1 && row < rows
                && grid[row][col] == TileType.AIR && !isSolidAt(col, row)) {
            grid[row][col] = TileType.BUSH;
            sprouted.add(new int[]{col, row});
        }
        int[] flankCols = {col - 1, col + 1};
        for (int fc : flankCols) {
            if (fc < 0 || fc >= cols || row < 1 || row + 1 >= rows) {
                continue;
            }
            if (grid[row][fc] != TileType.AIR || isSolidAt(fc, row)) {
                continue;
            }
            TileType under = grid[row + 1][fc];
            if (under != TileType.GRASS && under != TileType.DIRT && under != TileType.STONE
                    && under != TileType.OBSIDIAN && under != TileType.MOSSY_LOG) {
                continue;
            }
            Rectangle2D.Double cellRect = new Rectangle2D.Double(fc * TILE_SIZE, row * TILE_SIZE, TILE_SIZE, TILE_SIZE);
            if (cellRect.intersects(goalBounds)) {
                continue;
            }
            grid[row][fc] = TileType.BUSH;
            sprouted.add(new int[]{fc, row});
            break; // One cozy flanking bush beside the covering bush!
        }
        return sprouted;
    }

    public boolean isSolidAt(int col, int row) {
        if (getTile(col, row).isSolid()) {
            return true;
        }
        for (PuzzleGate gate : puzzleGates) {
            if (gate.occupiesTile(col, row)) {
                return true;
            }
        }
        return false;
    }

    /** Iron Grates ('+') let hero elemental shots pass right through while staying solid to movement! */
    public boolean blocksProjectileAt(int col, int row) {
        if (getTile(col, row).blocksProjectiles()) {
            return true;
        }
        for (PuzzleGate gate : puzzleGates) {
            if (gate.occupiesTile(col, row)) {
                return true;
            }
        }
        return false;
    }

    public boolean isWindDownAt(int col, int row) {
        return getTile(col, Math.max(0, row)).isWindDown();
    }

    public boolean isWindLeftAt(int col, int row) {
        return getTile(col, Math.max(0, row)).isWindLeft();
    }

    public boolean isWindBackDownAt(int col, int row) {
        return getTile(col, Math.max(0, row)).isWindBackDown();
    }

    public boolean isSupportAt(int col, int row) {
        TileType type = getTile(col, row);
        return type.isSolid() || type.isOneWay();
    }

    public boolean isWaterAt(int col, int row) {
        return getTile(col, row).isWater();
    }

    public boolean isHazardAt(int col, int row) {
        return getTile(col, row).isHazard();
    }

    /**
     * Returns true iff tile (col, row) has a WATER block directly on its left or right side.
     * Melted/shattered Ice turns back into WATER only when side-adjacent to water; otherwise it becomes AIR.
     */
    public boolean hasSideWater(int col, int row) {
        return getTile(col - 1, row).isWater() || getTile(col + 1, row).isWater();
    }

    /**
     * Shatters a slam-breakable tile (STONE brick or frozen ICE block).
     * Returns the shattered {@link TileType}, or {@code null} if not breakable.
     */
    public TileType shatterBySlam(int col, int row) {
        if (col < 0 || col >= cols || row < 0 || row >= rows) {
            return null;
        }
        TileType current = grid[row][col];
        if (!current.isBreakableBySlam()) {
            return null;
        }
        if (current == TileType.ICE) {
            grid[row][col] = hasSideWater(col, row) ? TileType.WATER : TileType.AIR;
        } else {
            grid[row][col] = TileType.AIR;
        }
        return current;
    }

    public boolean isSupportAt(int col, int row, boolean canWalkOnWater) {
        TileType type = getTile(col, row);
        return type.isSolid() || type.isOneWay() || (canWalkOnWater && type.isWater());
    }

    /**
     * Returns true iff tile (col, row) rests directly on solid/one-way ground (not another bush or air)
     * and does NOT conceal an initial Light Pole (so burned ground bushes regrow after 10s without
     * re-burying uncovered Light Poles or auto-regrowing stacked upper bushes!).
     */
    private boolean canRegrowGroundBushAt(int col, int row) {
        if (col < 0 || col >= cols || row < 0 || row + 1 >= rows) {
            return false;
        }
        TileType below = grid[row + 1][col];
        boolean onGround = (below.isSolid() || below.isOneWay())
            && below != TileType.BUSH
            && below != TileType.BURNING_BUSH;
        if (!onGround) {
            return false;
        }
        for (LightPole pole : initialLightPoles) {
            int pc = (int) Math.floor(pole.getCenterX() / TILE_SIZE);
            int pr = (int) Math.floor(pole.getCenterY() / TILE_SIZE);
            if (pc == col && pr == row) {
                return false;
            }
        }
        return true;
    }

    /** Returns remaining regrow seconds (> 0) if a ground bush sprout is growing at (col, row), else 0. */
    public double getBushRegrowRemaining(int col, int row) {
        Double rem = bushRegrowTimers.get(pack(col, row));
        return rem != null ? rem : 0.0;
    }

    public void update(double dt) {
        update(dt, -9999.0, -9999.0, 0.0, 0.0);
    }

    public void update(double dt, double heroX, double heroY, double heroW, double heroH) {
        animTime += dt;

        // Burning bushes finish burning down into clear AIR after ~1.65s;
        // if the bush was touching the ground (not stacked above another bush), start a 10s sprout regrow!
        if (!burnTimers.isEmpty()) {
            Iterator<Map.Entry<Long, Double>> it = burnTimers.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<Long, Double> entry = it.next();
                double remaining = entry.getValue() - dt;
                if (remaining <= 0) {
                    long key = entry.getKey();
                    int c = (int) (key >> 32);
                    int r = (int) key;
                    if (r >= 0 && r < rows && c >= 0 && c < cols && grid[r][c] == TileType.BURNING_BUSH) {
                        grid[r][c] = TileType.AIR;
                        if (canRegrowGroundBushAt(c, r)) {
                            bushRegrowTimers.put(key, BUSH_REGROW_DURATION);
                        }
                    }
                    it.remove();
                } else {
                    entry.setValue(remaining);
                }
            }
        }

        // Ground-touching burned bushes sprout and regenerate into full BUSH blocks after 10 seconds!
        if (!bushRegrowTimers.isEmpty()) {
            Iterator<Map.Entry<Long, Double>> it = bushRegrowTimers.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<Long, Double> entry = it.next();
                long key = entry.getKey();
                int c = (int) (key >> 32);
                int r = (int) key;
                if (r < 0 || r >= rows || c < 0 || c >= cols || grid[r][c] != TileType.AIR || !canRegrowGroundBushAt(c, r)) {
                    it.remove();
                    continue;
                }
                double remaining = entry.getValue() - dt;
                if (remaining <= 0.0) {
                    // Hold at final budding stage if the hero is standing inside the cell so they never get stuck!
                    double tx = c * TILE_SIZE;
                    double ty = r * TILE_SIZE;
                    boolean heroOverlaps = heroW > 0 && heroH > 0
                        && heroX + heroW > tx + 1.0 && heroX < tx + TILE_SIZE - 1.0
                        && heroY + heroH > ty + 1.0 && heroY < ty + TILE_SIZE - 1.0;
                    if (heroOverlaps) {
                        entry.setValue(0.01);
                    } else {
                        grid[r][c] = TileType.BUSH;
                        recentRegrownBushes.add(new int[]{c, r});
                        it.remove();
                    }
                } else {
                    entry.setValue(remaining);
                }
            }
        }

        // Cellular water flooding: water reclaims empty originally-water spaces whenever
        // a WATER cell touches them (left/right/above), OR when all Ice blocks sealing a
        // surface water layer have been melted/destroyed! Dry underwater Ice tunnels stay
        // intact as long as Ice dams hold the surrounding water back!
        waterFloodTimer += dt;
        while (waterFloodTimer >= 0.075) {
            waterFloodTimer -= 0.075;
            stepWaterFlooding();
        }
    }

    /** Drains ground-bush cells that just finished regenerating so PlayingState can spawn leafy pop FX. */
    public List<int[]> pollRegrownBushes() {
        if (recentRegrownBushes.isEmpty()) {
            return List.of();
        }
        List<int[]> out = new ArrayList<>(recentRegrownBushes);
        recentRegrownBushes.clear();
        return out;
    }

    /** Drains cells newly flooded with WATER on recent ticks so PlayingState can spawn splash FX. */
    public List<int[]> pollFloodedCells() {
        if (recentFloodedCells.isEmpty()) {
            return List.of();
        }
        List<int[]> out = new ArrayList<>(recentFloodedCells);
        recentFloodedCells.clear();
        return out;
    }

    private void stepWaterFlooding() {
        List<int[]> toFlood = new ArrayList<>();

        // 1. Direct cellular inflow from left, right, or above into empty originally-water cells
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (grid[r][c] == TileType.AIR && originallyWater[r][c]) {
                    boolean inflow = getTile(c - 1, r).isWater()
                        || getTile(c + 1, r).isWater()
                        || getTile(c, r - 1).isWater();
                    if (inflow) {
                        toFlood.add(new int[]{c, r});
                    }
                }
            }
        }

        // 2. Full surface-layer re-flood: if an entire contiguous originally-water surface span
        //    has ZERO Ice blocks left holding it back (all melted/destroyed!), flood that layer back!
        for (int r = 0; r < rows; r++) {
            int c = 0;
            while (c < cols) {
                if (!originallyWater[r][c]) {
                    c++;
                    continue;
                }
                int start = c;
                boolean hasIce = false;
                boolean hasAir = false;
                boolean isSurfaceSpan = false;
                while (c < cols && originallyWater[r][c]) {
                    if (grid[r][c] == TileType.ICE) hasIce = true;
                    if (grid[r][c] == TileType.AIR) hasAir = true;
                    if (r == 0 || !originallyWater[r - 1][c]) isSurfaceSpan = true;
                    c++;
                }
                if (isSurfaceSpan && !hasIce && hasAir) {
                    for (int x = start; x < c; x++) {
                        if (grid[r][x] == TileType.AIR) {
                            toFlood.add(new int[]{x, r});
                        }
                    }
                }
            }
        }

        for (int[] cell : toFlood) {
            int fc = cell[0];
            int fr = cell[1];
            if (grid[fr][fc] == TileType.AIR) {
                grid[fr][fc] = TileType.WATER;
                recentFloodedCells.add(cell);
            }
        }
    }

    public void render(Graphics2D g, SpriteBank sprites, int camX, int camY, int viewW, int viewH) {
        int startCol = Math.max(0, camX / TILE_SIZE - 1);
        int endCol = Math.min(cols - 1, (camX + viewW) / TILE_SIZE + 1);
        int startRow = Math.max(0, camY / TILE_SIZE - 1);
        int endRow = Math.min(rows - 1, (camY + viewH) / TILE_SIZE + 1);

        int cabinX = (int) Math.round(goalBounds.x) - camX;
        int cabinY = (int) Math.round(goalBounds.y) - camY;
        g.drawImage(sprites.cozyCabin.image(), cabinX, cabinY, null);

        boolean fastAnim = ((int) (animTime * 6.0) % 2) == 1;
        boolean slowAnim = ((int) (animTime * 3.0) % 2) == 1;

        for (int r = startRow; r <= endRow; r++) {
            for (int c = startCol; c <= endCol; c++) {
                TileType tile = grid[r][c];
                if (tile == TileType.AIR) {
                    continue;
                }
                PixelSprite sprite = switch (tile) {
                    case GRASS -> sprites.tileGrass;
                    case DIRT -> sprites.tileDirt;
                    case STONE -> sprites.tileStone;
                    case VINED_STONE -> sprites.tileVinedStone;
                    case MOSSY_LOG -> sprites.tileMossyLog;
                    case WATER -> {
                        boolean surface = !getTile(c, r - 1).isWater();
                        yield !surface ? sprites.tileWaterDeep
                            : (slowAnim ? sprites.tileWaterTop1 : sprites.tileWaterTop0);
                    }
                    case ICE -> sprites.tileIce;
                    case BUSH -> sprites.tileBush;
                    case BURNING_BUSH -> fastAnim ? sprites.tileBurningBush1 : sprites.tileBurningBush0;
                    case FIRE_HAZARD -> fastAnim ? sprites.tileFire1 : sprites.tileFire0;
                    case MAGMA -> slowAnim ? sprites.tileMagma1 : sprites.tileMagma0;
                    case OBSIDIAN -> sprites.tileObsidian;
                    case VINED_OBSIDIAN -> sprites.tileVinedObsidian;
                    case IRON -> sprites.tileIron;
                    case VINED_IRON -> sprites.tileVinedIron;
                    case IRON_GRATE -> sprites.tileIronGrate;
                    case WATERFALL, CAVE_BG, WIND_DOWN, WIND_LEFT, WIND_BACK_DOWN, AIR -> null;
                };
                if (sprite != null) {
                    g.drawImage(sprite.image(), c * TILE_SIZE - camX, r * TILE_SIZE - camY, null);
                } else if (tile == TileType.CAVE_BG) {
                    renderCaveBackdropTile(g, c, r, c * TILE_SIZE - camX, r * TILE_SIZE - camY);
                }
            }
        }

        // Render little growing sprouts where ground bushes are regenerating over 10 seconds!
        if (!bushRegrowTimers.isEmpty()) {
            for (Map.Entry<Long, Double> entry : bushRegrowTimers.entrySet()) {
                long key = entry.getKey();
                int c = (int) (key >> 32);
                int r = (int) key;
                if (c < startCol || c > endCol || r < startRow || r > endRow) {
                    continue;
                }
                double progress = 1.0 - Math.max(0.0, Math.min(1.0, entry.getValue() / BUSH_REGROW_DURATION));
                PixelSprite sprout = (progress < 0.25) ? sprites.tileBushSprout0
                    : (progress < 0.50) ? sprites.tileBushSprout1
                    : (progress < 0.75) ? sprites.tileBushSprout2
                    : sprites.tileBushSprout3;
                int sx = c * TILE_SIZE - camX;
                int sy = r * TILE_SIZE - camY;
                g.drawImage(sprout.image(), sx, sy, null);
            }
        }

        // Seamless organic curvy air-current streamlines (zero boxy tiles!)
        renderWindZones(g, camX, camY, viewW, viewH);
    }

    /** Renders a cozy shadowed rocky sea-cavern back wall behind hidden waterfall tunnels. */
    private void renderCaveBackdropTile(Graphics2D g, int col, int row, int sx, int sy) {
        g.setColor(new Color(28, 36, 52, 232));
        g.fillRect(sx, sy, TILE_SIZE, TILE_SIZE);
        // Subtle pixel-art stone brick texture inside the cavern
        g.setColor(new Color(42, 54, 74, 210));
        int off = (row % 2 == 0) ? 0 : 4;
        g.fillRect(sx + ((1 + off) % 12), sy + 2, 6, 5);
        g.fillRect(sx + ((9 + off) % 12), sy + 9, 6, 5);
        g.setColor(new Color(20, 26, 40, 215));
        g.fillRect(sx, sy + 7, TILE_SIZE, 1);
        g.fillRect(sx, sy + 15, TILE_SIZE, 1);
        // Soft ceiling shadow directly under the cave roof
        if (getTile(col, row - 1).isSolid()) {
            g.setColor(new Color(14, 18, 30, 165));
            g.fillRect(sx, sy, TILE_SIZE, 3);
        }
        // Subtle damp mossy stalactite accent every few columns
        if ((col + row) % 3 == 0 && getTile(col, row - 1).isSolid()) {
            g.setColor(new Color(46, 120, 88, 175));
            g.fillRect(sx + 5, sy, 3, 2);
            g.fillRect(sx + 6, sy + 2, 1, 2);
        }
    }

    /**
     * Foreground pass rendered in front of entities & the hero:
     *  1. Conceals hidden waterfall tunnels behind a natural rocky cliff facade until the hero
     *     reaches the last tile under the waterfall. Once discovered:
     *       - WITH a tamed Wing-Bot (Fly-Beetle, glows in the dark): reveals a 4-tile radius around the hero!
     *       - WITHOUT a tamed Wing-Bot: illuminates ONLY the entrance of the cave!
     *  2. Renders shimmering Waterfall curtains ('&') in front of the entrance and hero!
     */
    public void renderForeground(
        Graphics2D g,
        SpriteBank sprites,
        int camX,
        int camY,
        int viewW,
        int viewH,
        double heroCenterX,
        double heroCenterY,
        boolean hasTamedFlyer
    ) {
        int startCol = Math.max(0, camX / TILE_SIZE - 1);
        int endCol = Math.min(cols - 1, (camX + viewW) / TILE_SIZE + 1);
        int startRow = Math.max(0, camY / TILE_SIZE - 1);
        int endRow = Math.min(rows - 1, (camY + viewH) / TILE_SIZE + 1);

        if (hasHiddenCave) {
            renderHiddenCaveMask(
                g, sprites, startCol, endCol, startRow, endRow, camX, camY,
                heroCenterX, heroCenterY, hasTamedFlyer
            );
        }

        for (int r = startRow; r <= endRow; r++) {
            for (int c = startCol; c <= endCol; c++) {
                if (grid[r][c] == TileType.WATERFALL) {
                    renderWaterfallTile(g, c, r, c * TILE_SIZE - camX, r * TILE_SIZE - camY);
                }
            }
        }
    }

    private void renderHiddenCaveMask(
        Graphics2D g,
        SpriteBank sprites,
        int startCol,
        int endCol,
        int startRow,
        int endRow,
        int camX,
        int camY,
        double heroCenterX,
        double heroCenterY,
        boolean hasTamedFlyer
    ) {
        boolean revealed = isHeroAtOrInsideHiddenCave(heroCenterX, heroCenterY);
        if (!revealed) {
            // Outside the waterfall: render solid-looking natural dirt cliff facade so the tunnel is completely hidden!
            for (int r = startRow; r <= endRow; r++) {
                for (int c = startCol; c <= endCol; c++) {
                    if (hiddenCaveArea[r][c]) {
                        g.drawImage(sprites.tileDirt.image(), c * TILE_SIZE - camX, r * TILE_SIZE - camY, null);
                    }
                }
            }
            return;
        }

        // Dynamic 4-tile (64px) visibility radius around the hero ONLY when a tamed Wing-Bot (Fly-Beetle)
        // is in your squad to glow in the dark! Otherwise, ONLY the cave entrance mouth is illuminated!
        double lightX;
        double lightY;
        double radiusPx;
        double innerFadeR;
        double innerMidR;
        if (hasTamedFlyer) {
            lightX = heroCenterX - camX;
            lightY = heroCenterY - camY;
            radiusPx = 4.0 * TILE_SIZE;
            innerFadeR = 3.25 * TILE_SIZE;
            innerMidR = 2.65 * TILE_SIZE;
        } else {
            lightX = (hasCaveEntrance ? caveEntranceX : heroCenterX) - camX;
            lightY = (hasCaveEntrance ? caveEntranceY : heroCenterY) - camY;
            radiusPx = 2.75 * TILE_SIZE;
            innerFadeR = 2.10 * TILE_SIZE;
            innerMidR = 1.55 * TILE_SIZE;
        }

        java.awt.geom.Area caveRegion = new java.awt.geom.Area();
        for (int r = startRow; r <= endRow; r++) {
            for (int c = startCol; c <= endCol; c++) {
                if (hiddenCaveArea[r][c]) {
                    caveRegion.add(new java.awt.geom.Area(
                        new Rectangle2D.Double(c * TILE_SIZE - camX, r * TILE_SIZE - camY, TILE_SIZE, TILE_SIZE)
                    ));
                }
            }
        }
        if (caveRegion.isEmpty()) {
            return;
        }

        java.awt.Shape prevClip = g.getClip();

        // 1. Everything inside the tunnel BEYOND the active light circle stays seamlessly hidden as solid earth cliff!
        java.awt.geom.Area outerDark = (java.awt.geom.Area) caveRegion.clone();
        outerDark.subtract(new java.awt.geom.Area(
            new java.awt.geom.Ellipse2D.Double(lightX - radiusPx, lightY - radiusPx, radiusPx * 2.0, radiusPx * 2.0)
        ));
        g.setClip(outerDark);
        for (int r = startRow; r <= endRow; r++) {
            for (int c = startCol; c <= endCol; c++) {
                if (hiddenCaveArea[r][c]) {
                    g.drawImage(sprites.tileDirt.image(), c * TILE_SIZE - camX, r * TILE_SIZE - camY, null);
                }
            }
        }

        // 2. Soft stepped dark vignette ring right inside the light edge for cozy cavern atmosphere!
        java.awt.geom.Area softRing = (java.awt.geom.Area) caveRegion.clone();
        softRing.intersect(new java.awt.geom.Area(
            new java.awt.geom.Ellipse2D.Double(lightX - radiusPx, lightY - radiusPx, radiusPx * 2.0, radiusPx * 2.0)
        ));
        softRing.subtract(new java.awt.geom.Area(
            new java.awt.geom.Ellipse2D.Double(lightX - innerFadeR, lightY - innerFadeR, innerFadeR * 2.0, innerFadeR * 2.0)
        ));
        g.setClip(prevClip);
        g.setColor(new Color(14, 18, 30, 138));
        g.fill(softRing);

        java.awt.geom.Area innerRing = (java.awt.geom.Area) caveRegion.clone();
        innerRing.intersect(new java.awt.geom.Area(
            new java.awt.geom.Ellipse2D.Double(lightX - innerFadeR, lightY - innerFadeR, innerFadeR * 2.0, innerFadeR * 2.0)
        ));
        innerRing.subtract(new java.awt.geom.Area(
            new java.awt.geom.Ellipse2D.Double(lightX - innerMidR, lightY - innerMidR, innerMidR * 2.0, innerMidR * 2.0)
        ));
        g.setColor(new Color(14, 18, 30, 64));
        g.fill(innerRing);

        // 3. Subtle warm bioluminescent Wing-Bot lantern glow inside the lit circle when tamed Wing-Bot is active!
        if (hasTamedFlyer) {
            java.awt.geom.Area litCore = (java.awt.geom.Area) caveRegion.clone();
            litCore.intersect(new java.awt.geom.Area(
                new java.awt.geom.Ellipse2D.Double(lightX - innerMidR, lightY - innerMidR, innerMidR * 2.0, innerMidR * 2.0)
            ));
            int warmAlpha = 18 + (int) Math.round(Math.sin(animTime * 4.5) * 6.0);
            g.setColor(new Color(255, 240, 150, warmAlpha));
            g.fill(litCore);
        }
    }

    private void renderWaterfallTile(Graphics2D g, int col, int row, int sx, int sy) {
        boolean isTopLip = getTile(col, row - 1) != TileType.WATERFALL;
        boolean hitsSurfaceBelow = getTile(col, row + 1) != TileType.WATERFALL;

        // Translucent cerulean falling water curtain (hides the cave mouth while letting glints peek through!)
        g.setColor(new Color(28, 178, 224, 168));
        g.fillRect(sx, sy, TILE_SIZE, TILE_SIZE);

        // Deeper aqua side edges for volume
        if (getTile(col - 1, row) != TileType.WATERFALL) {
            g.setColor(new Color(18, 128, 184, 185));
            g.fillRect(sx, sy, 2, TILE_SIZE);
        }
        if (getTile(col + 1, row) != TileType.WATERFALL) {
            g.setColor(new Color(18, 128, 184, 185));
            g.fillRect(sx + TILE_SIZE - 2, sy, 2, TILE_SIZE);
        }

        // Animated cascading foam ribbons streaming downward continuously across tiles
        int scrollFast = (int) ((animTime * 54.0 + col * 7) % TILE_SIZE);
        int scrollSlow = (int) ((animTime * 36.0 + col * 11) % TILE_SIZE);
        g.setColor(new Color(158, 245, 255, 190));
        int[] xs = {2, 6, 10, 13};
        for (int i = 0; i < xs.length; i++) {
            int offset = (i % 2 == 0) ? scrollFast : scrollSlow;
            int y1 = (offset + i * 5) % TILE_SIZE;
            int h1 = Math.min(6, TILE_SIZE - y1);
            g.fillRect(sx + xs[i], sy + y1, (i == 1 ? 2 : 1), h1);
            if (y1 + 6 > TILE_SIZE) {
                g.fillRect(sx + xs[i], sy, (i == 1 ? 2 : 1), (y1 + 6) - TILE_SIZE);
            }
        }
        // Bright white sunlit spray glints
        g.setColor(new Color(255, 255, 255, 205));
        int g1 = (scrollFast + 3) % TILE_SIZE;
        int g2 = (scrollSlow + 9) % TILE_SIZE;
        g.fillRect(sx + 5, sy + g1, 2, Math.min(3, TILE_SIZE - g1));
        g.fillRect(sx + 11, sy + g2, 1, Math.min(3, TILE_SIZE - g2));

        // Foamy curved spill crest at top of waterfall
        if (isTopLip) {
            g.setColor(new Color(195, 250, 255, 225));
            g.fillRect(sx, sy, TILE_SIZE, 2);
            g.setColor(new Color(255, 255, 255, 235));
            int crestShift = ((int) (animTime * 6.0) % 2) * 2;
            g.fillRect(sx + 2 + crestShift, sy, 4, 2);
            g.fillRect(sx + 10 - crestShift, sy, 4, 1);
        }

        // Bubbling white splash mist at bottom where the waterfall crashes into the ocean / ice!
        if (hitsSurfaceBelow) {
            int bob = ((int) (animTime * 8.0 + col) % 2 == 0) ? 0 : 1;
            g.setColor(new Color(190, 248, 255, 210));
            g.fillRect(sx - 1, sy + TILE_SIZE - 4 - bob, TILE_SIZE + 2, 4 + bob);
            g.setColor(new Color(255, 255, 255, 235));
            g.fillRect(sx + 1, sy + TILE_SIZE - 3 - bob, 5, 2);
            g.fillRect(sx + 8, sy + TILE_SIZE - 4 + bob, 6, 3);
        }
    }

    public LevelData getLevelData() { return levelData; }
    public int getCols() { return cols; }
    public int getRows() { return rows; }
    public int getWidthPx() { return cols * TILE_SIZE; }
    public int getHeightPx() { return rows * TILE_SIZE; }
    public Point2D.Double getSpawnPoint() { return new Point2D.Double(spawnPoint.x, spawnPoint.y); }
    public Rectangle2D.Double getGoalBounds() { return goalBounds; }

    public List<Collectible> createCollectibles() {
        List<Collectible> copy = new ArrayList<>(initialCollectibles.size());
        for (Collectible c : initialCollectibles) copy.add(c.copy());
        return copy;
    }

    public List<Critter> createCritters() {
        List<Critter> copy = new ArrayList<>(initialCritters.size());
        for (Critter b : initialCritters) copy.add(b.copy());
        return copy;
    }

    public List<LightPole> createLightPoles() {
        List<LightPole> copy = new ArrayList<>(initialLightPoles.size());
        for (LightPole pole : initialLightPoles) copy.add(pole.copy());
        return copy;
    }

    public List<MovingPlatform> createMovingPlatforms() {
        List<MovingPlatform> copy = new ArrayList<>(initialMovingPlatforms.size());
        for (MovingPlatform mp : initialMovingPlatforms) copy.add(mp.copy());
        return copy;
    }

    public List<SeesawPlatform> createSeesaws() {
        List<SeesawPlatform> copy = new ArrayList<>(initialSeesaws.size());
        for (SeesawPlatform sp : initialSeesaws) copy.add(sp.copy());
        return copy;
    }

    /**
     * Renders every air-current region as delicate, borderless, curvy flowing wind streamlines
     * (fine 1px pixel ribbons with smooth S-waves and subtle wind-curl tips — zero boxy tiles!).
     */
    private void renderWindZones(Graphics2D g, int camX, int camY, int viewW, int viewH) {
        if (windZones.isEmpty()) {
            return;
        }
        java.awt.Shape prevClip = g.getClip();
        for (WindZone z : windZones) {
            int wx0 = z.minCol() * TILE_SIZE;
            int wx1 = (z.maxCol() + 1) * TILE_SIZE;
            int wy0 = z.minRow() * TILE_SIZE;
            int wy1 = (z.maxRow() + 1) * TILE_SIZE;
            if (wx1 < camX - 8 || wx0 > camX + viewW + 8 || wy1 < camY - 8 || wy0 > camY + viewH + 8) {
                continue;
            }
            int sx0 = wx0 - camX;
            int sy0 = wy0 - camY;
            int zw = wx1 - wx0;
            int zh = wy1 - wy0;

            g.clipRect(sx0 - 2, sy0, zw + 4, zh + 2);
            switch (z.type()) {
                case WIND_DOWN -> renderCurvyDownWind(g, sx0, sy0, zw, zh, z.minCol());
                case WIND_LEFT -> renderCurvyLeftWind(g, sx0, sy0, zw, zh, z.minRow());
                case WIND_BACK_DOWN -> renderCurvyBackDownWind(g, sx0, sy0, zw, zh, z.minCol());
                default -> {}
            }
            g.setClip(prevClip);
        }
    }

    private void renderCurvyDownWind(Graphics2D g, int sx0, int sy0, int zw, int zh, int seed) {
        int spacing = 14;
        int streams = Math.max(3, zw / spacing);
        double stepX = zw / (double) streams;
        int perStream = Math.max(2, zh / 56 + 1);
        double cycle = zh + 46.0;

        for (int i = 0; i < streams; i++) {
            double baseX = sx0 + (i + 0.5) * stepX;
            double speed = 58.0 + ((i * 19 + seed * 7) % 26);
            double waveAmp = 4.2 + ((i * 11) % 3) * 1.1;
            double phase = i * 1.7 + seed * 0.9;
            int ribLen = 30 + ((i * 13) % 16);

            for (int k = 0; k < perStream; k++) {
                double headOffset = (animTime * speed + k * (cycle / perStream) + i * 23.0) % cycle;
                double headY = sy0 - 10.0 + headOffset;
                double tailY = headY - ribLen;

                int prevX = Integer.MIN_VALUE;
                int prevY = Integer.MIN_VALUE;
                int steps = 7;
                for (int s = 0; s <= steps; s++) {
                    double t = s / (double) steps; // 0 = tail, 1 = leading head
                    double py = tailY + t * ribLen;
                    double sway = Math.sin(py * 0.085 + phase + animTime * 1.4) * waveAmp
                        + Math.cos(py * 0.038 - animTime * 2.1 + phase) * 1.6;
                    int px = (int) Math.round(baseX + sway);
                    int ipy = (int) Math.round(py);

                    if (prevX != Integer.MIN_VALUE) {
                        g.setColor(windRibbonColor(t));
                        g.drawLine(prevX, prevY, px, ipy);
                    }
                    prevX = px;
                    prevY = ipy;
                }

                // Delicate wind-curl swirl at the leading tip of alternating gusts
                if ((i + k) % 2 == 0 && prevX != Integer.MIN_VALUE) {
                    int curlDir = (i % 2 == 0) ? 1 : -1;
                    g.setColor(WIND_CURL_OUTER);
                    g.drawLine(prevX, prevY, prevX + curlDir * 3, prevY + 1);
                    g.drawLine(prevX + curlDir * 3, prevY + 1, prevX + curlDir * 4, prevY - 1);
                    g.setColor(WIND_CURL_INNER);
                    g.drawLine(prevX + curlDir * 4, prevY - 1, prevX + curlDir * 2, prevY - 3);
                }
            }
        }
    }

    private void renderCurvyLeftWind(Graphics2D g, int sx0, int sy0, int zw, int zh, int seed) {
        int spacing = 13;
        int streams = Math.max(3, zh / spacing);
        double stepY = zh / (double) streams;
        int perStream = Math.max(2, zw / 56 + 1);
        double cycle = zw + 50.0;

        for (int i = 0; i < streams; i++) {
            double baseY = sy0 + (i + 0.5) * stepY;
            double speed = 68.0 + ((i * 17 + seed * 5) % 28);
            double waveAmp = 3.8 + ((i * 7) % 3) * 1.1;
            double phase = i * 1.9 + seed * 0.8;
            int ribLen = 34 + ((i * 11) % 18);

            for (int k = 0; k < perStream; k++) {
                double headOffset = (animTime * speed + k * (cycle / perStream) + i * 29.0) % cycle;
                double headX = sx0 + zw + 12.0 - headOffset;
                double tailX = headX + ribLen;

                int prevX = Integer.MIN_VALUE;
                int prevY = Integer.MIN_VALUE;
                int steps = 7;
                for (int s = 0; s <= steps; s++) {
                    double t = s / (double) steps; // 0 = tail (right), 1 = leading head (left)
                    double px = tailX - t * ribLen;
                    double sway = Math.sin(px * 0.08 + phase + animTime * 1.6) * waveAmp
                        + Math.cos(px * 0.035 + animTime * 2.2 + phase) * 1.5;
                    int ipx = (int) Math.round(px);
                    int py = (int) Math.round(baseY + sway);

                    if (prevX != Integer.MIN_VALUE) {
                        g.setColor(windRibbonColor(t));
                        g.drawLine(prevX, prevY, ipx, py);
                    }
                    prevX = ipx;
                    prevY = py;
                }

                // Graceful curled wind-tip swirling up or down at the leading edge
                if ((i + k) % 2 == 0 && prevX != Integer.MIN_VALUE) {
                    int curlDir = (i % 2 == 0) ? -1 : 1;
                    g.setColor(WIND_CURL_OUTER);
                    g.drawLine(prevX, prevY, prevX - 2, prevY + curlDir * 3);
                    g.drawLine(prevX - 2, prevY + curlDir * 3, prevX + 1, prevY + curlDir * 4);
                    g.setColor(WIND_CURL_INNER);
                    g.drawLine(prevX + 1, prevY + curlDir * 4, prevX + 3, prevY + curlDir * 2);
                }
            }
        }
    }

    private void renderCurvyBackDownWind(Graphics2D g, int sx0, int sy0, int zw, int zh, int seed) {
        // Diagonal curving gusts sweeping down-and-left along the hillside!
        int spacing = 16;
        int diagSpan = zw + zh;
        int streams = Math.max(4, diagSpan / spacing);
        double dx = -0.71;
        double dy = 0.70;
        double pxPerp = -dy;
        double pyPerp = dx;
        double pathLen = Math.hypot(zw, zh) + 42.0;

        for (int i = 0; i < streams; i++) {
            double anchor = (i + 0.5) * (diagSpan / (double) streams);
            double originX = sx0 + Math.min(zw, anchor);
            double originY = sy0 + Math.max(0.0, anchor - zw);
            double speed = 64.0 + ((i * 13 + seed * 5) % 24);
            double waveAmp = 4.0 + (i % 3) * 1.0;
            double phase = i * 1.5 + seed * 0.7;
            int ribLen = 32 + ((i * 9) % 14);
            int perStream = Math.max(2, (int) (pathLen / 68.0));

            for (int k = 0; k < perStream; k++) {
                double headU = (animTime * speed + k * (pathLen / perStream) + i * 21.0) % pathLen;
                double tailU = headU - ribLen;

                int prevX = Integer.MIN_VALUE;
                int prevY = Integer.MIN_VALUE;
                int steps = 7;
                for (int s = 0; s <= steps; s++) {
                    double t = s / (double) steps;
                    double u = tailU + t * ribLen;
                    double sway = Math.sin(u * 0.09 + phase + animTime * 1.5) * waveAmp
                        + Math.cos(u * 0.04 - animTime * 2.0 + phase) * 1.4;
                    int x = (int) Math.round(originX + dx * u + pxPerp * sway);
                    int y = (int) Math.round(originY + dy * u + pyPerp * sway);

                    if (prevX != Integer.MIN_VALUE) {
                        g.setColor(windRibbonColor(t));
                        g.drawLine(prevX, prevY, x, y);
                    }
                    prevX = x;
                    prevY = y;
                }

                if ((i + k) % 2 == 0 && prevX != Integer.MIN_VALUE) {
                    g.setColor(WIND_CURL_OUTER);
                    g.drawLine(prevX, prevY, prevX - 3, prevY + 1);
                    g.drawLine(prevX - 3, prevY + 1, prevX - 4, prevY - 2);
                }
            }
        }
    }

    private static Color windRibbonColor(double t) {
        int idx = Math.max(0, Math.min(WIND_COLORS.length - 1, (int) Math.round(t * (WIND_COLORS.length - 1))));
        return WIND_COLORS[idx];
    }

    public List<RollingBoulder> createBoulders(List<SeesawPlatform> seesaws) {
        List<RollingBoulder> list = new ArrayList<>(seesaws.size() + initialIceBoulders.size());
        for (SeesawPlatform sp : seesaws) list.add(new RollingBoulder(sp));
        for (int[] ib : initialIceBoulders) list.add(new RollingBoulder(ib[0], ib[1]));
        return list;
    }

    public List<PuzzleSwitch> createSwitches() {
        List<PuzzleSwitch> list = new ArrayList<>(initialSwitches.size());
        for (PuzzleSwitch sw : initialSwitches) list.add(sw.copy());
        return list;
    }

    public List<PuzzleGate> getPuzzleGates() {
        return puzzleGates;
    }

    public ClockworkQueen createBoss() {
        if (bossSpawnCol < 0 || bossSpawnRow < 0) {
            return null;
        }
        double arenaMaxX = (cols - 1) * TILE_SIZE;
        for (PuzzleGate gate : puzzleGates) {
            if (gate.getGateCol() > bossSpawnCol) {
                arenaMaxX = Math.min(arenaMaxX, gate.getGateCol() * TILE_SIZE);
            }
        }
        double arenaMinX = Math.max(0, (bossSpawnCol - 12) * TILE_SIZE);
        int floorRow = rows - 2;
        for (int r = bossSpawnRow; r < rows; r++) {
            if (grid[r][bossSpawnCol].isSolid()) {
                floorRow = r;
                break;
            }
        }
        return new ClockworkQueen(
            bossSpawnCol * TILE_SIZE,
            bossSpawnRow * TILE_SIZE,
            arenaMinX,
            arenaMaxX,
            floorRow * TILE_SIZE
        );
    }

    private static long pack(int col, int row) {
        return (((long) col) << 32) | (row & 0xFFFFFFFFL);
    }
}
