package com.acornhop.entity;

import java.awt.geom.Rectangle2D;

/**
 * Base class for moving/interactive entities in the world.
 * Stores position, velocity, AABB hitbox size, and active lifecycle flag.
 */
public abstract class Entity {

    protected double x;
    protected double y;
    protected double vx;
    protected double vy;
    protected final double width;
    protected final double height;
    protected boolean active = true;

    protected Entity(double x, double y, double width, double height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    public Rectangle2D.Double getBounds() {
        return new Rectangle2D.Double(x, y, width, height);
    }

    public boolean intersects(Entity other) {
        return active && other.active
            && x < other.x + other.width
            && x + width > other.x
            && y < other.y + other.height
            && y + height > other.y;
    }

    public double getX() { return x; }
    public double getY() { return y; }
    public double getCenterX() { return x + width * 0.5; }
    public double getCenterY() { return y + height * 0.5; }
    public double getWidth() { return width; }
    public double getHeight() { return height; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
