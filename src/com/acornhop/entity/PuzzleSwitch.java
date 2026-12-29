package com.acornhop.entity;

import com.acornhop.core.ElementType;
import com.acornhop.gfx.Palette;
import com.acornhop.world.TileMap;
import com.acornhop.world.TileType;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.util.List;

/**
 * Flight-proof interactive puzzle mechanisms linked to an Iron-Bar Vault ({@code vaultGroupId}).
 * All switches sharing a {@code vaultGroupId} must be active to slam open the linked {@link PuzzleGate} doors.
 *
 * Separated 3-Element Gate Mechanisms (permanently lock in once solved!):
 *  1. {@link Kind#SPROUT_PEDESTAL} ('^') — Perched on the TOP CORNER of the Iron Gate.
 *     Hit with Frog Grass [D] to blossom a radiant Sunflower whose leaves & creeping vines grow
 *     all the way down the front of the gate blocks to the ground, spawning the Vapor Machine
 *     at a random nearby spot (a little before or ahead of the chamber) hidden behind bushes!
 *  2. {@link Kind#STEAM_BOILER} ('@') — Ground-level Vapor Machine linked to the Sunflower.
 *     Remains buried until the Sunflower vine reaches the floor, then relocates to a random
 *     walkable location before or ahead of the chamber and emerges hidden behind Bush tiles.
 *     Find it, burn away the covering bushes with Fox Fire [F], fill the tank with Frog Water [F],
 *     then boil it with Fox Fire [F] to generate vapor & lock it active!
 *  3. {@link Kind#CRYO_CRYSTAL} ('$') — Submerged inside a nearby body of water ('~').
 *     Shoot Frog Water [F] toward it to freeze an Ice Block beneath it, floating the token up to
 *     the surface where an icy wind vortex spins it permanently active!
 */
public final class PuzzleSwitch extends Entity {

    public enum Kind {
        FIRE_BRAZIER(ElementType.FIRE, "Fire Brazier", "Light with Fox Fire [F]!"),
        CRYO_CRYSTAL(ElementType.WATER, "Water Token", "Shoot Frog Water [F] to freeze & float it up!"),
        SPROUT_PEDESTAL(ElementType.GRASS, "Sunflower Bud", "Bloom w/ Frog Grass [D] on gate corner!"),
        STEAM_BOILER(ElementType.FIRE, "Vapor Machine", "Fill w/ Frog Water [F], then boil w/ Fox Fire [F]!"),
        PRESSURE_PLATE(null, "Weight Plate", "Stand on it or park an Ally with [W]!");

        private final ElementType requiredElement;
        private final String displayName;
        private final String hint;

        Kind(ElementType requiredElement, String displayName, String hint) {
            this.requiredElement = requiredElement;
            this.displayName = displayName;
            this.hint = hint;
        }

        public ElementType requiredElement() { return requiredElement; }
        public String displayName() { return displayName; }
        public String hint() { return hint; }
    }

    public static final double ELEMENTAL_HOLD_SECONDS = 9.0;
    private static final double PLATE_GRACE_SECONDS = 0.35;

    private final Kind kind;
    private int tileCol;
    private int tileRow;
    private int vaultGroupId;

    private boolean activated;
    private boolean waterFilled;          // STEAM_BOILER: Step 1 Frog Water filled, ready for Step 2 Fox Fire to boil!
    private boolean lockedSolved;
    private boolean submergedUnderground; // STEAM_BOILER waiting underground until Sunflower vine reaches floor
    private boolean submergedInWater;     // CRYO_CRYSTAL resting inside a body of water until frozen up on Ice
    private boolean floatedOnIce;         // CRYO_CRYSTAL has risen onto its Ice Block and is spinning in icy wind

    private double emergeProgress = 1.0;  // 0..1 smooth rise from underground for STEAM_BOILER
    private double bloomProgress = 0.0;   // 0..1 Sunflower blossom open animation
    private double vineDropProgress = 0.0; // 0..1 creeping leaves & vines growing down the Iron Gate blocks
    private boolean vineTriggeredSpawn;   // True once creeping vine reached the ground & spawned the Vapor Machine
    private int vineDropTiles = 4;        // Distance in tiles from top gate corner down to the ground floor

