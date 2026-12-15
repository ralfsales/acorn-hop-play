package com.acornhop.entity;

import com.acornhop.gfx.Palette;
import com.acornhop.gfx.SpriteBank;

import java.awt.Color;
import java.awt.Graphics2D;

/**
 * Interactive floating Sky Cloud!
 *  - Normally drifts gently across the sky (intangible).
 *  - When hit by Bramble the Frog's Grass Vine Shot, emerald vines wrap snugly around it,
 *    holding it completely still as a solid one-way cloud platform for 9 seconds so you can
 *    reach secret sky perches packed with bonus items!
 *  - Fox's Fireball can also burn the vines back off if desired.
 */
public final class SkyCloud extends Entity {

    public static final double VINE_HOLD_DURATION = 9.0;
    private static final double DRIFT_SPEED = 18.0;
    private static final double DRIFT_HALF_SPAN = 34.0;

    private final double originX;
    private final double originY;
    private boolean movingRight = true;
    private double animTime;
    private double vineHoldTimer;

    public SkyCloud(double x, double y) {
        super(x, y, 32, 10);
        this.originX = x;
        this.originY = y;
        this.animTime = (x * 0.04);
    }

    public SkyCloud copy() {
        return new SkyCloud(originX, originY);
    }

    public boolean isSolidPlatform() {
        return vineHoldTimer > 0;
    }

    public double getVineHoldTimer() {
        return vineHoldTimer;
    }

    /** Anchors this cloud still as a vine-wrapped solid one-way platform! */
    public void wrapWithVines() {
        this.vineHoldTimer = VINE_HOLD_DURATION;
    }

    /** Releases vines early (e.g., if burned by Fox's Fireball). */
    public boolean burnVines() {
        if (vineHoldTimer <= 0) {
            return false;
        }
        vineHoldTimer = 0;
        return true;
    }

    public void update(double dt) {
        animTime += dt;
        if (vineHoldTimer > 0) {
            vineHoldTimer = Math.max(0, vineHoldTimer - dt);
            return; // Held completely still while wrapped by vines!
        }

        double dir = movingRight ? 1.0 : -1.0;
        x += dir * DRIFT_SPEED * dt;
        if (x > originX + DRIFT_HALF_SPAN) {
            x = originX + DRIFT_HALF_SPAN;
            movingRight = false;
        } else if (x < originX - DRIFT_HALF_SPAN) {
            x = originX - DRIFT_HALF_SPAN;
            movingRight = true;
        }
        y = originY + Math.sin(animTime * 2.2) * 1.8;
    }

    public void render(Graphics2D g, SpriteBank sprites, int camX, int camY) {
        int drawX = (int) Math.round(x) - camX;
        int drawY = (int) Math.round(y) - camY - 1;

        if (isSolidPlatform()) {
            // Subtle flicker in the last 1.5s to warn that vines are loosening
            boolean warningFlicker = vineHoldTimer < 1.5 && ((int) (animTime * 14) % 2 == 1);
            if (!warningFlicker) {
                g.setColor(new Color(102, 215, 120, 48));
                g.fillOval(drawX - 2, drawY - 1, 36, 14);
            }
            g.drawImage(
                warningFlicker ? sprites.cloudFree.image() : sprites.cloudWrapped.image(),
                drawX, drawY, null
            );

            // Crisp emerald remaining-time bar underneath the anchored cloud
            int barW = (int) Math.max(2, Math.round(24.0 * (vineHoldTimer / VINE_HOLD_DURATION)));
            g.setColor(Palette.OUTLINE);
            g.fillRect(drawX + 3, drawY + 12, 26, 3);
            g.setColor(vineHoldTimer < 1.8 ? Palette.TEXT_GOLD : Palette.LEAF_EMERALD);
            g.fillRect(drawX + 4, drawY + 13, barW, 1);
        } else {
            g.drawImage(sprites.cloudFree.image(), drawX, drawY, null);
        }
    }
}
