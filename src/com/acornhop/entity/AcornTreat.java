package com.acornhop.entity;

import com.acornhop.gfx.Palette;
import com.acornhop.gfx.SpriteBank;

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.util.List;
import java.util.Random;

/**
 * A golden acorn tossed exclusively by Pip the Fox in a cozy parabolic arc toward a damaged
 * or exhausted tamed Robo-Bug ally to restore +1 Ally HP & stamina with a happy chirp!
 */
public final class AcornTreat extends Entity {

    private static final double FLIGHT_DURATION = 0.28;
    private static final double ARC_HEIGHT_PX = 20.0;

    private final double startX;
    private final double startY;
    private final Critter target;

    private double elapsed;
    private double trailTimer;
    private double spinAngle;

    public AcornTreat(double startX, double startY, Critter target) {
        super(startX, startY, 7, 7);
        this.startX = startX;
        this.startY = startY;
        this.target = target;
    }

    public Critter getTarget() {
        return target;
    }

    /**
     * Advances the tossed acorn along its arc toward the target ally.
     * Returns {@code true} on the exact frame the acorn arrives and feeds the ally!
     */
    public boolean update(double dt, List<Particle> particles, Random rng) {
        if (!active) {
            return false;
        }
        if (target == null || !target.isActive() || !target.isTamed()) {
            active = false;
            return false;
        }

        elapsed += dt;
        spinAngle += dt * 16.0;
        double t = Math.min(1.0, elapsed / FLIGHT_DURATION);

        double endX = target.getCenterX() - 3.5;
        double endY = target.getCenterY() - 3.5;
        double arcLift = Math.sin(t * Math.PI) * ARC_HEIGHT_PX;
        this.x = startX + (endX - startX) * t;
        this.y = startY + (endY - startY) * t - arcLift;

        trailTimer += dt;
        if (trailTimer >= 0.05) {
            trailTimer = 0;
            particles.add(new Particle(
                getCenterX(),
                getCenterY(),
                (rng.nextDouble() - 0.5) * 16,
                -10 - rng.nextDouble() * 14,
                30,
                0.22,
                2,
                rng.nextBoolean() ? Palette.SPARKLE_GOLD : Palette.TAME_PINK
            ));
        }

        if (t >= 1.0) {
            active = false;
            return true;
        }
        return false;
    }

    public void render(Graphics2D g, SpriteBank sprites, int camX, int camY) {
        if (!active) {
            return;
        }
        int drawX = (int) Math.round(x) - camX;
        int drawY = (int) Math.round(y) - camY;
        AffineTransform prev = g.getTransform();
        g.rotate(spinAngle, drawX + 3.5, drawY + 3.5);
        g.drawImage(sprites.miniAcorn.image(), drawX, drawY, null);
        g.setTransform(prev);
    }
}
