package com.acornhop.entity;

import com.acornhop.core.ElementType;
import com.acornhop.gfx.SpriteBank;

import java.awt.Color;
import java.awt.Graphics2D;

/**
 * Unified interactive forest Light Pole & Respawn Checkpoint:
 *  - Starts LIT and periodically attracts & spawns wild bugs (Hoppers, Flyers, or Water Spiders).
 *  - More lit Light Poles = more active spawners & faster bug spawns across the stage.
 *  - Frog's Water Shot turns a Light Pole OFF (stops its spawns; turn ALL off to unlock the Cozy Cabin!).
 *  - Fox's Fireball turns an unlit Light Pole BACK ON (spawns a fresh bug quickly if you need an ally!).
 *  - Reaching or dousing a Light Pole also saves your respawn checkpoint right there!
 */
public final class LightPole extends Entity {

    private static final double BASE_SPAWN_INTERVAL = 6.2;
    private static final double RELIGHT_FIRST_SPAWN_DELAY = 1.25;

    private final Critter.Variant spawnVariant;
    private boolean lit = true;
    private boolean checkpointSaved;
    private double glowTime;
    private double spawnTimer;
    private int spawnCounter;

    public LightPole(double x, double y) {
        this(x, y, Critter.Variant.HOPPER);
    }

    public LightPole(double x, double y, Critter.Variant spawnVariant) {
        super(x, y, 16, 16);
        this.spawnVariant = spawnVariant;
        this.spawnTimer = 2.0 + ((x * 0.017) % 2.8);
    }

    public LightPole copy() {
        return new LightPole(x, y, spawnVariant);
    }

    public boolean isLit() { return lit; }
    public boolean isCheckpointSaved() { return checkpointSaved; }
    public void markCheckpointSaved() { this.checkpointSaved = true; }
    public Critter.Variant getSpawnVariant() { return spawnVariant; }

    /** Douses this Light Pole with Water! Returns true if it was lit and just turned off. */
    public boolean turnOff() {
        if (!lit) {
            return false;
        }
        lit = false;
        return true;
    }

    /** Re-lights this Light Pole with Fire! Returns true if it was off and just turned on. */
    public boolean turnOn() {
        if (lit) {
            return false;
        }
        lit = true;
        spawnTimer = RELIGHT_FIRST_SPAWN_DELAY;
        return true;
    }

    /**
     * Advances animation and bug-spawning timer.
     * Returns a newly spawned wild {@link Critter} when ready (only while LIT and under cap),
     * or {@code null} otherwise.
     */
    public Critter updateAndMaybeSpawn(double dt, int totalLitPoles, boolean underWildCap) {
        glowTime += dt;
        if (!lit) {
            return null;
        }
        spawnTimer -= dt;
        if (spawnTimer <= 0) {
            double interval = Math.max(3.8, BASE_SPAWN_INTERVAL - totalLitPoles * 0.45);
            spawnTimer = interval;
            if (!underWildCap) {
                return null;
            }
            ElementType elem = pickSpawnElement();
            spawnCounter++;
            double sx = x + 1;
            double sy = (spawnVariant == Critter.Variant.FLYER) ? Math.max(16, y - 14) : (y + 4);
            return new Critter(sx, sy, spawnVariant, elem);
        }
        return null;
    }

    private ElementType pickSpawnElement() {
        if (spawnVariant == Critter.Variant.WATER_STRIDER) {
            return ElementType.WATER;
        }
        ElementType[] cycle = {ElementType.GRASS, ElementType.FIRE, ElementType.WATER};
        return cycle[spawnCounter % cycle.length];
    }

    public void render(Graphics2D g, SpriteBank sprites, int camX, int camY) {
        int drawX = (int) Math.round(x) - camX;
        int drawY = (int) Math.round(y) - camY;

        if (lit) {
            double pulse = 0.7 + 0.3 * Math.sin(glowTime * 4.5);
            int r = (int) (24 + pulse * 6);
            g.setColor(new Color(255, 224, 102, (int) (85 * pulse)));
            g.fillOval(drawX + 8 - r / 2, drawY + 5 - r / 2, r, r);
            g.drawImage(sprites.lightPoleOn.image(), drawX, drawY, null);
        } else {
            g.drawImage(sprites.lightPoleOff.image(), drawX, drawY, null);
        }
    }
}