    private double floatProgress = 0.0;   // 0..1 smooth buoyant rise onto Ice Block for CRYO_CRYSTAL
    private double spinAngle = 0.0;       // Spinning frost-wind rotation for activated CRYO_CRYSTAL

    private double holdTimer;
    private double animTime;

    public PuzzleSwitch(int col, int row, Kind kind, int vaultGroupId) {
        super(
            col * TileMap.TILE_SIZE + 1,
            kind == Kind.PRESSURE_PLATE ? (row * TileMap.TILE_SIZE + 10) : (row * TileMap.TILE_SIZE + 2),
            14,
            kind == Kind.PRESSURE_PLATE ? 6 : 14
        );
        this.kind = kind;
        this.tileCol = col;
        this.tileRow = row;
        this.vaultGroupId = vaultGroupId;
    }

    public PuzzleSwitch copy() {
        PuzzleSwitch copy = new PuzzleSwitch(tileCol, tileRow, kind, vaultGroupId);
        if (submergedUnderground) {
            copy.setSubmergedUnderground(true);
        }
        if (submergedInWater) {
            copy.setSubmergedInWater(true);
        }
        copy.vineDropTiles = this.vineDropTiles;
        return copy;
    }

    public Kind getKind() { return kind; }
    public int getTileCol() { return tileCol; }
    public int getTileRow() { return tileRow; }
    public int getVaultGroupId() { return vaultGroupId; }
    public void setVaultGroupId(int id) { this.vaultGroupId = id; }
    public void setVineDropTiles(int tiles) { this.vineDropTiles = Math.max(1, tiles); }

    /** Relocates this mechanism cleanly to a new tile coordinate (used for randomized Vapor Machine spawns). */
    public void relocateTo(int col, int row) {
        this.tileCol = col;
        this.tileRow = row;
        this.x = col * TileMap.TILE_SIZE + 1;
        this.y = (kind == Kind.PRESSURE_PLATE)
            ? (row * TileMap.TILE_SIZE + 10)
            : (row * TileMap.TILE_SIZE + 2);
    }

    public boolean isActivated() { return activated || lockedSolved; }
    public boolean isWaterFilled() { return waterFilled && !activated && !lockedSolved; }
    public boolean isLockedSolved() { return lockedSolved; }
    public boolean isSubmergedUnderground() { return submergedUnderground; }
    public boolean isSubmergedInWater() { return submergedInWater; }
    public boolean isFloatedOnIce() { return floatedOnIce; }
    public double getVineDropProgress() { return vineDropProgress; }

    /** Returns true when a ground Vapor Machine is currently concealed behind a Bush tile. */
    public boolean isHiddenBehindBush(TileMap map) {
        if (kind != Kind.STEAM_BOILER || submergedUnderground || map == null) {
            return false;
        }
        TileType t = map.getTile(tileCol, tileRow);
        return t == TileType.BUSH || t == TileType.BURNING_BUSH;
    }

    /** Marks a STEAM_BOILER as buried underground until the Sunflower vine reaches the floor! */
    public void setSubmergedUnderground(boolean submerged) {
        this.submergedUnderground = submerged;
        this.emergeProgress = submerged ? 0.0 : 1.0;
    }

    /** Marks a CRYO_CRYSTAL as resting inside a water pool until frozen up onto an Ice Block! */
    public void setSubmergedInWater(boolean submerged) {
        this.submergedInWater = submerged;
        if (submerged) {
            this.y = tileRow * TileMap.TILE_SIZE + 4;
            this.floatedOnIce = false;
            this.floatProgress = 0.0;
        }
    }

    /** Triggers a buried STEAM_BOILER to surge smoothly out of the ground! */
    public boolean emergeFromGround() {
        if (!submergedUnderground) {
            return false;
        }
        this.submergedUnderground = false;
        this.emergeProgress = 0.0;
        return true;
    }

