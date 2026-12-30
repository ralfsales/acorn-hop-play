package com.acornhop.gfx;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Draws the vivid sunlit cozy-forest parallax backdrop:
 * warm sky gradient, pixel sun & clouds, distant rolling hills,
 * layered pine silhouettes, sunlit dappled shafts, and drifting fireflies.
 */
public final class BackgroundRenderer {

    private record Firefly(double x, double y, double phase, double speed, double radius) {}
    private record Star(int x, int y, double phase, int size) {}

    private static final Color RAY_DAY = new Color(255, 250, 210, 28);
    private static final Color RAY_TWILIGHT = new Color(255, 250, 210, 20);
    private static final Color MOON_HALO = new Color(255, 248, 200, 38);
    private static final Color MOON_BODY = new Color(255, 246, 185);
    private static final Color[] FIREFLY_GLOW_PALETTE = new Color[16];
    static {
        for (int i = 0; i < FIREFLY_GLOW_PALETTE.length; i++) {
            int a = 20 + (int) Math.round((130.0 - 20.0) * i / (FIREFLY_GLOW_PALETTE.length - 1));
            FIREFLY_GLOW_PALETTE[i] = new Color(235, 255, 115, a);
        }
    }

    private final List<Firefly> ambientFireflies = new ArrayList<>();
    private final List<Star> stars = new ArrayList<>();
    private final int width;
    private final int height;
    private final int[] hillXs;
    private final int[] hillYs;
    private final Area cachedCrescent;
    private com.acornhop.world.LevelData.Theme cachedSkyTheme;
    private int cachedSkyAltBucket = -1;
    private BufferedImage cachedSkyStrip;
    private double time;

    public BackgroundRenderer(int width, int height) {
        this.width = width;
        this.height = height;
        int hillSamples = (width / 6) + 2;
        this.hillXs = new int[hillSamples + 2];
        this.hillYs = new int[hillSamples + 2];
        Area crescent = new Area(new Ellipse2D.Double(-11, -11, 22, 22));
        crescent.subtract(new Area(new Ellipse2D.Double(-5, -14, 18, 18)));
        this.cachedCrescent = crescent;

        Random rng = new Random(42L);
        for (int i = 0; i < 22; i++) {
            ambientFireflies.add(new Firefly(
                rng.nextDouble() * width,
                28 + rng.nextDouble() * (height - 54),
                rng.nextDouble() * Math.PI * 2,
                0.7 + rng.nextDouble() * 1.1,
                4 + rng.nextDouble() * 7
            ));
        }
        for (int i = 0; i < 38; i++) {
            stars.add(new Star(
                rng.nextInt(width),
                8 + rng.nextInt((int) (height * 0.68)),
                rng.nextDouble() * Math.PI * 2,
                (i % 5 == 0) ? 2 : 1
            ));
        }
    }

    public void update(double dt) {
        time += dt;
    }

    public void render(Graphics2D g, double cameraX, com.acornhop.world.LevelData.Theme theme) {
        render(g, cameraX, 0.0, theme);
    }

