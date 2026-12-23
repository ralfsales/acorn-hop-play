package com.acornhop.entity;

import com.acornhop.core.ElementType;
import com.acornhop.core.TamingStats;
import com.acornhop.gfx.Palette;
import com.acornhop.gfx.PixelSprite;
import com.acornhop.gfx.SpriteBank;
import com.acornhop.world.TileMap;

import java.awt.Color;
import java.awt.Graphics2D;
import java.util.List;
import java.util.Random;

/**
 * Elemental & Taming projectiles supporting full 4-way aiming:
 *  - Horizontal (default):
 *      * Elemental Tap  -> Short cozy arc (half the old water arc length)
 *      * Elemental Hold -> Fast straight horizontal shot
 *  - Hold Up + Shoot   -> Fires straight UP
 *  - Hold Down + Shoot -> Fires straight DOWN
 */
public final class Projectile extends Entity {

    public enum Kind {
        FIREBALL(ElementType.FIRE),
        TAMING_ORB(null),
        WATER_SHOT(ElementType.WATER),
        VINE_SHOT(ElementType.GRASS);

        private final ElementType element;

        Kind(ElementType element) {
            this.element = element;
        }

        public ElementType element() { return element; }
    }

    public record TileReaction(TileMap.Reaction reaction, double worldX, double worldY) {
        public static final TileReaction NONE = new TileReaction(TileMap.Reaction.NONE, 0, 0);
    }

    // Short horizontal lobbed arc that can still fall far down onto lower platforms!
    private static final double ARC_SPEED = 85.0;
    private static final double ARC_INIT_VY = -44.0;
    private static final double ARC_GRAVITY = 520.0;
    private static final double ARC_MAX_RANGE = 190.0;

    // Straight held shot & Up/Down vertical shots (kept compact as before)
    private static final double STRAIGHT_SPEED = 205.0;
    private static final double STRAIGHT_MAX_RANGE = 78.0;
    private static final double VERTICAL_TAP_RANGE = 56.0;

    public static final double VINE_WRAP_DURATION = 3.8;

    private final Kind kind;
    private final boolean facingLeft;
    private final boolean arcMode;
    private final boolean vertical;
    private final double maxRangePx;
    private final int power;

    private double distanceTraveled;
    private double animTime;
    private double trailTimer;
    private boolean hitWall;

    private Projectile(
        double x,
        double y,
        Kind kind,
        boolean facingLeft,
        boolean arcMode,
        boolean vertical,
        double vx,
        double vy,
        double maxRangePx,
        int power
    ) {
        super(x, y, 8, 8);
        this.kind = kind;
        this.facingLeft = facingLeft;
        this.arcMode = arcMode;
        this.vertical = vertical;
        this.vx = vx;
        this.vy = vy;
        this.maxRangePx = maxRangePx;
        this.power = power;
    }

    /**
     * Creates an elemental shot aimed horizontally ({@code aimY == 0}), UP ({@code aimY < 0}),
     * or DOWN ({@code aimY > 0}).
     */
    private static Projectile createElemental(double x, double y, Kind kind, boolean facingLeft, int aimY, boolean straight) {
        if (aimY != 0) {
            double speed = straight ? STRAIGHT_SPEED : 175.0;
            double range = straight ? STRAIGHT_MAX_RANGE : VERTICAL_TAP_RANGE;
            return new Projectile(x, y, kind, facingLeft, false, true, 0.0, aimY * speed, range, 1);
        }
        if (straight) {
            double dirX = facingLeft ? -1.0 : 1.0;
            return new Projectile(x, y, kind, facingLeft, false, false, dirX * STRAIGHT_SPEED, 0.0, STRAIGHT_MAX_RANGE, 1);
        }
        double dirX = facingLeft ? -1.0 : 1.0;
        return new Projectile(x, y, kind, facingLeft, true, false, dirX * ARC_SPEED, ARC_INIT_VY, ARC_MAX_RANGE, 1);
    }

    public static Projectile createFireball(double x, double y, boolean facingLeft, int aimY, boolean straight) {
        return createElemental(x, y, Kind.FIREBALL, facingLeft, aimY, straight);
    }

    public static Projectile createWaterShot(double x, double y, boolean facingLeft, int aimY, boolean straight) {
        return createElemental(x, y, Kind.WATER_SHOT, facingLeft, aimY, straight);
    }

    public static Projectile createVineShot(double x, double y, boolean facingLeft, int aimY, boolean straight) {
        return createElemental(x, y, Kind.VINE_SHOT, facingLeft, aimY, straight);
    }

    public static Projectile createTamingOrb(double x, double y, boolean facingLeft, int aimY) {
        if (aimY != 0) {
            return new Projectile(
                x, y,
                Kind.TAMING_ORB,
                facingLeft,
                false,
                true,
                0.0,
                aimY * TamingStats.BASE_ORB_SPEED,
                TamingStats.BASE_ORB_RANGE_PX,
                TamingStats.BASE_TAME_POWER
            );
        }
        double dirX = facingLeft ? -1.0 : 1.0;
        return new Projectile(
            x, y,
            Kind.TAMING_ORB,
            facingLeft,
            false,
            false,
            dirX * TamingStats.BASE_ORB_SPEED,
            0.0,
            TamingStats.BASE_ORB_RANGE_PX,
            TamingStats.BASE_TAME_POWER
        );
    }