    /**
     * Returns true ONCE on the frame a bloomed Sunflower's creeping vine finishes climbing
     * all the way down the Iron Gate blocks to the ground!
     */
    public boolean pollVineReachedGround() {
        if (kind == Kind.SPROUT_PEDESTAL && isActivated() && !vineTriggeredSpawn && vineDropProgress >= 1.0) {
            vineTriggeredSpawn = true;
            return true;
        }
        return false;
    }

    /**
     * Freezes & buoys a submerged Water Token up onto the newly formed Ice Block at (tileCol, tileRow),
     * activating it permanently with a swirling icy wind!
     */
    public boolean floatUpOnIce() {
        if (kind != Kind.CRYO_CRYSTAL || activated || lockedSolved) {
            return false;
        }
        this.floatedOnIce = true;
        this.activated = true;
        this.holdTimer = ELEMENTAL_HOLD_SECONDS;
        return true;
    }

    /** Locks this switch permanently glowing gold once its linked Iron-Bar Vault opens! */
    public void lockSolved() {
        this.lockedSolved = true;
        this.activated = true;
        this.waterFilled = false;
        this.submergedUnderground = false;
        this.emergeProgress = 1.0;
        if (kind == Kind.SPROUT_PEDESTAL) {
            this.bloomProgress = 1.0;
            this.vineDropProgress = 1.0;
            this.vineTriggeredSpawn = true;
        }
        if (kind == Kind.CRYO_CRYSTAL && submergedInWater) {
            this.floatedOnIce = true;
            this.floatProgress = 1.0;
            this.y = (tileRow - 1) * TileMap.TILE_SIZE + 2;
        }
        this.holdTimer = ELEMENTAL_HOLD_SECONDS;
    }

    /**
     * Attempts to activate an elemental mechanism via a Hero projectile.
     *  - SPROUT_PEDESTAL: Frog Grass [D] blossoms Sunflower & sends creeping vines down the gate!
     *  - STEAM_BOILER: Step 1 Frog Water [F] fills tank with water -> Step 2 Fox Fire [F] boils it into Vapor!
     *  - CRYO_CRYSTAL: Frog Water [F] freezes an Ice Block under it & floats it up spinning in icy wind!
     */
    public boolean tryActivateByElement(ElementType element) {
        if (lockedSolved || kind == Kind.PRESSURE_PLATE || element == null || submergedUnderground) {
            return false;
        }
        if (kind == Kind.STEAM_BOILER) {
            if (activated) {
                return false;
            }
            // Step 1: Fill the Vapor Machine tank with Water [Frog F]!
            if (element == ElementType.WATER) {
                boolean newlyFilled = !waterFilled;
                waterFilled = true;
                return newlyFilled;
            }
            // Step 2: Heat & boil the water-filled tank with Fire [Fox F] to generate Vapor!
            if (element == ElementType.FIRE && waterFilled) {
                waterFilled = false;
                activated = true;
                holdTimer = ELEMENTAL_HOLD_SECONDS;
                return true;
            }
            return false;
        }
        if (kind == Kind.CRYO_CRYSTAL) {
            if (activated) {
                return false;
            }
            if (element == ElementType.WATER) {
                if (submergedInWater) {
                    return floatUpOnIce();
                }
                activated = true;
                holdTimer = ELEMENTAL_HOLD_SECONDS;
                return true;
            }
            return false;
        }
        if (kind == Kind.SPROUT_PEDESTAL) {
            if (activated) {
                return false;
            }
            if (element == ElementType.GRASS) {
                activated = true;
                holdTimer = ELEMENTAL_HOLD_SECONDS;
                return true;
            }
            return false;
        }
        if (element == kind.requiredElement()) {
            boolean newlyActivated = !activated;
            activated = true;
            holdTimer = ELEMENTAL_HOLD_SECONDS;
            return newlyActivated;
        }
        return false;
    }

