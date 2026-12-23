package com.acornhop.entity;

import com.acornhop.core.ElementType;
import com.acornhop.gfx.Palette;
import com.acornhop.world.TileMap;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.util.List;

/**
 * Flight-proof interactive puzzle switches linked to an Iron-Bar Vault ({@code vaultGroupId}).
 * Every switch linked to the same vault forms an AND-gate: ALL switches in the vault group
 * must be active simultaneously to slam open the linked {@link PuzzleGate} doors!
 *
 * Four switch types:
 *  - {@link Kind#FIRE_BRAZIER}    ('!'): Light with Fox Fire [F] (stays lit 8.0s unless vault unlocks!)
 *  - {@link Kind#CRYO_CRYSTAL}    ('$'): Freeze/spin with Frog Water [F] (stays active 8.0s!)
 *  - {@link Kind#SPROUT_PEDESTAL} ('^'): Bloom with Frog Grass [D] (stays bloomed 8.0s!)
 *  - {@link Kind#PRESSURE_PLATE}  ('_'): Held down by Hero, any Tamed Robo-Bug Ally, or a Rolling Boulder!
 */
public final class PuzzleSwitch extends Entity {

    public enum Kind {
        FIRE_BRAZIER(ElementType.FIRE, "Fire Brazier", "Light with Fox Fire [F]!"),
        CRYO_CRYSTAL(ElementType.WATER, "Cryo Crystal", "Freeze with Frog Water [F]!"),
        SPROUT_PEDESTAL(ElementType.GRASS, "Sprout Pedestal", "Bloom with Frog Grass [D]!"),
        STEAM_BOILER(ElementType.WATER, "Steam Boiler", "Heat w/ Fox Fire [F], then splash Frog Water [F]!"),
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
    public static final double BOILER_PREHEAT_SECONDS = 9.0;
    private static final double PLATE_GRACE_SECONDS = 0.35;

    private final Kind kind;
    private final int tileCol;
    private final int tileRow;
    private int vaultGroupId;

    private boolean activated;
    private boolean preheated; // For STEAM_BOILER: Step 1 Fox Fire heated, ready for Step 2 Frog Water!
    private boolean lockedSolved;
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
        return new PuzzleSwitch(tileCol, tileRow, kind, vaultGroupId);
    }

    public Kind getKind() { return kind; }
    public int getTileCol() { return tileCol; }
    public int getTileRow() { return tileRow; }
    public int getVaultGroupId() { return vaultGroupId; }
    public void setVaultGroupId(int id) { this.vaultGroupId = id; }
    public boolean isActivated() { return activated || lockedSolved; }
    public boolean isPreheated() { return preheated && !activated && !lockedSolved; }
    public boolean isLockedSolved() { return lockedSolved; }

    /** Locks this switch permanently glowing gold once its linked Iron-Bar Vault opens! */
    public void lockSolved() {
        this.lockedSolved = true;
        this.activated = true;
        this.preheated = false;
        this.holdTimer = ELEMENTAL_HOLD_SECONDS;
    }

    /**
     * Attempts to activate an elemental switch via a Hero projectile.
     * Returns true if the switch transitioned to active (or preheated for STEAM_BOILER).
     */
    public boolean tryActivateByElement(ElementType element) {
        if (lockedSolved || kind == Kind.PRESSURE_PLATE || element == null) {
            return false;
        }
        if (kind == Kind.STEAM_BOILER) {
            if (element == ElementType.FIRE) {
                if (!activated) {
                    boolean newlyHeated = !preheated;
                    preheated = true;
                    preheatTimer = BOILER_PREHEAT_SECONDS;
                    return newlyHeated;
                }
                return false;
            }
            if (element == ElementType.WATER && preheated) {
                preheated = false;
                preheatTimer = 0;
                boolean newlyActivated = !activated;
                activated = true;
                holdTimer = ELEMENTAL_HOLD_SECONDS + 2.0;
                return newlyActivated;
            }
            return false;
        }
        if (element == kind.requiredElement()) {
            boolean newlyActivated = !activated;
            activated = true;
            holdTimer = ELEMENTAL_HOLD_SECONDS;
            return newlyActivated;
        }
        // Opposing element cancels an active elemental switch (e.g. Water douses Fire Brazier)
        if (activated && element.isStrongAgainst(kind.requiredElement())) {
            activated = false;
            holdTimer = 0;
        }
        return false;
    }