    /**
     * Renders the parallax sky & horizon. {@code altitudeRatio} in [0..1] lets high-altitude stages
     * shift deeper into the starry stratosphere while lower cloud layers sink beneath the hero!
     */
    public void render(Graphics2D g, double cameraX, double altitudeRatio, com.acornhop.world.LevelData.Theme theme) {
        double alt = Math.max(0.0, Math.min(1.0, altitudeRatio));
        boolean twilight = theme == com.acornhop.world.LevelData.Theme.TWILIGHT;
        boolean lagoon = theme == com.acornhop.world.LevelData.Theme.LAGOON;
        boolean skyIslands = theme == com.acornhop.world.LevelData.Theme.SKY_ISLANDS;
        boolean highSky = theme == com.acornhop.world.LevelData.Theme.HIGH_SKY;

        // 1. Vivid sky gradient (cached 1xH vertical RGB strip — ~100x faster than software GradientPaint!)
        int altBucket = highSky ? (int) Math.round(alt * 16.0) : 0;
        if (cachedSkyStrip == null || cachedSkyTheme != theme || cachedSkyAltBucket != altBucket) {
            cachedSkyTheme = theme;
            cachedSkyAltBucket = altBucket;
            cachedSkyStrip = bakeSkyStrip(theme, altBucket / 16.0);
        }
        g.drawImage(cachedSkyStrip, 0, 0, width, height, null);

        if (highSky) {
            // Starlit stratosphere: twinkling stars, soft pastel aurora ribbon & golden crescent moon!
            drawStars(g, cameraX * 0.04, alt);
            drawAuroraRibbon(g, cameraX * 0.06, alt);
            drawCrescentMoon(g, width - 58, 30);
        } else {
            // 2. Cozy glowing sun
            int sunX = twilight ? width - 70 : width - 64;
            int sunY = twilight ? 58 : 34;
            g.setColor(Palette.SUN_GLOW);
            g.fillOval(sunX - 24, sunY - 24, 48, 48);
            g.setColor(Palette.SUN_CORE);
            g.fillOval(sunX - 13, sunY - 13, 26, 26);

            // 3. Soft sunlit diagonal god-rays
            g.setColor(twilight ? RAY_TWILIGHT : RAY_DAY);
            for (int i = 0; i < 4; i++) {
                int rayX = (int) (((i * 95 - cameraX * 0.08) % (width + 80)) + (width + 80)) % (width + 80) - 40;
                int[] xs = {rayX, rayX + 22, rayX - 24, rayX - 46};
                int[] ys = {0, 0, height, height};
                g.fillPolygon(xs, ys, 4);
            }
        }

        // 4. Crisp fluffy pixel clouds (higher altitude pushes wispy clouds lower!)
        if (!highSky) {
            drawClouds(g, cameraX * 0.12 + time * 4.5);
        }

        if (highSky) {
            int sinkPx = (int) Math.round(alt * 28.0);
            drawDistantSkyIslets(g, cameraX * 0.18, 96 + sinkPx);
            drawCloudSea(g, cameraX * 0.26 + time * 5.0, height - 30 + sinkPx, new Color(0xB8D8F5), 58);
            drawCloudSea(g, cameraX * 0.42 + time * 8.0, height - 16 + sinkPx, new Color(0xE8F4FF), 44);
        } else if (skyIslands) {
            // High-altitude vista: distant floating mini-islets + billowy sunlit cloud sea below!
            int sinkPx = (int) Math.round(alt * 18.0);
            drawDistantSkyIslets(g, cameraX * 0.22, 78 + sinkPx);
            drawCloudSea(g, cameraX * 0.32 + time * 6.0, height - 28 + sinkPx, new Color(0xDCEFFA), 52);
            drawCloudSea(g, cameraX * 0.48 + time * 9.0, height - 14 + sinkPx, Palette.CLOUD_LIGHT, 40);
        } else {
            // Gently lower treeline & hills as the hero climbs high up mountain paths!
            int hillSink = (int) Math.round(alt * 16.0);
            int pineSink = (int) Math.round(alt * 22.0);
            // 5. Distant rolling forest hills (parallax 0.2)
            Color hillColor = twilight ? new Color(0x3D8B74) : (lagoon ? new Color(0x38B6A8) : Palette.FAR_HILLS);
            drawRollingHills(g, cameraX * 0.20, height - 56 + hillSink, hillColor);

            // 6. Mid-distance pine silhouettes (parallax 0.35)
            Color pineColor = twilight ? new Color(0x27685B) : (lagoon ? new Color(0x238E8A) : Palette.FAR_PINES);
            drawPineLayer(g, cameraX * 0.35, height - 34 + pineSink, pineColor, 26);

            // 7. Near cozy woodland trunks & canopy (parallax 0.55)
            Color nearColor = twilight ? new Color(0x1D5148) : (lagoon ? new Color(0x1E766E) : Palette.MID_TREES);
            drawNearForest(g, cameraX * 0.55, nearColor, pineSink);
        }

        // 8. Ambient glowing fireflies / star-motes drifting gently
        drawAmbientFireflies(g, cameraX * 0.45, twilight || highSky);
    }

    private void drawStars(Graphics2D g, double offset, double alt) {
        double boost = 0.65 + alt * 0.35;
        for (Star s : stars) {
            int sx = (int) (((s.x - offset) % width + width) % width);
            double twinkle = 0.40 + 0.60 * Math.sin(time * 2.8 + s.phase);
            int alpha = Math.max(40, Math.min(255, (int) (235 * twinkle * boost)));
            g.setColor(new Color(255, 250, 215, alpha));
            g.fillRect(sx, s.y, s.size, s.size);
            if (s.size == 2 && twinkle > 0.78) {
                g.setColor(new Color(180, 235, 255, alpha / 2));
                g.fillRect(sx - 1, s.y, 4, 2);
                g.fillRect(sx, s.y - 1, 2, 4);
            }
        }
    }