    /**
     * Updates animations (Sunflower blossom, creeping gate vine descent, Vapor Machine emergence,
     * Water Token buoyant ice-float) and Weight Plate detection.
     * Returns true if a Pressure Plate JUST became pressed on this frame!
     */
    public boolean update(double dt, Player player, List<Critter> critters, List<RollingBoulder> boulders) {
        animTime += dt;

        // Smooth rise out of the ground for emerging STEAM_BOILER
        if (!submergedUnderground && emergeProgress < 1.0) {
            emergeProgress = Math.min(1.0, emergeProgress + dt * 2.4);
        }
        // Sunflower blossoms first, then leaves & vines creep all the way down the gate blocks to the ground!
        if (isActivated() && kind == Kind.SPROUT_PEDESTAL) {
            if (bloomProgress < 1.0) {
                bloomProgress = Math.min(1.0, bloomProgress + dt * 3.5);
            }
            if (bloomProgress >= 0.4 && vineDropProgress < 1.0) {
                vineDropProgress = Math.min(1.0, vineDropProgress + dt * 2.0);
            }
        }
        // Smooth buoyant rise onto Ice Block + icy wind spin for CRYO_CRYSTAL
        if (kind == Kind.CRYO_CRYSTAL && isActivated()) {
            spinAngle += dt * 7.5;
            if (submergedInWater && floatedOnIce && floatProgress < 1.0) {
                floatProgress = Math.min(1.0, floatProgress + dt * 2.6);
                double startY = tileRow * TileMap.TILE_SIZE + 4.0;
                double endY = (tileRow - 1) * TileMap.TILE_SIZE + 2.0;
                double eased = 1.0 - Math.pow(1.0 - floatProgress, 3);
                this.y = startY + (endY - startY) * eased;
            }
        }

        if (lockedSolved) {
            return false;
        }

        if (kind == Kind.PRESSURE_PLATE) {
            boolean weighted = isWeightedBy(player, critters, boulders);
            boolean wasActive = activated;
            if (weighted) {
                activated = true;
                holdTimer = PLATE_GRACE_SECONDS;
            } else if (holdTimer > 0) {
                holdTimer = Math.max(0, holdTimer - dt);
                activated = holdTimer > 0;
            } else {
                activated = false;
            }
            return !wasActive && activated;
        }

        return false;
    }

    private boolean isWeightedBy(Player player, List<Critter> critters, List<RollingBoulder> boulders) {
        Rectangle2D.Double sensor = new Rectangle2D.Double(x - 2, y - 5, width + 4, height + 6);
        if (player != null && player.getBounds().intersects(sensor)) {
            return true;
        }
        for (Critter c : critters) {
            if (c.isActive() && c.isTamed() && !c.isMounted() && c.getBounds().intersects(sensor)) {
                return true;
            }
        }
        for (RollingBoulder b : boulders) {
            if (b.isTangible() && b.getBounds().intersects(sensor)) {
                return true;
            }
        }
        return false;
    }

    /** Subtle warm shimmer drawn behind Bush tiles that hide a newly spawned Vapor Machine. */
    public void renderHiddenBushHint(Graphics2D g, int camX, int camY) {
        int sx = (int) Math.round(x) - camX;
        int sy = (int) Math.round(y) - camY;
        int pulse = ((int) (animTime * 5.0) % 2 == 0) ? 1 : 0;
        g.setColor(new Color(140, 230, 255, 70 + pulse * 30));
        g.fillRect(sx - 2, sy - 2, 18, 18);
    }

    public void render(Graphics2D g, int camX, int camY) {
        render(g, camX, camY, null);
    }

    public void render(Graphics2D g, int camX, int camY, TileMap map) {
        int sx = (int) Math.round(x) - camX;
        int sy = (int) Math.round(y) - camY;
        boolean on = isActivated();

        switch (kind) {
            case PRESSURE_PLATE -> renderPressurePlate(g, sx, sy, on);
            case FIRE_BRAZIER -> renderFireBrazier(g, sx, sy, on);
            case CRYO_CRYSTAL -> renderWaterToken(g, sx, sy, on);
            case SPROUT_PEDESTAL -> renderSunflowerAndGateVines(g, sx, sy, on);
            case STEAM_BOILER -> {
                if (!isHiddenBehindBush(map)) {
                    renderSteamMachine(g, sx, sy, on);
                }
            }
        }
    }

