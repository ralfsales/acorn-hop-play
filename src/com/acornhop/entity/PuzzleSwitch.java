package com.acornhop.entity;

import com.acornhop.core.ElementType;
import com.acornhop.gfx.Palette;
import com.acornhop.world.TileMap;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.util.List;

/**
 * Flight-proof interactive puzzle mechanisms linked to an Iron-Bar Vault ({@code vaultGroupId}).
 * All switches sharing a {@code vaultGroupId} must be active to slam open the linked {@link PuzzleGate} doors.
 *
 * Separated 3-Element Gate Mechanisms (permanently lock in once solved!):
 *  1. {@link Kind#SPROUT_PEDESTAL} ('^') — Perched ON TOP of the Iron Gate roof.
 *     Hit with Frog Grass [D] to bloom a glowing Token Flower, permanently locking the Grass token
 *     and summoning the linked {@link Kind#STEAM_BOILER} up from the ground surrounded by bushes!
 *  2. {@link Kind#STEAM_BOILER} ('@') — Ground-level Vapor Machine beside the gate.
 *     Starts hidden underground (when paired with '^') until the Grass Flower blooms and raises it
 *     wrapped in bushes. Burn the bushes + heat with Fox Fire [F], then splash Frog Water [F]
 *     for a steam jet that permanently locks the Vapor token!
 *  3. {@link Kind#CRYO_CRYSTAL} ('$') — Submerged inside a nearby body of water ('~').
 *     Shoot Frog Water [F] toward it to freeze an Ice Block beneath it, buoying the token to the
 *     surface where an icy wind vortex spins it permanently active!
 *
 * Plus classic {@link Kind#PRESSURE_PLATE} ('_') for Ally Parking / Boulder Weight vaults
 * and {@link Kind#FIRE_BRAZIER} ('!') for legacy standalone fire locks.
 */
public final class PuzzleSwitch extends Entity {

    public enum Kind {
        FIRE_BRAZIER(ElementType.FIRE, "Fire Brazier", "Light with Fox Fire [F]!"),
        CRYO_CRYSTAL(ElementType.WATER, "Water Token", "Shoot Frog Water [F] to freeze & float it up!"),
        SPROUT_PEDESTAL(ElementType.GRASS, "Grass Token", "Bloom with Frog Grass [D] atop the gate!"),
        STEAM_BOILER(ElementType.WATER, "Vapor Machine", "Burn bushes & heat w/ Fox [F], then Frog Water [F]!"),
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
    public static final double BOILER_PREHEAT_SECONDS = 14.0;
    private static final double PLATE_GRACE_SECONDS = 0.35;

    private final Kind kind;
    private final int tileCol;
    private final int tileRow;
    private int vaultGroupId;

    private boolean activated;
    private boolean preheated;       // STEAM_BOILER: Step 1 Fox Fire heated, ready for Step 2 Frog Water!
    private boolean lockedSolved;
    private boolean submergedUnderground; // STEAM_BOILER waiting underground until linked Grass Flower blooms
    private boolean submergedInWater;     // CRYO_CRYSTAL resting inside a body of water until frozen up on Ice
    private boolean floatedOnIce;         // CRYO_CRYSTAL has risen onto its Ice Block and is spinning in icy wind

    private double emergeProgress = 1.0;  // 0..1 smooth rise from underground for STEAM_BOILER
    private double bloomProgress = 0.0;   // 0..1 smooth flower bloom for SPROUT_PEDESTAL
    private double floatProgress = 0.0;   // 0..1 smooth buoyant rise onto Ice Block for CRYO_CRYSTAL
    private double spinAngle = 0.0;       // Spinning frost-wind rotation for activated CRYO_CRYSTAL

    private double holdTimer;
    private double preheatTimer;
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
        return copy;
    }

    public Kind getKind() { return kind; }
    public int getTileCol() { return tileCol; }
    public int getTileRow() { return tileRow; }
    public int getVaultGroupId() { return vaultGroupId; }
    public void setVaultGroupId(int id) { this.vaultGroupId = id; }

