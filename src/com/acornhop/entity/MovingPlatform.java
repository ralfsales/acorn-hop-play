package com.acornhop.entity;

import com.acornhop.gfx.Palette;
import com.acornhop.gfx.SpriteBank;

import java.awt.Color;
import java.awt.Graphics2D;

/**
 * A cozy sky-island platform that glides smoothly sideways along a visible air-rail.
 * Acts as a one-way landing surface (jump up through it, land cleanly on top) and
 * carries the hero horizontally via {@link #getDeltaX()}.
 */
public final class MovingPlatform extends Entity {

    public static final int DEFAULT_WIDTH = 32;
    public static final int DEFAULT_HEIGHT = 10;

    private static final double END_PAUSE_SECONDS = 0.22;

    private final double minX;
    private final double maxX;
    private final double speed;
    private int direction; // +1 right, -1 left
    private double pauseTimer;
    private double deltaX;
    private double animTime;

    public MovingPlatform(double startX, double y, double minX, double maxX, double speed, int initialDirection) {
        super(startX, y, DEFAULT_WIDTH, DEFAULT_HEIGHT);
        this.minX = Math.min(minX, maxX);
        this.maxX = Math.max(minX, maxX);
        this.speed = Math.abs(speed);
        this.direction = initialDirection >= 0 ? 1 : -1;
        this.x = Math.max(this.minX, Math.min(this.maxX, startX));
    }

    public MovingPlatform copy() {
        return new MovingPlatform(x, y, minX, maxX, speed, direction);
    }

    public void update(double dt) {
        animTime += dt;
        double prevX = x;

        if (minX >= maxX - 0.5 || speed <= 0) {
            deltaX = 0;
            return;
        }

        if (pauseTimer > 0) {
            pauseTimer = Math.max(0, pauseTimer - dt);
            deltaX = 0;
            return;
        }

        x += direction * speed * dt;
        if (x <= minX) {
            x = minX;
            direction = 1;
            pauseTimer = END_PAUSE_SECONDS;
        } else if (x >= maxX) {
            x = maxX;
            direction = -1;
            pauseTimer = END_PAUSE_SECONDS;
        }
        deltaX = x - prevX;
    }

    public double getDeltaX() { return deltaX; }
    public double getMinX() { return minX; }
    public double getMaxX() { return maxX; }
    public int getDirection() { return direction; }

    public void render(Graphics2D g, SpriteBank sprites, int camX, int camY) {
        int railY = (int) Math.round(y + 5) - camY;
        int railStartX = (int) Math.round(minX + width * 0.5) - camX;
        int railEndX = (int) Math.round(maxX + width * 0.5) - camX;

        // Subtle dotted sky-rail & golden end pegs so players can read the full travel path
        g.setColor(new Color(255, 253, 245, 95));
        for (int rx = railStartX; rx <= railEndX; rx += 5) {
            g.fillRect(rx, railY, 2, 1);
        }
        g.setColor(Palette.TEXT_GOLD);
        g.fillRect(railStartX - 1, railY - 1, 3, 3);
        g.fillRect(railEndX - 1, railY - 1, 3, 3);

        int drawX = (int) Math.round(x) - camX;
        int drawY = (int) Math.round(y) - camY;

        // Soft pulsing breeze glow under the two wind crystals
        int glowAlpha = 60 + (int) (Math.sin(animTime * 7.0) * 28);
        g.setColor(new Color(112, 214, 255, Math.max(25, Math.min(115, glowAlpha))));
        g.fillOval(drawX + 6, drawY + 7, 6, 4);
        g.fillOval(drawX + (int) width - 12, drawY + 7, 6, 4);

        g.drawImage(sprites.movingPlatform.image(false), drawX, drawY, null);
    }
}