    private void renderPressurePlate(Graphics2D g, int sx, int sy, boolean on) {
        int pressOffset = on ? 2 : 0;
        g.setColor(Palette.OUTLINE);
        g.fillRect(sx - 1, sy + 3, 16, 4);
        g.setColor(new Color(0x5B6E78));
        g.fillRect(sx, sy + 4, 14, 2);
        g.setColor(Palette.OUTLINE);
        g.fillRect(sx + 1, sy + pressOffset, 12, 4 - (pressOffset / 2));
        Color pad = lockedSolved ? Palette.TEXT_GOLD : (on ? Palette.TAME_PINK : new Color(0x9EB2BC));
        g.setColor(pad);
        g.fillRect(sx + 2, sy + 1 + pressOffset, 10, 2);
        if (on) {
            g.setColor(new Color(255, 224, 102, 85));
            g.fillRect(sx - 1, sy - 1, 16, 4);
        }
    }

    private void renderFireBrazier(Graphics2D g, int sx, int sy, boolean on) {
        g.setColor(Palette.OUTLINE);
        g.fillRect(sx + 1, sy + 5, 12, 9);
        g.setColor(new Color(0x455863));
        g.fillRect(sx + 2, sy + 6, 10, 7);
        g.setColor(new Color(0x9EB2BC));
        g.fillRect(sx + 2, sy + 6, 10, 2);
        g.setColor(Palette.FIRE_ORANGE);
        g.fillRect(sx + 6, sy + 9, 2, 2);
        if (on) {
            int flick = ((int) (animTime * 14) % 2 == 0) ? 1 : 0;
            g.setColor(Palette.FIRE_ORANGE);
            g.fillRect(sx + 4, sy - 1 - flick, 6, 7);
            g.setColor(Palette.FIRE_GOLD);
            g.fillRect(sx + 5, sy + 1 - flick, 4, 4);
        }
    }

    /**
     * Submerged Water Token ('$'):
     *  - Underwater: bobs gently inside the water pool with rising bubbles.
     *  - Activated: floats up onto the freshly frozen Ice Block while an icy wind spins it!
     */
    private void renderWaterToken(Graphics2D g, int sx, int sy, boolean on) {
        int bob = on
            ? (int) Math.round(Math.sin(animTime * 5.0) * 1.2)
            : (int) Math.round(Math.sin(animTime * 3.0) * 1.0);
        int dy = sy + bob;

        if (!on && submergedInWater) {
            int bPhase = (int) (animTime * 8.0) % 10;
            g.setColor(new Color(184, 242, 255, 175));
            g.fillRect(sx + 4, dy - 2 - (bPhase / 2), 2, 2);
            g.fillRect(sx + 9, dy - 4 - ((bPhase + 5) % 10) / 2, 1, 1);

            g.setColor(Palette.OUTLINE);
            g.fillRect(sx + 3, dy + 2, 8, 9);
            g.fillRect(sx + 2, dy + 3, 10, 7);
            g.setColor(new Color(0x1E7FA8));
            g.fillRect(sx + 3, dy + 3, 8, 7);
            g.setColor(new Color(0x6EE4FF));
            g.fillRect(sx + 5, dy + 4, 4, 5);
            g.setColor(Color.WHITE);
            g.fillRect(sx + 6, dy + 5, 2, 2);
            return;
        }

        if (!submergedInWater) {
            g.setColor(Palette.OUTLINE);
            g.fillRect(sx + 2, sy + 10, 10, 4);
            g.setColor(new Color(0x5B6E78));
            g.fillRect(sx + 3, sy + 11, 8, 2);
        }

        if (on) {
            double a = spinAngle;
            int cx = sx + 7;
            int cy = dy + 6;
            g.setColor(new Color(136, 240, 255, 120));
            g.fillRect(cx - 7, cy - 5, 14, 10);
            for (int k = 0; k < 4; k++) {
                double ang = a + k * (Math.PI * 0.5);
                int wx = cx + (int) Math.round(Math.cos(ang) * 7.5);
                int wy = cy + (int) Math.round(Math.sin(ang) * 4.5);
                g.setColor(k % 2 == 0 ? Color.WHITE : Palette.ICE_FROST);
                g.fillRect(wx - 1, wy, 3, 1);
                g.setColor(Palette.WATER_MINT);
                g.fillRect(wx, wy + 1, 2, 1);
            }
            int spinW = Math.max(2, (int) Math.round(Math.abs(Math.cos(a)) * 8.0));
            int half = spinW / 2;
            g.setColor(Palette.OUTLINE);
            g.fillRect(cx - half - 1, dy + 1, spinW + 2, 10);
            g.setColor(lockedSolved ? Palette.TEXT_GOLD : Palette.WATER_MINT);
            g.fillRect(cx - half, dy + 2, spinW, 8);
            g.setColor(Color.WHITE);
            g.fillRect(cx - Math.max(0, half - 1), dy + 3, Math.max(1, spinW - 2), 4);
        } else {
            g.setColor(Palette.OUTLINE);
            g.fillRect(sx + 3, dy + 1, 8, 10);
            g.setColor(new Color(0x4E7A94));
            g.fillRect(sx + 4, dy + 2, 6, 8);
            g.setColor(new Color(0x9BC7DB));
            g.fillRect(sx + 6, dy + 4, 2, 3);
        }
    }