    public TileReaction update(double dt, TileMap map, List<Particle> particles, Random rng) {
        if (!active) {
            return TileReaction.NONE;
        }
        animTime += dt;
        trailTimer += dt;

        double stepX = vx * dt;
        double stepY;
        if (arcMode) {
            vy = Math.min(260.0, vy + ARC_GRAVITY * dt);
            // Gentle air drag while descending keeps horizontal spread tight while falling onto lower platforms!
            if (vy > 40.0) {
                vx *= Math.max(0.0, 1.0 - 2.2 * dt);
            }
            stepY = vy * dt;
        } else if (kind == Kind.TAMING_ORB && !vertical) {
            stepY = Math.sin(animTime * 16.0) * 14.0 * dt;
        } else {
            stepY = vy * dt;
        }

        x += stepX;
        y += stepY;
        distanceTraveled += Math.hypot(stepX, stepY);

        if (trailTimer >= 0.045) {
            trailTimer = 0;
            Color sparkColor = switch (kind) {
                case FIREBALL -> rng.nextBoolean() ? Palette.FIRE_ORANGE : Palette.FIRE_GOLD;
                case TAMING_ORB -> rng.nextBoolean() ? Palette.TAME_VIOLET : Palette.TAME_PINK;
                case WATER_SHOT -> rng.nextBoolean() ? Palette.WATER_SPLASH : Palette.WATER_MINT;
                case VINE_SHOT -> rng.nextBoolean() ? Palette.LEAF_EMERALD : Palette.TEXT_MINT;
            };
            double grav = switch (kind) {
                case FIREBALL -> -18;
                case WATER_SHOT -> 65;
                case VINE_SHOT -> 25;
                case TAMING_ORB -> 0;
            };
            particles.add(new Particle(
                getCenterX() + (rng.nextDouble() - 0.5) * 3,
                getCenterY() + (rng.nextDouble() - 0.5) * 3,
                -vx * 0.12 + (rng.nextDouble() - 0.5) * 18,
                -vy * 0.12 + (rng.nextDouble() - 0.5) * 18,
                grav,
                0.22 + rng.nextDouble() * 0.12,
                rng.nextBoolean() ? 2 : 1,
                sparkColor
            ));
        }

        int centerCol = (int) Math.floor(getCenterX() / TileMap.TILE_SIZE);
        int centerRow = (int) Math.floor(getCenterY() / TileMap.TILE_SIZE);

        // 1. Check elemental scenery reactions first (Bush, Fire, Magma, Water, Ice, Stone!)
        if (kind.element() != null) {
            TileMap.ReactionOutcome outcome = map.reactToElementWithTarget(centerCol, centerRow, kind.element());
            if (outcome.reaction() != TileMap.Reaction.NONE) {
                active = false;
                double rx = outcome.col() * TileMap.TILE_SIZE + 8;
                double ry = outcome.row() * TileMap.TILE_SIZE + 8;
                return new TileReaction(outcome.reaction(), rx, ry);
            }
        }

        // 2. Solid tile impact check (Iron Grates let elemental shots pass right through!)
        if (map.blocksProjectileAt(centerCol, centerRow)) {
            active = false;
            hitWall = true;
            return TileReaction.NONE;
        }

        if (distanceTraveled >= maxRangePx || y < -16 || y > map.getHeightPx() + 16) {
            active = false;
        }
        return TileReaction.NONE;
    }

    public void consumeHit() {
        active = false;
    }

    public void render(Graphics2D g, SpriteBank sprites, int camX, int camY) {
        if (!active) {
            return;
        }
        int cx = (int) Math.round(getCenterX()) - camX;
        int cy = (int) Math.round(getCenterY()) - camY;
        boolean altFrame = ((int) (animTime * 14) % 2) == 1;

        switch (kind) {
            case FIREBALL -> {
                g.setColor(new Color(255, 130, 40, 85));
                g.fillOval(cx - 6, cy - 6, 12, 12);
                PixelSprite sprite = altFrame ? sprites.fireball1 : sprites.fireball0;
                g.drawImage(sprite.image(facingLeft), cx - 5, cy - 5, null);
            }
            case TAMING_ORB -> {
                g.setColor(new Color(204, 122, 255, 90));
                g.fillOval(cx - 7, cy - 7, 14, 14);
                PixelSprite sprite = altFrame ? sprites.tameOrb1 : sprites.tameOrb0;
                g.drawImage(sprite.image(facingLeft), cx - 5, cy - 5, null);
            }
            case WATER_SHOT -> {
                g.setColor(new Color(77, 225, 232, 95));
                g.fillOval(cx - 6, cy - 6, 12, 12);
                PixelSprite sprite = altFrame ? sprites.waterShot1 : sprites.waterShot0;
                g.drawImage(sprite.image(facingLeft), cx - 5, cy - 5, null);
            }
            case VINE_SHOT -> {
                g.setColor(new Color(102, 215, 120, 90));
                g.fillOval(cx - 6, cy - 6, 12, 12);
                PixelSprite sprite = altFrame ? sprites.vineShot1 : sprites.vineShot0;
                g.drawImage(sprite.image(facingLeft), cx - 5, cy - 5, null);
            }
        }
    }

    public Kind getKind() { return kind; }
    public ElementType getElement() { return kind.element(); }
    public boolean isArcMode() { return arcMode; }
    public boolean isVertical() { return vertical; }
    public int getPower() { return power; }
    public boolean didHitWall() { return hitWall; }
}
