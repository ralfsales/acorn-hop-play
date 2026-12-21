package com.acornhop.entity;

import com.acornhop.gfx.PixelSprite;
import com.acornhop.gfx.SpriteBank;

import java.awt.Color;
import java.awt.Graphics2D;

/**
 * Collectible Golden Acorns, rare glowing Firefly Jars, and violet Taming Crystals.
 */
public final class Collectible extends Entity {

    public enum Type {
        ACORN,
        FIREFLY_JAR,
        TAMING_CRYSTAL,
        HEART_HEAL,
        EXTRA_LIFE
    }

    private final Type type;
    private final double baseY;
    private double animTime;

    public Collectible(double x, double y, Type type) {
        super(
            x, y,
            type == Type.EXTRA_LIFE ? 8 : (type == Type.ACORN ? 12 : 14),
            type == Type.EXTRA_LIFE ? 8 : (type == Type.ACORN ? 12 : 14)
        );
        this.type = type;
        this.baseY = y;
        this.animTime = (x * 0.05);
    }

    public Collectible copy() {
        return new Collectible(x, baseY, type);
    }

    public Type getType() {
        return type;
    }

    public void update(double dt) {
        if (!active) {
            return;
        }
        animTime += dt;
        y = baseY + Math.sin(animTime * 3.6) * 2.2;
    }

    public void render(Graphics2D g, SpriteBank sprites, int camX, int camY) {
        if (!active) {
            return;
        }
        int drawX = (int) Math.round(x) - camX - 1;
        int drawY = (int) Math.round(y) - camY - 1;

        switch (type) {
            case FIREFLY_JAR -> {
                double pulse = 0.65 + 0.35 * Math.sin(animTime * 5.0);
                int glowSize = (int) (18 + pulse * 4);
                g.setColor(new Color(245, 255, 130, (int) (65 * pulse)));
                g.fillOval(drawX + 8 - glowSize / 2, drawY + 8 - glowSize / 2, glowSize, glowSize);

                PixelSprite sprite = ((int) (animTime * 5) % 2 == 0) ? sprites.fireflyJar0 : sprites.fireflyJar1;
                g.drawImage(sprite.image(), drawX, drawY, null);
            }
            case TAMING_CRYSTAL -> {
                double pulse = 0.6 + 0.4 * Math.sin(animTime * 5.8);
                int glowSize = (int) (16 + pulse * 5);
                g.setColor(new Color(195, 118, 255, (int) (85 * pulse)));
                g.fillOval(drawX + 8 - glowSize / 2, drawY + 7 - glowSize / 2, glowSize, glowSize);
                g.drawImage(sprites.tamingCrystal.image(), drawX, drawY, null);
            }
            case HEART_HEAL -> {
                double pulse = 0.6 + 0.4 * Math.sin(animTime * 6.0);
                int glowSize = (int) (16 + pulse * 4);
                g.setColor(new Color(255, 95, 115, (int) (80 * pulse)));
                g.fillOval(drawX + 8 - glowSize / 2, drawY + 8 - glowSize / 2, glowSize, glowSize);
                g.drawImage(sprites.heartPickup.image(), drawX, drawY, null);
            }
            case EXTRA_LIFE -> {
                int ox = (int) Math.round(x) - camX;
                int oy = (int) Math.round(y) - camY;
                double pulse = 0.55 + 0.45 * Math.sin(animTime * 7.2);
                int glowSize = (int) (10 + pulse * 3);
                g.setColor(new Color(220, 240, 255, (int) (105 * pulse)));
                g.fillOval(ox + 4 - glowSize / 2, oy + 4 - glowSize / 2, glowSize, glowSize);
                g.drawImage(sprites.extraLife.image(), ox, oy, null);
                // Delicate shimmering white-silver twinkle glint!
                if (((int) (animTime * 8.0) % 2) == 0) {
                    int sx = ox + 2 + (int) Math.round(Math.sin(animTime * 3.5) * 2.0);
                    int sy = oy + 2;
                    g.setColor(new Color(255, 255, 255, 235));
                    g.fillRect(sx - 1, sy, 3, 1);
                    g.fillRect(sx, sy - 1, 1, 3);
                }
            }
            case ACORN -> {
                g.setColor(new Color(255, 229, 92, 42));
                g.fillOval(drawX + 1, drawY + 2, 12, 12);
                g.drawImage(sprites.acorn.image(), drawX - 1, drawY, null);
            }
        }
    }
}