    /**
     * Sunflower Mechanism ('^') on the TOP CORNER of the Iron Gate:
     *  - Dormant: compact mossy bud on the corner iron block.
     *  - Activated: blossoms a bright golden Sunflower AND grows lush creeping leaves & vines
     *    all the way down the front of the Iron Gate blocks to the ground!
     */
    private void renderSunflowerAndGateVines(Graphics2D g, int sx, int sy, boolean on) {
        // 1. Creeping leaves & vines trailing down the front-left edge of the Iron Gate blocks!
        if (on && vineDropProgress > 0.0) {
            int maxVinePx = vineDropTiles * TileMap.TILE_SIZE + 2;
            int currentPx = (int) Math.round(maxVinePx * vineDropProgress);
            int vineBaseY = sy + 13;
            int vineX = sx + 1;

            for (int dy = 0; dy < currentPx; dy += 2) {
                int sway = ((dy / 6) % 2 == 0) ? 0 : 1;
                int vx = vineX + sway;
                int vy = vineBaseY + dy;
                // Crisp dark-outlined emerald vine stem hugging the Iron Gate front edge
                g.setColor(Palette.OUTLINE);
                g.fillRect(vx - 1, vy, 4, 2);
                g.setColor(new Color(0x248A4B));
                g.fillRect(vx, vy, 2, 2);
                g.setColor(new Color(0x46C956));
                g.fillRect(vx, vy, 1, 2);

                // Sprouting pixel leaves alternating left & right along the gate blocks!
                if (dy >= 4 && dy % 10 == 4) {
                    boolean leafLeft = ((dy / 10) % 2 == 0);
                    int lx = leafLeft ? (vx - 4) : (vx + 2);
                    g.setColor(Palette.OUTLINE);
                    g.fillRect(lx - 1, vy - 1, 5, 4);
                    g.setColor(new Color(0x46C956));
                    g.fillRect(lx, vy, 3, 2);
                    g.setColor(new Color(0x8CF279));
                    g.fillRect(lx + (leafLeft ? 1 : 0), vy, 2, 1);
                }
            }
            // Little curling root tendrils spreading underground in both directions from the gate base!
            if (vineDropProgress >= 0.92) {
                int rootY = vineBaseY + maxVinePx - 2;
                g.setColor(Palette.OUTLINE);
                g.fillRect(vineX - 10, rootY - 1, 22, 4);
                g.setColor(new Color(0x248A4B));
                g.fillRect(vineX - 9, rootY, 20, 2);
                g.setColor(new Color(0x8CF279));
                g.fillRect(vineX - 8, rootY, 4, 1);
                g.fillRect(vineX - 2, rootY, 4, 1);
                g.fillRect(vineX + 5, rootY, 4, 1);
            }
        }

        // 2. Mossy corner iron planter base
        g.setColor(Palette.OUTLINE);
        g.fillRect(sx + 1, sy + 9, 12, 5);
        g.setColor(new Color(0x5B6E78));
        g.fillRect(sx + 2, sy + 10, 10, 3);
        g.setColor(new Color(0x46C956));
        g.fillRect(sx + 2, sy + 10, 10, 2);

        if (on) {
            int sway = (int) Math.round(Math.sin(animTime * 4.2));
            int rise = (int) Math.round((1.0 - bloomProgress) * 6.0);
            int fy = sy - 3 + rise;

            // Sturdy sunflower stalk + twin sunlit leaves
            g.setColor(Palette.OUTLINE);
            g.fillRect(sx + 5, fy + 6, 4, 7 - Math.min(5, rise));
            g.setColor(new Color(0x248A4B));
            g.fillRect(sx + 6, fy + 6, 2, 6 - Math.min(5, rise));
            g.setColor(Palette.OUTLINE);
            g.fillRect(sx + 2, fy + 8, 4, 3);
            g.fillRect(sx + 8, fy + 8, 4, 3);
            g.setColor(new Color(0x8CF279));
            g.fillRect(sx + 3, fy + 9, 2, 1);
            g.fillRect(sx + 9, fy + 9, 2, 1);

            // Radiant golden pixel Sunflower head!
            int cx = sx + 7 + sway;
            int cy = fy + 2;
            g.setColor(new Color(255, 224, 102, 85));
            g.fillRect(cx - 7, cy - 6, 14, 12);

            // Crisp dark outline for flower petals
            g.setColor(Palette.OUTLINE);
            g.fillRect(cx - 5, cy - 4, 10, 9);
            g.fillRect(cx - 6, cy - 3, 12, 7);
            g.fillRect(cx - 4, cy - 5, 8, 11);

            // Bright golden-yellow sunflower petals ring
            g.setColor(new Color(0xF59E0B)); // Warm amber petal shade
            g.fillRect(cx - 5, cy - 2, 10, 5);
            g.fillRect(cx - 3, cy - 4, 6, 9);
            g.setColor(new Color(0xFFD53D)); // Vivid sunflower yellow
            g.fillRect(cx - 4, cy - 3, 8, 7);
            g.setColor(new Color(0xFFF799)); // Sunlit top petal tips
            g.fillRect(cx - 3, cy - 4, 2, 2);
            g.fillRect(cx + 1, cy - 4, 2, 2);
            g.fillRect(cx - 5, cy - 1, 2, 2);
            g.fillRect(cx + 3, cy - 1, 2, 2);

            // Warm brown seeded sunflower center
            g.setColor(Palette.OUTLINE);
            g.fillRect(cx - 2, cy - 2, 4, 4);
            g.setColor(new Color(0x6E3D26));
            g.fillRect(cx - 2, cy - 1, 4, 3);
            g.setColor(new Color(0x9E603B));
            g.fillRect(cx - 1, cy - 1, 2, 2);
        } else {
            // Closed mossy sunflower bud perched on the top corner of the gate
            g.setColor(Palette.OUTLINE);
            g.fillRect(sx + 4, sy + 2, 6, 8);
            g.setColor(new Color(0x248A4B));
            g.fillRect(sx + 5, sy + 3, 4, 6);
            g.setColor(new Color(0x8CF279));
            g.fillRect(sx + 6, sy + 4, 2, 4);
            // Tiny golden petal tip peeking out of the bud!
            g.setColor(Palette.TEXT_GOLD);
            g.fillRect(sx + 6, sy + 3, 2, 1);
        }
    }

