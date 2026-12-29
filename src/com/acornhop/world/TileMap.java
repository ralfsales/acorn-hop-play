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

    private final LevelData levelData;
    private final TileType[][] grid;
    private final boolean[][] originallyWater;
    private final int cols;
    private final int rows;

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
    private final List<int[]> recentFloodedCells = new ArrayList<>();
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

        for (int r = 0; r < rows; r++) {
            String line = lines[r];
            for (int c = 0; c < cols; c++) {
                char ch = c < line.length() ? line.charAt(c) : '.';
                grid[r][c] = parseCell(ch, c, r);
            }
        }
        buildPuzzleGates();
        linkPuzzleSwitchesToVaults();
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
            burnTimers.remove(pack(col, row));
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
            burnTimers.remove(pack(c, supportRow));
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

    public void update(double dt) {
        animTime += dt;

        // Burning bushes finish burning down into clear AIR after ~1.65s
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
                    }
                    it.remove();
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
                    case WIND_DOWN, WIND_LEFT, WIND_BACK_DOWN, AIR -> null;
                };
                if (sprite != null) {
                    g.drawImage(sprite.image(), c * TILE_SIZE - camX, r * TILE_SIZE - camY, null);
                }
            }
        }

        // Seamless organic curvy air-current streamlines (zero boxy tiles!)
        renderWindZones(g, camX, camY, viewW, viewH);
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
                int steps = 14;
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
                    g.setColor(new Color(225, 250, 255, 130));
                    g.drawLine(prevX, prevY, prevX + curlDir * 3, prevY + 1);
                    g.drawLine(prevX + curlDir * 3, prevY + 1, prevX + curlDir * 4, prevY - 1);
                    g.setColor(new Color(185, 240, 255, 80));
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
                int steps = 14;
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
                    g.setColor(new Color(225, 250, 255, 130));
                    g.drawLine(prevX, prevY, prevX - 2, prevY + curlDir * 3);
                    g.drawLine(prevX - 2, prevY + curlDir * 3, prevX + 1, prevY + curlDir * 4);
                    g.setColor(new Color(185, 240, 255, 80));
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
                int steps = 14;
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
                    g.setColor(new Color(225, 250, 255, 130));
                    g.drawLine(prevX, prevY, prevX - 3, prevY + 1);
                    g.drawLine(prevX - 3, prevY + 1, prevX - 4, prevY - 2);
                }
            }
        }
    }

    private static Color windRibbonColor(double t) {
        // Soft tapered alpha: wispy faded tail (t=0), crisp glowing sky-white ribbon, delicate leading tip (t=1)
        double envelope = Math.sin(t * Math.PI);
        int alpha = (int) Math.round(45 + 165 * Math.pow(envelope, 0.7));
        if (t > 0.62 && t < 0.90) {
            return new Color(245, 253, 255, Math.min(220, alpha));
        }
        return new Color(185, 240, 255, Math.max(35, Math.min(185, alpha)));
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