    private BufferedImage bakeSkyStrip(com.acornhop.world.LevelData.Theme theme, double alt) {
        Color top = switch (theme) {
            case TWILIGHT -> new Color(0x325288);
            case LAGOON -> new Color(0x1FA2FF);
            case SKY_ISLANDS -> new Color(0x2F9BF0);
            case HIGH_SKY -> blendColor(new Color(0x193678), new Color(0x0D153B), alt);
            case SUNLIT -> Palette.SKY_TOP;
        };
        Color mid = switch (theme) {
            case TWILIGHT -> new Color(0x6C91BF);
            case LAGOON -> new Color(0x7DE5ED);
            case SKY_ISLANDS -> new Color(0x8FE3FF);
            case HIGH_SKY -> blendColor(new Color(0x4287DF), new Color(0x243F8E), alt);
            case SUNLIT -> Palette.SKY_MID;
        };
        Color bottom = switch (theme) {
            case TWILIGHT -> new Color(0xFFBE86);
            case LAGOON -> new Color(0xD6FFF6);
            case SKY_ISLANDS -> new Color(0xFFF3D6);
            case HIGH_SKY -> blendColor(new Color(0xFFE9BA), new Color(0x89C6F5), alt);
            case SUNLIT -> Palette.SKY_HORIZON;
        };
        BufferedImage strip = new BufferedImage(1, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D sg = strip.createGraphics();
        int splitY = (int) (height * 0.62);
        sg.setPaint(new GradientPaint(0, 0, top, 0, splitY, mid));
        sg.fillRect(0, 0, 1, splitY);
        sg.setPaint(new GradientPaint(0, splitY, mid, 0, height, bottom));
        sg.fillRect(0, splitY, 1, height - splitY);
        sg.dispose();
        return strip;
    }

    private void drawAuroraRibbon(Graphics2D g, double offset, double alt) {
        int baseAlpha = (int) (26 + alt * 26);
        Color mint = new Color(120, 245, 210, baseAlpha);
        Color violet = new Color(175, 130, 255, Math.max(12, baseAlpha - 10));
        for (int x = 0; x < width; x += 6) {
            double wave = Math.sin((x + offset) * 0.025 + time * 0.7) * 8.0
                + Math.cos((x + offset) * 0.012 - time * 0.4) * 5.0;
            int y = (int) (34 + wave);
            g.setColor(mint);
            g.fillRect(x, y, 6, 10);
            g.setColor(violet);
            g.fillRect(x, y + 6, 6, 8);
        }
    }

    private void drawCrescentMoon(Graphics2D g, int cx, int cy) {
        g.setColor(MOON_HALO);
        g.fillOval(cx - 22, cy - 22, 44, 44);
        g.translate(cx, cy);
        g.setColor(MOON_BODY);
        g.fill(cachedCrescent);
        g.translate(-cx, -cy);
    }

    private static Color blendColor(Color a, Color b, double t) {
        int r = (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t);
        int g = (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t);
        int bl = (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t);
        return new Color(r, g, bl);
    }

    private void drawDistantSkyIslets(Graphics2D g, double offset, int baseY) {
        int spacing = 112;
        int start = -((int) offset % spacing) - spacing;
        int idx = 0;
        for (int x = start; x < width + spacing; x += spacing) {
            int y = baseY + (idx % 3) * 16;
            // Little floating earth underside
            g.setColor(new Color(0x90A4AE));
            g.fillRect(x + 6, y + 6, 22, 6);
            g.fillRect(x + 11, y + 12, 12, 5);
            // Lush distant emerald top + mini tree tuft
            g.setColor(new Color(0x66C798));
            g.fillRect(x + 3, y + 2, 28, 5);
            g.setColor(new Color(0x45A87A));
            g.fillOval(x + 10, y - 9, 14, 13);
            idx++;
        }
    }

    private void drawCloudSea(Graphics2D g, double offset, int baseY, Color color, int spacing) {
        g.setColor(color);
        int start = -((int) offset % spacing) - spacing;
        int idx = 0;
        for (int x = start; x < width + spacing; x += spacing) {
            int puffY = baseY - (idx % 2) * 5;
            g.fillOval(x - 6, puffY, spacing + 14, 30);
            g.fillRect(x, puffY + 14, spacing, height - puffY);
            idx++;
        }
    }

    private void drawClouds(Graphics2D g, double offset) {
        int spacing = 96;
        int start = -((int) offset % spacing) - spacing;
        int idx = 0;
        for (int x = start; x < width + spacing; x += spacing) {
            int y = 20 + (idx % 3) * 14;
            g.setColor(Palette.CLOUD_SHADE);
            g.fillRect(x + 4, y + 7, 36, 5);
            g.setColor(Palette.CLOUD_LIGHT);
            g.fillRect(x + 2, y + 4, 38, 6);
            g.fillRect(x + 8, y, 16, 6);
            g.fillRect(x + 20, y + 2, 14, 5);
            idx++;
        }
    }

    private void drawRollingHills(Graphics2D g, double offset, int baseY, Color color) {
        g.setColor(color);
        int idx = 0;
        for (int x = 0; x <= width; x += 6) {
            double world = x + offset;
            int h = (int) (Math.sin(world * 0.014) * 12 + Math.cos(world * 0.007) * 8);
            hillXs[idx] = x;
            hillYs[idx] = baseY + h;
            idx++;
        }
        hillXs[idx] = width;
        hillYs[idx++] = height;
        hillXs[idx] = 0;
        hillYs[idx++] = height;
        g.fillPolygon(hillXs, hillYs, idx);
    }

    private void drawPineLayer(Graphics2D g, double offset, int baseY, Color color, int spacing) {
        g.setColor(color);
        int start = -((int) offset % spacing) - spacing;
        int i = 0;
        for (int x = start; x < width + spacing; x += spacing) {
            int tall = 26 + ((i * 13) % 18);
            int topY = baseY - tall;
            // Stepped pixel pine tiers
            g.fillRect(x + 8, topY, 4, 5);
            g.fillRect(x + 5, topY + 5, 10, 6);
            g.fillRect(x + 3, topY + 11, 14, 7);
            g.fillRect(x + 1, topY + 18, 18, tall);
            i++;
        }
    }

    private void drawNearForest(Graphics2D g, double offset, Color canopyColor, int verticalOffset) {
        int spacing = 64;
        int start = -((int) offset % spacing) - spacing;
        int idx = 0;
        for (int x = start; x < width + spacing; x += spacing) {
            int trunkW = 8;
            int trunkY = height - 68 - (idx % 2) * 12 + verticalOffset;
            g.setColor(Palette.MID_TRUNK);
            g.fillRect(x + 12, trunkY, trunkW, Math.max(0, height - trunkY));

            g.setColor(canopyColor);
            g.fillOval(x, trunkY - 16, 32, 26);
            g.fillOval(x + 6, trunkY - 24, 22, 20);

            // Soft cozy bush along the bottom edge
            g.setColor(Palette.NEAR_BUSH);
            g.fillOval(x - 10, height - 18 + verticalOffset, 34, 24);
            idx++;
        }
    }

    private void drawAmbientFireflies(Graphics2D g, double offset, boolean twilight) {
        for (Firefly f : ambientFireflies) {
            double fx = ((f.x - offset + Math.sin(time * f.speed + f.phase) * f.radius) % width + width) % width;
            double fy = f.y + Math.cos(time * (f.speed * 0.8) + f.phase) * (f.radius * 0.6);
            double pulse = 0.45 + 0.55 * Math.sin(time * 3.5 + f.phase);

            int alpha = Math.max(20, Math.min(130, (int) ((twilight ? 130 : 80) * pulse)));
            int palIdx = Math.min(FIREFLY_GLOW_PALETTE.length - 1,
                Math.max(0, (int) Math.round((alpha - 20.0) / 110.0 * (FIREFLY_GLOW_PALETTE.length - 1))));
            g.setColor(FIREFLY_GLOW_PALETTE[palIdx]);
            g.fillRect((int) fx - 2, (int) fy - 2, 5, 5);

            g.setColor(Palette.FIREFLY_CORE);
            g.fillRect((int) fx, (int) fy, 1, 1);
        }
    }
}