    public boolean isActivated() { return activated || lockedSolved; }
    public boolean isPreheated() { return preheated && !activated && !lockedSolved; }
    public boolean isLockedSolved() { return lockedSolved; }
    public boolean isSubmergedUnderground() { return submergedUnderground; }
    public boolean isSubmergedInWater() { return submergedInWater; }
    public boolean isFloatedOnIce() { return floatedOnIce; }

    /** Marks a STEAM_BOILER as buried underground until its linked Grass Token Flower blooms! */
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
        this.preheated = false;
        this.submergedUnderground = false;
        this.emergeProgress = 1.0;
        if (kind == Kind.SPROUT_PEDESTAL) {
            this.bloomProgress = 1.0;
        }
        if (kind == Kind.CRYO_CRYSTAL && submergedInWater) {
            this.floatedOnIce = true;
            this.floatProgress = 1.0;
            this.y = (tileRow - 1) * TileMap.TILE_SIZE + 2;
        }
        this.holdTimer = ELEMENTAL_HOLD_SECONDS;
    }

    /**
     * Attempts to activate an elemental switch via a Hero projectile.
     * Separated elemental mechanisms (Grass Flower, Vapor Machine, Floating Water Token)
     * lock in permanently once solved so players never fight an annoying countdown timer!
     */
    public boolean tryActivateByElement(ElementType element) {
        if (lockedSolved || kind == Kind.PRESSURE_PLATE || element == null || submergedUnderground) {
            return false;
        }
        if (kind == Kind.STEAM_BOILER) {
            if (activated) {
                return false;
            }
            if (element == ElementType.FIRE) {
                boolean newlyHeated = !preheated;
                preheated = true;
                preheatTimer = BOILER_PREHEAT_SECONDS;
                return newlyHeated;
            }
            if (element == ElementType.WATER && preheated) {
                preheated = false;
                preheatTimer = 0;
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
     * Updates animations, buoyant ice-float position, underground emergence, and Weight Plate detection.
     * Returns true if a Pressure Plate JUST became pressed on this frame!
     */
    public boolean update(double dt, Player player, List<Critter> critters, List<RollingBoulder> boulders) {
        animTime += dt;

        // Smooth rise out of the ground for emerging STEAM_BOILER
        if (!submergedUnderground && emergeProgress < 1.0) {
            emergeProgress = Math.min(1.0, emergeProgress + dt * 2.2);
        }
        // Smooth petal bloom for SPROUT_PEDESTAL
        if (isActivated() && kind == Kind.SPROUT_PEDESTAL && bloomProgress < 1.0) {
            bloomProgress = Math.min(1.0, bloomProgress + dt * 3.0);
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

        // Only the mid-step Fire preheat on STEAM_BOILER cools back down if left unattended
        if (preheated && !activated) {
            preheatTimer -= dt;
            if (preheatTimer <= 0) {
                preheatTimer = 0;
                preheated = false;
            }
        }
        // Completed elemental mechanisms (Grass Flower, Vapor Machine, Ice-Floated Water Token)
        // STAY permanently locked active once solved!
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

    public void render(Graphics2D g, int camX, int camY) {
        int sx = (int) Math.round(x) - camX;
        int sy = (int) Math.round(y) - camY;
        boolean on = isActivated();

        switch (kind) {
            case PRESSURE_PLATE -> renderPressurePlate(g, sx, sy, on);
            case FIRE_BRAZIER -> renderFireBrazier(g, sx, sy, on);
            case CRYO_CRYSTAL -> renderWaterToken(g, sx, sy, on);
            case SPROUT_PEDESTAL -> renderGrassTokenFlower(g, sx, sy, on);
            case STEAM_BOILER -> renderSteamMachine(g, sx, sy, on);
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
     *  - Underwater: bobs gently inside the water pool with rising bubbles so the player spots it.
     *  - Activated: floats up onto the freshly frozen Ice Block while a swirling icy wind rotates the token!
     */
    private void renderWaterToken(Graphics2D g, int sx, int sy, boolean on) {
        int bob = on
            ? (int) Math.round(Math.sin(animTime * 5.0) * 1.2)
            : (int) Math.round(Math.sin(animTime * 3.0) * 1.0);
        int dy = sy + bob;

        if (!on && submergedInWater) {
            // Subtle underwater shimmer + tiny rising air bubbles to telegraph the submerged Water Token!
            int bPhase = (int) (animTime * 8.0) % 10;
            g.setColor(new Color(184, 242, 255, 170));
            g.fillRect(sx + 4, dy - 2 - (bPhase / 2), 2, 2);
            g.fillRect(sx + 9, dy - 4 - ((bPhase + 5) % 10) / 2, 1, 1);

            // Submerged token disc (translucent aqua look)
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

        // Crisp iron base when not submerged, or icy frost pedestal once floated on Ice!
        if (!submergedInWater) {
            g.setColor(Palette.OUTLINE);
            g.fillRect(sx + 2, sy + 10, 10, 4);
            g.setColor(new Color(0x5B6E78));
            g.fillRect(sx + 3, sy + 11, 8, 2);
        }

        if (on) {
            // Swirling icy-wind halo rotating around the floated crystal token!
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
            // Rotating crystal token width simulates crisp pixel 3D spin!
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
     * Grass Token Flower ('^') perched ON TOP of the Iron Gate roof:
     *  - Dormant: compact mossy planter with closed green bud waiting for Frog Grass [D].
     *  - Activated: blooms a vibrant pixel Token Flower with golden core & swaying emerald leaves!
     */
    private void renderGrassTokenFlower(Graphics2D g, int sx, int sy, boolean on) {
        // Riveted iron-and-moss roof mount
        g.setColor(Palette.OUTLINE);
        g.fillRect(sx + 1, sy + 8, 12, 6);
        g.setColor(new Color(0x5B6E78));
        g.fillRect(sx + 2, sy + 9, 10, 4);
        g.setColor(new Color(0x46C956));
        g.fillRect(sx + 2, sy + 9, 10, 2);

        if (on) {
            int sway = (int) Math.round(Math.sin(animTime * 4.5));
            int rise = (int) Math.round((1.0 - bloomProgress) * 5.0);
            int fy = sy - 1 + rise;

            // Stem + leaves
            g.setColor(Palette.OUTLINE);
            g.fillRect(sx + 5, fy + 4, 4, 6 - Math.min(4, rise));
            g.setColor(new Color(0x248A4B));
            g.fillRect(sx + 6, fy + 4, 2, 5 - Math.min(4, rise));
            g.setColor(new Color(0x8CF279));
            g.fillRect(sx + 3, fy + 6, 3, 2);
            g.fillRect(sx + 8, fy + 6, 3, 2);

            // Radiant bloomed pixel Token Flower (pink/gold petals + glowing core!)
            g.setColor(new Color(140, 242, 121, 95));
            g.fillRect(sx + sway, fy - 3, 14, 9);

            int cx = sx + 7 + sway;
            int cy = fy + 1;
            g.setColor(Palette.OUTLINE);
            g.fillRect(cx - 5, cy - 3, 10, 7);
            g.fillRect(cx - 4, cy - 4, 8, 9);

            // 4 vivid pixel petals (pink-magenta or golden once vault opens)
            Color petal = lockedSolved ? Palette.TEXT_GOLD : Palette.TAME_PINK;
            Color petalHi = lockedSolved ? Palette.FIREFLY_CORE : new Color(0xFFB3D9);
            g.setColor(petal);
            g.fillRect(cx - 4, cy - 2, 8, 5);
            g.fillRect(cx - 3, cy - 3, 6, 7);
            g.setColor(petalHi);
            g.fillRect(cx - 3, cy - 2, 2, 2);
            g.fillRect(cx + 1, cy - 2, 2, 2);
            // Bright golden pollen token core
            g.setColor(Palette.TEXT_GOLD);
            g.fillRect(cx - 2, cy - 1, 4, 3);
            g.setColor(Color.WHITE);
            g.fillRect(cx - 1, cy - 1, 2, 1);
        } else {
            // Closed green sprout bud atop the gate waiting for Frog Grass [D]
            g.setColor(Palette.OUTLINE);
            g.fillRect(sx + 4, sy + 2, 6, 7);
            g.setColor(new Color(0x248A4B));
            g.fillRect(sx + 5, sy + 3, 4, 5);
            g.setColor(new Color(0x8CF279));
            g.fillRect(sx + 6, sy + 3, 2, 3);
        }
    }

    /**
     * Emerging Ground Vapor/Steam Machine ('@'):
     *  - Submerged underground: shows a subtle riveted hatch seam flush with the floor until Grass blooms!
     *  - Emerged: surges smoothly up out of the ground! Step 1 Fox Fire (glows red-hot),
     *    Step 2 Frog Water (vents steam cloud & permanently locks active!).
     */
    private void renderSteamMachine(Graphics2D g, int sx, int sy, boolean on) {
        if (submergedUnderground) {
            // Subtle riveted underground hatch flush with floor (telegraphs where the Vapor Machine will surge!)
            g.setColor(Palette.OUTLINE);
            g.fillRect(sx, sy + 11, 14, 3);
            g.setColor(new Color(0x5B6E78));
            g.fillRect(sx + 1, sy + 12, 12, 2);
            g.setColor(new Color(0x46C956));
            g.fillRect(sx + 3, sy + 11, 2, 1);
            g.fillRect(sx + 9, sy + 11, 2, 1);
            return;
        }

        // Smooth vertical surge from ground (14px -> 0px offset)
        int sinkPx = (int) Math.round((1.0 - emergeProgress) * 13.0);
        int my = sy + sinkPx;
        int visibleH = Math.max(2, 14 - sinkPx);

        g.setColor(Palette.OUTLINE);
        g.fillRect(sx, my + 2, 14, Math.min(12, visibleH));
        Color body = on ? Palette.TEXT_GOLD : (preheated ? Palette.FIRE_ORANGE : new Color(0x5B6E78));
        g.setColor(body);
        g.fillRect(sx + 1, my + 3, 12, Math.max(1, Math.min(10, visibleH - 2)));

        if (emergeProgress >= 0.65) {
            // Top brass vapor chimney valve
            g.setColor(Palette.OUTLINE);
            g.fillRect(sx + 4, my, 6, 3);
            g.setColor(on ? Palette.STEAM : Palette.TEXT_GOLD);
            g.fillRect(sx + 5, my + 1, 4, 1);

            // Center elemental gauge window (dark -> red-hot -> cyan/white steam!)
            g.setColor(Palette.OUTLINE);
            g.fillRect(sx + 4, my + 5, 6, 6);
            Color gauge = on ? Palette.WATER_SPLASH : (preheated ? Palette.FIRE_GOLD : new Color(0x2D3C47));
            g.setColor(gauge);
            g.fillRect(sx + 5, my + 6, 4, 4);
        }

        if (preheated && !on) {
            int pulse = ((int) (animTime * 12) % 2 == 0) ? 1 : 0;
            g.setColor(new Color(255, 110, 35, 95));
            g.fillRect(sx - 1 - pulse, my + 1 - pulse, 16 + pulse * 2, 13 + pulse);
            renderTimerBarCustom(g, sx, my - 4, preheatTimer / BOILER_PREHEAT_SECONDS, Palette.FIRE_ORANGE);
        } else if (on) {
            // Continuous celebratory pixel steam puffs rising from the locked Vapor Machine!
            int puff = (int) ((animTime * 14) % 7);
            g.setColor(new Color(235, 250, 255, 205));
            g.fillRect(sx + 4, my - 4 - puff, 6, 4);
            g.setColor(Color.WHITE);
            g.fillRect(sx + 5, my - 3 - puff, 4, 2);
        }
    }

    private void renderTimerBarCustom(Graphics2D g, int sx, int sy, double ratio, Color fillColor) {
        double clamped = Math.max(0.0, Math.min(1.0, ratio));
        int barW = 12;
        g.setColor(Palette.OUTLINE);
        g.fillRect(sx + 1, sy, barW + 2, 3);
        g.setColor(clamped <= 0.25 ? Palette.TEXT_CORAL : fillColor);
        g.fillRect(sx + 2, sy + 1, (int) Math.round(barW * clamped), 1);
    }
}