    /**
     * Updates countdown timers (for elemental switches) or weight detection (for pressure plates).
     * Returns true if a Pressure Plate JUST became pressed on this frame!
     */
    public boolean update(double dt, Player player, List<Critter> critters, List<RollingBoulder> boulders) {
        animTime += dt;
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

        if (preheated) {
            preheatTimer -= dt;
            if (preheatTimer <= 0) {
                preheatTimer = 0;
                preheated = false;
            }
        }
        if (activated) {
            holdTimer -= dt;
            if (holdTimer <= 0) {
                holdTimer = 0;
                activated = false;
            }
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

    public void render(Graphics2D g, int camX, int camY) {
        int sx = (int) Math.round(x) - camX;
        int sy = (int) Math.round(y) - camY;
        boolean on = isActivated();

        switch (kind) {
            case PRESSURE_PLATE -> {
                int pressOffset = on ? 2 : 0;
                // Iron base housing
                g.setColor(Palette.OUTLINE);
                g.fillRect(sx - 1, sy + 3, 16, 4);
                g.setColor(new Color(0x5B6E78));
                g.fillRect(sx, sy + 4, 14, 2);
                // Moving top pad (pink/gold glow when weighted!)
                g.setColor(Palette.OUTLINE);
                g.fillRect(sx + 1, sy + pressOffset, 12, 4 - (pressOffset / 2));
                Color pad = lockedSolved ? Palette.TEXT_GOLD : (on ? Palette.TAME_PINK : new Color(0x9EB2BC));
                g.setColor(pad);
                g.fillRect(sx + 2, sy + 1 + pressOffset, 10, 2);
                if (on) {
                    g.setColor(new Color(255, 224, 102, 85));
                    g.fillOval(sx - 1, sy - 2, 16, 6);
                }
            }
            case FIRE_BRAZIER -> {
                // Iron cauldron pedestal
                g.setColor(Palette.OUTLINE);
                g.fillRoundRect(sx + 1, sy + 5, 12, 9, 3, 3);
                g.setColor(new Color(0x455863));
                g.fillRect(sx + 2, sy + 6, 10, 7);
                g.setColor(new Color(0x9EB2BC));
                g.fillRect(sx + 2, sy + 6, 10, 2);
                // Crimson emblem dot
                g.setColor(Palette.FIRE_ORANGE);
                g.fillRect(sx + 6, sy + 9, 2, 2);

                if (on) {
                    int flick = ((int) (animTime * 14) % 2 == 0) ? 1 : 0;
                    g.setColor(new Color(255, 130, 40, 85));
                    g.fillOval(sx - 2, sy - 4 - flick, 18, 14);
                    g.setColor(Palette.FIRE_ORANGE);
                    g.fillOval(sx + 3, sy - 1 - flick, 8, 8);
                    g.setColor(Palette.FIRE_GOLD);
                    g.fillOval(sx + 5, sy + 1 - flick, 4, 5);
                }
                renderTimerBar(g, sx, sy - 4, Palette.FIRE_ORANGE);
            }
            case CRYO_CRYSTAL -> {
                // Iron prism stand
                g.setColor(Palette.OUTLINE);
                g.fillRect(sx + 2, sy + 10, 10, 4);
                g.setColor(new Color(0x5B6E78));
                g.fillRect(sx + 3, sy + 11, 8, 2);
                // Diamond crystal core
                int[] xs = {sx + 7, sx + 12, sx + 7, sx + 2};
                int[] ys = {sy + 1, sy + 6, sy + 11, sy + 6};
                if (on) {
                    g.setColor(new Color(77, 225, 232, 95));
                    g.fillOval(sx - 1, sy - 1, 16, 15);
                }
                g.setColor(Palette.OUTLINE);
                g.fillPolygon(new int[]{sx + 7, sx + 13, sx + 7, sx + 1}, new int[]{sy, sy + 6, sy + 12, sy + 6}, 4);
                g.setColor(on ? Palette.WATER_SPLASH : new Color(0x4E7A94));
                g.fillPolygon(xs, ys, 4);
                g.setColor(on ? Color.WHITE : new Color(0x9BC7DB));
                g.fillRect(sx + 6, sy + 4, 2, 3);
                renderTimerBar(g, sx, sy - 4, Palette.WATER_SPLASH);
            }
            case SPROUT_PEDESTAL -> {
                // Mossy iron planter pot
                g.setColor(Palette.OUTLINE);
                g.fillRect(sx + 2, sy + 7, 10, 7);
                g.setColor(new Color(0x5B6E78));
                g.fillRect(sx + 3, sy + 8, 8, 5);
                g.setColor(Palette.LEAF_EMERALD);
                g.fillRect(sx + 3, sy + 8, 8, 2);
                if (on) {
                    int bob = (int) Math.round(Math.sin(animTime * 6.0));
                    g.setColor(new Color(98, 224, 114, 90));
                    g.fillOval(sx - 1, sy - 2 + bob, 16, 12);
                    g.setColor(Palette.LEAF_EMERALD);
                    g.fillRect(sx + 6, sy + 3, 2, 5);
                    g.setColor(Palette.TEXT_GOLD);
                    g.fillOval(sx + 3, sy - 1 + bob, 8, 6);
                    g.setColor(Palette.TAME_PINK);
                    g.fillOval(sx + 5, sy + 1 + bob, 4, 3);
                } else {
                    // Closed tiny green bud waiting for Frog Grass [D]
                    g.setColor(Palette.OUTLINE);
                    g.fillOval(sx + 4, sy + 3, 6, 5);
                    g.setColor(new Color(0x2F8A47));
                    g.fillOval(sx + 5, sy + 4, 4, 3);
                }
                renderTimerBar(g, sx, sy - 4, Palette.LEAF_EMERALD);
            }
            case STEAM_BOILER -> {
                // Riveted copper/iron steam tank: Step 1 Fox Fire (glows red-hot), Step 2 Frog Water (steam jet!)
                g.setColor(Palette.OUTLINE);
                g.fillRoundRect(sx, sy + 2, 14, 12, 4, 4);
                Color body = on ? Palette.TEXT_GOLD : (preheated ? Palette.FIRE_ORANGE : new Color(0x5B6E78));
                g.setColor(body);
                g.fillRoundRect(sx + 1, sy + 3, 12, 10, 3, 3);
                // Top brass pressure valve
                g.setColor(Palette.OUTLINE);
                g.fillRect(sx + 4, sy, 6, 3);
                g.setColor(on ? Palette.STEAM : Palette.TEXT_GOLD);
                g.fillRect(sx + 5, sy + 1, 4, 1);
                // Center pressure gauge window
                g.setColor(Palette.OUTLINE);
                g.fillOval(sx + 4, sy + 5, 6, 6);
                Color gauge = on ? Palette.WATER_SPLASH : (preheated ? Palette.FIRE_GOLD : new Color(0x2D3C47));
                g.setColor(gauge);
                g.fillOval(sx + 5, sy + 6, 4, 4);
                if (preheated && !on) {
                    int pulse = ((int) (animTime * 12) % 2 == 0) ? 1 : 0;
                    g.setColor(new Color(255, 110, 35, 95));
                    g.fillOval(sx - 2 - pulse, sy + 1 - pulse, 18 + pulse * 2, 14 + pulse * 2);
                    renderTimerBarCustom(g, sx, sy - 4, preheatTimer / BOILER_PREHEAT_SECONDS, Palette.FIRE_ORANGE);
                } else if (on) {
                    int puff = (int) ((animTime * 18) % 6);
                    g.setColor(new Color(235, 250, 255, 190));
                    g.fillOval(sx + 3, sy - 5 - puff, 8, 5);
                    renderTimerBar(g, sx, sy - 4, Palette.WATER_SPLASH);
                }
            }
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

    private void renderTimerBar(Graphics2D g, int sx, int sy, Color fillColor) {
        if (!activated || lockedSolved || kind == Kind.PRESSURE_PLATE) {
            return;
        }
        double ratio = Math.max(0.0, Math.min(1.0, holdTimer / ELEMENTAL_HOLD_SECONDS));
        int barW = 12;
        g.setColor(Palette.OUTLINE);
        g.fillRect(sx + 1, sy, barW + 2, 3);
        g.setColor(ratio <= 0.25 ? Palette.TEXT_CORAL : fillColor);
        g.fillRect(sx + 2, sy + 1, (int) Math.round(barW * ratio), 1);
    }
}
