package com.acornhop.entity;

import com.acornhop.gfx.Palette;

import java.awt.Color;
import java.awt.Graphics2D;
import java.util.List;
import java.util.Random;

/**
 * Lightweight cozy pixel particle for dust puffs, golden sparkles, leaves, and bursts.
 */
public final class Particle {

    private double x;
    private double y;
    private double vx;
    private double vy;
    private double gravity;
    private double life;
    private final double maxLife;
    private final int size;
    private final Color color;

    public Particle(double x, double y, double vx, double vy, double gravity, double maxLife, int size, Color color) {
        this.x = x;
        this.y = y;
        this.vx = vx;
        this.vy = vy;
        this.gravity = gravity;
        this.life = maxLife;
        this.maxLife = maxLife;
        this.size = size;
        this.color = color;
    }

    public boolean update(double dt) {
        life -= dt;
        if (life <= 0) {
            return false;
        }
        vy += gravity * dt;
        x += vx * dt;
        y += vy * dt;
        return true;
    }

    public void render(Graphics2D g, int camX, int camY) {
        float ratio = (float) Math.max(0.0, Math.min(1.0, life / maxLife));
        int alpha = (int) (color.getAlpha() * ratio);
        g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha));
        g.fillRect((int) Math.round(x) - camX, (int) Math.round(y) - camY, size, size);
    }

    public static void spawnDust(List<Particle> out, Random rng, double x, double y, int count) {
        for (int i = 0; i < count; i++) {
            double vx = (rng.nextDouble() - 0.5) * 44;
            double vy = -12 - rng.nextDouble() * 26;
            out.add(new Particle(x, y, vx, vy, 75, 0.28 + rng.nextDouble() * 0.16, 2, Palette.DUST));
        }
    }

    public static void spawnSparkles(List<Particle> out, Random rng, double x, double y, Color color, int count) {
        for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2 * i) / count + rng.nextDouble() * 0.4;
            double speed = 26 + rng.nextDouble() * 52;
            out.add(new Particle(
                x, y,
                Math.cos(angle) * speed,
                Math.sin(angle) * speed - 18,
                90,
                0.35 + rng.nextDouble() * 0.22,
                rng.nextBoolean() ? 2 : 1,
                color
            ));
        }
    }

    public static void spawnLeaves(List<Particle> out, Random rng, double x, double y, int count) {
        Color[] leafColors = {Palette.LEAF_AMBER, Palette.LEAF_CORAL, Palette.LEAF_EMERALD};
        for (int i = 0; i < count; i++) {
            double vx = (rng.nextDouble() - 0.5) * 70;
            double vy = -40 - rng.nextDouble() * 50;
            Color c = leafColors[rng.nextInt(leafColors.length)];
            out.add(new Particle(x, y, vx, vy, 120, 0.55 + rng.nextDouble() * 0.3, 2, c));
        }
    }
}
