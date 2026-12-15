package com.acornhop.gfx;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.Map;

/**
 * Immutable pixel-art sprite built from an ASCII grid and color legend.
 * Caches a horizontally flipped copy so facing left/right costs zero runtime allocations.
 *
 * Pattern: Flyweight / Pre-baked Sprite Cache.
 */
public final class PixelSprite {

    private final BufferedImage normal;
    private final BufferedImage flipped;
    private final int width;
    private final int height;

    public PixelSprite(String[] rows, Map<Character, Color> colors) {
        this.height = rows.length;
        this.width = rows[0].length();
        this.normal = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        this.flipped = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);

        for (int y = 0; y < height; y++) {
            String row = rows[y];
            for (int x = 0; x < width && x < row.length(); x++) {
                char key = row.charAt(x);
                if (key == '.' || key == ' ') {
                    continue;
                }
                Color c = colors.get(key);
                if (c != null) {
                    int argb = c.getRGB();
                    normal.setRGB(x, y, argb);
                    flipped.setRGB(width - 1 - x, y, argb);
                }
            }
        }
    }

    public BufferedImage image(boolean facingLeft) {
        return facingLeft ? flipped : normal;
    }

    public BufferedImage image() {
        return normal;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }
}
