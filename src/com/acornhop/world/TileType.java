package com.acornhop.world;

/**
 * Tile definitions with clean behavioral flags for physics and elemental scenery interactions.
 */
public enum TileType {
    AIR(false, false, false, false),
    GRASS(true, false, false, false),
    DIRT(true, false, false, false),
    STONE(true, false, false, false),
    VINED_STONE(true, false, false, false),
    MOSSY_LOG(false, true, false, false),
    WATER(false, false, true, false),
    WATERFALL(false, false, false, false, true),
    CAVE_BG(false, false, false, false, true),
    ICE(true, false, false, false),
    BUSH(true, false, false, false),
    BURNING_BUSH(true, false, false, true),
    FIRE_HAZARD(false, false, false, true),
    MAGMA(false, false, false, true),
    OBSIDIAN(true, false, false, false, false),
    VINED_OBSIDIAN(true, false, false, false, false),
    IRON(true, false, false, false, false),
    VINED_IRON(true, false, false, false, false),
    IRON_GRATE(true, false, false, false, true),
    WIND_DOWN(false, false, false, false, true),
    WIND_LEFT(false, false, false, false, true),
    WIND_BACK_DOWN(false, false, false, false, true);

    private final boolean solid;
    private final boolean oneWay;
    private final boolean water;
    private final boolean hazard;
    private final boolean letsProjectilesPass;

    TileType(boolean solid, boolean oneWay, boolean water, boolean hazard) {
        this(solid, oneWay, water, hazard, !solid);
    }

    TileType(boolean solid, boolean oneWay, boolean water, boolean hazard, boolean letsProjectilesPass) {
        this.solid = solid;
        this.oneWay = oneWay;
        this.water = water;
        this.hazard = hazard;
        this.letsProjectilesPass = letsProjectilesPass;
    }

    public boolean isSolid() { return solid; }
    public boolean isOneWay() { return oneWay; }
    public boolean isWater() { return water; }
    public boolean isHazard() { return hazard; }
    public boolean isWindDown() { return this == WIND_DOWN; }
    public boolean isWindLeft() { return this == WIND_LEFT; }
    public boolean isWindBackDown() { return this == WIND_BACK_DOWN; }
    public boolean isWind() { return this == WIND_DOWN || this == WIND_LEFT || this == WIND_BACK_DOWN; }
    public boolean blocksProjectiles() { return solid && !letsProjectilesPass; }

    /** Bricks (STONE / VINED_STONE) and frozen ICE blocks can be shattered with a mid-air Ground Slam! */
    public boolean isBreakableBySlam() {
        return this == STONE || this == VINED_STONE || this == ICE;
    }
}