    /**
     * Emerging Ground Vapor Machine ('@') at the very first tile in front of the Iron Gate:
     *  - Buried underground until the Sunflower vine climbs down the gate to the floor.
     *  - Emerges hidden behind Bush tiles (burn them with Fox Fire [F] to uncover it!).
     *  - Step 1: Hit with Frog Water [F] -> tank fills visibly with sparkling blue water!
     *  - Step 2: Hit with Fox Fire [F] -> boils water with glowing firebox & rising Vapor clouds!
     */
    private void renderSteamMachine(Graphics2D g, int sx, int sy, boolean on) {
        if (submergedUnderground) {
            // Hidden completely until the Sunflower blooms & chooses a random spawn spot nearby!
            return;
        }

        int sinkPx = (int) Math.round((1.0 - emergeProgress) * 13.0);
        int my = sy + sinkPx;
        int visibleH = Math.max(2, 14 - sinkPx);

        // Riveted iron vapor boiler chassis
        g.setColor(Palette.OUTLINE);
        g.fillRect(sx, my + 2, 14, Math.min(12, visibleH));
        Color body = on ? Palette.TEXT_GOLD : (waterFilled ? new Color(0x4B7D96) : new Color(0x5B6E78));
        g.setColor(body);
        g.fillRect(sx + 1, my + 3, 12, Math.max(1, Math.min(10, visibleH - 2)));

        if (emergeProgress >= 0.65) {
            // Top brass vapor chimney funnel
            g.setColor(Palette.OUTLINE);
            g.fillRect(sx + 4, my, 6, 3);
            g.setColor(on ? Palette.STEAM : Palette.TEXT_GOLD);
            g.fillRect(sx + 5, my + 1, 4, 1);

            // Glass water-level tank window!
            g.setColor(Palette.OUTLINE);
            g.fillRect(sx + 3, my + 4, 8, 7);
            if (on) {
                // Boiling golden-white steam chamber + glowing orange firebox at bottom!
                g.setColor(Palette.STEAM);
                g.fillRect(sx + 4, my + 5, 6, 3);
                g.setColor(Palette.FIRE_ORANGE);
                g.fillRect(sx + 4, my + 8, 6, 2);
                g.setColor(Palette.FIRE_GOLD);
                g.fillRect(sx + 5, my + 8, 4, 1);
            } else if (waterFilled) {
                // Filled with sloshing sparkling blue water ready to be boiled with Fox Fire [F]!
                int slosh = ((int) (animTime * 6.0) % 2 == 0) ? 0 : 1;
                g.setColor(new Color(0x1E3545));
                g.fillRect(sx + 4, my + 5, 6, 5);
                g.setColor(new Color(0x2EC4E6));
                g.fillRect(sx + 4, my + 6, 6, 4);
                g.setColor(Palette.WATER_SPLASH);
                g.fillRect(sx + 4 + slosh, my + 6, 4, 1);
            } else {
                // Empty dark glass tank waiting for Frog Water [F]
                g.setColor(new Color(0x263440));
                g.fillRect(sx + 4, my + 5, 6, 5);
                g.setColor(new Color(0x4E6878));
                g.fillRect(sx + 5, my + 6, 1, 3);
            }
        }

        if (waterFilled && !on) {
            // Soft cyan water-ready shimmer
            int pulse = ((int) (animTime * 6.0) % 2 == 0) ? 0 : 1;
            g.setColor(new Color(77, 225, 232, 85 + pulse * 30));
            g.fillRect(sx - 1, my + 2, 16, 11);
        } else if (on) {
            // Continuous billowing pixel Vapor clouds shooting out the top chimney!
            int p1 = (int) ((animTime * 14) % 8);
            int p2 = (int) ((animTime * 14 + 4) % 8);
            g.setColor(new Color(235, 250, 255, 210));
            g.fillRect(sx + 4, my - 4 - p1, 6, 4);
            g.fillRect(sx + 3, my - 3 - p2, 5, 3);
            g.setColor(Color.WHITE);
            g.fillRect(sx + 5, my - 3 - p1, 4, 2);
        }
    }
}
