package com.acornhop.gfx;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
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

    private final List<Firefly> ambientFireflies = new ArrayList<>();
    private final int width;
    private final int height;
    private double time;

    public BackgroundRenderer(int width, int height) {
        this.width = width;
        this.height = height;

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
    }

    public void update(double dt) {
        time += dt;
    }

    public void render(Graphics2D g, double cameraX, com.acornhop.world.LevelData.Theme theme) {
        boolean twilight = theme == com.acornhop.world.LevelData.Theme.TWILIGHT;
        boolean lagoon = theme == com.acornhop.world.LevelData.Theme.LAGOON;
        boolean skyIslands = theme == com.acornhop.world.LevelData.Theme.SKY_ISLANDS;

        // 1. Vivid sky gradient
        Color top = switch (theme) {
            case TWILIGHT -> new Color(0x325288);
            case LAGOON -> new Color(0x1FA2FF);
            case SKY_ISLANDS -> new Color(0x2F9BF0);
            case SUNLIT -> Palette.SKY_TOP;
        };
        Color mid = switch (theme) {
            case TWILIGHT -> new Color(0x6C91BF);
            case LAGOON -> new Color(0x7DE5ED);
            case SKY_ISLANDS -> new Color(0x8FE3FF);
            case SUNLIT -> Palette.SKY_MID;
        };
        Color bottom = switch (theme) {
            case TWILIGHT -> new Color(0xFFBE86);
            case LAGOON -> new Color(0xD6FFF6);
            case SKY_ISLANDS -> new Color(0xFFF3D6);
            case SUNLIT -> Palette.SKY_HORIZON;
        };

        g.setPaint(new GradientPaint(0, 0, top, 0, height * 0.62f, mid));
        g.fillRect(0, 0, width, (int) (height * 0.62));
        g.setPaint(new GradientPaint(0, height * 0.62f, mid, 0, height, bottom));
        g.fillRect(0, (int) (height * 0.62), width, height);

        // 2. Cozy glowing sun
        int sunX = twilight ? width - 70 : width - 64;
        int sunY = twilight ? 58 : 34;
        g.setColor(Palette.SUN_GLOW);
        g.fillOval(sunX - 24, sunY - 24, 48, 48);
        g.setColor(Palette.SUN_CORE);
        g.fillOval(sunX - 13, sunY - 13, 26, 26);

        // 3. Soft sunlit diagonal god-rays
        g.setColor(new Color(255, 250, 210, twilight ? 20 : 28));
        for (int i = 0; i < 4; i++) {
            int rayX = (int) (((i * 95 - cameraX * 0.08) % (width + 80)) + (width + 80)) % (width + 80) - 40;
            int[] xs = {rayX, rayX + 22, rayX - 24, rayX - 46};
            int[] ys = {0, 0, height, height};
            g.fillPolygon(xs, ys, 4);
        }

        // 4. Crisp fluffy pixel clouds (slow drift + parallax)
        drawClouds(g, cameraX * 0.12 + time * 4.5);

        if (skyIslands) {
            // High-altitude vista: distant floating mini-islets + billowy sunlit cloud sea below!
            drawDistantSkyIslets(g, cameraX * 0.22);
            drawCloudSea(g, cameraX * 0.32 + time * 6.0, height - 28, new Color(0xDCEFFA), 52);
            drawCloudSea(g, cameraX * 0.48 + time * 9.0, height - 14, Palette.CLOUD_LIGHT, 40);
        } else {
            // 5. Distant rolling forest hills (parallax 0.2)
            Color hillColor = twilight ? new Color(0x3D8B74) : (lagoon ? new Color(0x38B6A8) : Palette.FAR_HILLS);
            drawRollingHills(g, cameraX * 0.20, height - 56, hillColor);

            // 6. Mid-distance pine silhouettes (parallax 0.35)
            Color pineColor = twilight ? new Color(0x27685B) : (lagoon ? new Color(0x238E8A) : Palette.FAR_PINES);
            drawPineLayer(g, cameraX * 0.35, height - 34, pineColor, 26);

            // 7. Near cozy woodland trunks & canopy (parallax 0.55)
            Color nearColor = twilight ? new Color(0x1D5148) : (lagoon ? new Color(0x1E766E) : Palette.MID_TREES);
            drawNearForest(g, cameraX * 0.55, nearColor);
        }

        // 8. Ambient glowing fireflies drifting gently
        drawAmbientFireflies(g, cameraX * 0.45, twilight);
    }

    private void drawDistantSkyIslets(Graphics2D g, double offset) {
        int spacing = 112;
        int start = -((int) offset % spacing) - spacing;
        int idx = 0;
        for (int x = start; x < width + spacing; x += spacing) {
            int y = 78 + (idx % 3) * 18;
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
        for (int x = 0; x < width; x += 2) {
            double world = x + offset;
            int h = (int) (Math.sin(world * 0.014) * 12 + Math.cos(world * 0.007) * 8);
            g.fillRect(x, baseY + h, 2, height - (baseY + h));
        }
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

    private void drawNearForest(Graphics2D g, double offset, Color canopyColor) {
        int spacing = 64;
        int start = -((int) offset % spacing) - spacing;
        int idx = 0;
        for (int x = start; x < width + spacing; x += spacing) {
            int trunkW = 8;
            int trunkY = height - 68 - (idx % 2) * 12;
            g.setColor(Palette.MID_TRUNK);
            g.fillRect(x + 12, trunkY, trunkW, height - trunkY);

            g.setColor(canopyColor);
            g.fillOval(x, trunkY - 16, 32, 26);
            g.fillOval(x + 6, trunkY - 24, 22, 20);

            // Soft cozy bush along the bottom edge
            g.setColor(Palette.NEAR_BUSH);
            g.fillOval(x - 10, height - 18, 34, 24);
            idx++;
        }
    }

    private void drawAmbientFireflies(Graphics2D g, double offset, boolean twilight) {
        for (Firefly f : ambientFireflies) {
            double fx = ((f.x - offset + Math.sin(time * f.speed + f.phase) * f.radius) % width + width) % width;
            double fy = f.y + Math.cos(time * (f.speed * 0.8) + f.phase) * (f.radius * 0.6);
            double pulse = 0.45 + 0.55 * Math.sin(time * 3.5 + f.phase);

            int alpha = (int) ((twilight ? 130 : 80) * pulse);
            g.setColor(new Color(235, 255, 115, Math.max(20, alpha)));
            g.fillRect((int) fx - 2, (int) fy - 2, 5, 5);

            g.setColor(Palette.FIREFLY_CORE);
            g.fillRect((int) fx, (int) fy, 1, 1);
        }
    }
}
