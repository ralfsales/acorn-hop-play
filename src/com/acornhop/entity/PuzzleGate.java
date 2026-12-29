package com.acornhop.entity;

import com.acornhop.gfx.Palette;
import com.acornhop.world.TileMap;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.util.ArrayList;
import java.util.List;

/**
 * A sealed solid Iron-Bar vault door protecting a Light Pole area.
 * Supports two distinct opening animations based on HOW it was opened:
 *  1. {@link OpenStyle#BRUTE_FORCE} (Rolling Boulder impact):
 *     Smashes the lower half of the gate apart into tumbling iron bar shards falling away,
 *     while the jagged top half of the gate remains permanently intact overhead!
 *  2. {@link OpenStyle#MECHANISM_SLIDE} (Switches, Vapor Machine, Weight Plates, Boss Victory):
 *     Splits cleanly down the middle as the upper half slides UP into the vault roof and
 *     the lower half slides DOWN into the vault floor!
 */
public final class PuzzleGate extends Entity {

    public enum OpenStyle {
        NONE,
        BRUTE_FORCE,
        MECHANISM_SLIDE
    }

    /** Individual snapped bar or cross-beam chunk tumbling away when the lower half is smashed apart. */
    private static final class DebrisPiece {
        double lx;       // Local X relative to gate left edge
        double ly;       // Local Y relative to gate top edge
        double w;
        double h;
        double vx;
        double vy;
        double angle;
        double angularVel;
        boolean horizontal;
        boolean bounced;
    }

    private static final double DEBRIS_GRAVITY = 470.0;
    private static final double DEBRIS_LIFETIME = 1.45;

    private final int gateCol;
    private final int topRow;
    private final int rowSpan;
    private final int vaultGroupId;

    private boolean open;
    private OpenStyle openStyle = OpenStyle.NONE;
    private double openProgress; // 0.0 -> 1.0 (slide progress OR brute-force debris timeline)
    private double debrisTime;
    private int slamDir = 1;     // +1 smashed rightward, -1 smashed leftward
    private final List<DebrisPiece> debris = new ArrayList<>();

    public PuzzleGate(int gateCol, int topRow, int rowSpan, int vaultGroupId) {
        super(
            gateCol * TileMap.TILE_SIZE,
            topRow * TileMap.TILE_SIZE,
            TileMap.TILE_SIZE,
            rowSpan * TileMap.TILE_SIZE
        );
        this.gateCol = gateCol;
        this.topRow = topRow;
        this.rowSpan = Math.max(1, rowSpan);
        this.vaultGroupId = vaultGroupId;
    }

    public boolean occupiesTile(int col, int row) {
        if (col != gateCol || row < topRow || row >= topRow + rowSpan) {
            return false;
        }
        if (!open) {
            return true;
        }
        // When smashed open by brute force, the intact top bar stub (topRow) stays solid overhead
        // while the shattered lower 2 tiles (32px tall doorway!) are completely open to walk/ride through!
        return openStyle == OpenStyle.BRUTE_FORCE && rowSpan >= 3 && row == topRow;
    }

    public boolean sharesVaultWith(PuzzleGate other) {
        return other != null && this.vaultGroupId == other.vaultGroupId;
    }

    public boolean isOpen() { return open; }
    public OpenStyle getOpenStyle() { return openStyle; }
    public double getOpenProgress() { return openProgress; }
    public int getGateCol() { return gateCol; }
    public int getVaultGroupId() { return vaultGroupId; }

    /**
     * Brute-force smash (e.g., Rolling Boulder impact):
     * Shatters ONLY the lower half of the gate into tumbling iron shards flying outward in
     * {@code direction}, leaving the jagged upper half permanently intact!
     */
    public boolean breakOpen(int direction) {
        if (open) {
            return false;
        }
        open = true;
        openStyle = OpenStyle.BRUTE_FORCE;
        openProgress = 0.0;
        debrisTime = 0.0;
        slamDir = direction >= 0 ? 1 : -1;
        spawnLowerHalfDebris();
        return true;
    }

    /**
     * Mechanism unlock (e.g., Sunflower + Vapor Machine, Weight Plates, Switches, Boss defeat):
     * Smoothly slides the upper half UP into the ceiling and the lower half DOWN into the floor!
     */
    public boolean slideOpen() {
        if (open) {
            return false;
        }
        open = true;
        openStyle = OpenStyle.MECHANISM_SLIDE;
        openProgress = 0.0;
        debris.clear();
        return true;
    }

    /** Backwards-compatible alias for brute-force smashing. */
    public boolean slamOpen(int direction) {
        return breakOpen(direction);
    }

    private void spawnLowerHalfDebris() {
        debris.clear();
        int fullH = rowSpan * TileMap.TILE_SIZE;
        int splitY = getBruteSplitY(fullH);
        int lowerH = fullH - splitY;

        // 3 snapped vertical iron bar segments from the lower half (each split into upper/lower chunks!)
        int[] barXs = {2, 7, 12};
        for (int i = 0; i < barXs.length; i++) {
            int pieceH = Math.max(6, lowerH / 2);
            // Upper-lower bar chunk
            DebrisPiece topChunk = new DebrisPiece();
            topChunk.lx = barXs[i];
            topChunk.ly = splitY + (i == 1 ? 2 : 0);
            topChunk.w = 3;
            topChunk.h = pieceH;
            topChunk.vx = slamDir * (52.0 + i * 18.0);
            topChunk.vy = -85.0 - (i % 2) * 32.0;
            topChunk.angularVel = slamDir * (7.5 + i * 2.4);
            topChunk.horizontal = false;
            debris.add(topChunk);

            // Bottom bar chunk
            DebrisPiece botChunk = new DebrisPiece();
            botChunk.lx = barXs[i];
            botChunk.ly = splitY + pieceH;
            botChunk.w = 3;
            botChunk.h = Math.max(5, lowerH - pieceH);
            botChunk.vx = slamDir * (38.0 + (2 - i) * 16.0);
            botChunk.vy = -42.0 - i * 18.0;
            botChunk.angularVel = -slamDir * (6.2 + i * 1.9);
            botChunk.horizontal = false;
            debris.add(botChunk);
        }

        // 2 snapped lower iron cross-beam halves tumbling apart
        for (int j = 0; j < 2; j++) {
            DebrisPiece beam = new DebrisPiece();
            beam.lx = 1 + j * 7;
            beam.ly = splitY + Math.max(4, lowerH / 2 - 2);
            beam.w = 7;
            beam.h = 4;
            beam.vx = slamDir * (64.0 + j * 24.0);
            beam.vy = -105.0 + j * 22.0;
            beam.angularVel = slamDir * (j == 0 ? 9.5 : -8.2);
            beam.horizontal = true;
            debris.add(beam);
        }
    }

    private static int getBruteSplitY(int fullH) {
        // Leave the top ~40% (~19px on a 48px 3-tile door) permanently intact overhead!
        return Math.max(10, (fullH * 40) / 100);
    }

    public void update(double dt) {
        if (!open) {
            return;
        }
        if (openStyle == OpenStyle.MECHANISM_SLIDE) {
            if (openProgress < 1.0) {
                openProgress = Math.min(1.0, openProgress + dt * 1.85);
            }
        } else if (openStyle == OpenStyle.BRUTE_FORCE) {
            debrisTime += dt;
            openProgress = Math.min(1.0, debrisTime / DEBRIS_LIFETIME);
            int fullH = rowSpan * TileMap.TILE_SIZE;
            for (DebrisPiece p : debris) {
                p.vy += DEBRIS_GRAVITY * dt;
                p.lx += p.vx * dt;
                p.ly += p.vy * dt;
                p.angle += p.angularVel * dt;
                if (p.ly + p.h > fullH) {
                    p.ly = fullH - p.h;
                    if (!p.bounced && Math.abs(p.vy) > 40.0) {
                        p.vy = -p.vy * 0.34;
                        p.vx *= 0.65;
                        p.angularVel *= 0.55;
                        p.bounced = true;
                    } else {
                        p.vy = 0;
                        p.vx *= Math.max(0.0, 1.0 - dt * 6.0);
                        p.angularVel *= Math.max(0.0, 1.0 - dt * 6.0);
                    }
                }
            }
        }
    }

    public void render(Graphics2D g, int camX, int camY) {
        render(g, camX, camY, null);
    }

    public void render(Graphics2D g, int camX, int camY, List<PuzzleSwitch> allSwitches) {
        int fullH = rowSpan * TileMap.TILE_SIZE;
        int gx = (int) Math.round(x) - camX;
        int gy = (int) Math.round(y) - camY;

        if (!open) {
            renderClosedGate(g, gx, gy, fullH, allSwitches);
            return;
        }

        if (openStyle == OpenStyle.MECHANISM_SLIDE) {
            renderSlidingGate(g, gx, gy, fullH, allSwitches);
        } else if (openStyle == OpenStyle.BRUTE_FORCE) {
            renderBruteBrokenGate(g, gx, gy, fullH);
        }
    }

    private void renderClosedGate(Graphics2D g, int gx, int gy, int fullH, List<PuzzleSwitch> allSwitches) {
        int halfH = fullH / 2;
        drawIronGateSegment(g, gx, gy, 0, fullH);

        // Crisp center mechanical seam & twin sliding housing lips (shows the 2-part split!)
        g.setColor(Palette.OUTLINE);
        g.fillRect(gx, gy + halfH - 1, 16, 2);
        g.setColor(new Color(0x8FA3AD));
        g.fillRect(gx + 1, gy + halfH - 2, 14, 1);
        g.fillRect(gx + 1, gy + halfH + 1, 14, 1);

        drawLockPlate(g, gx, gy, fullH, allSwitches);
    }

    /**
     * Smooth 2-part mechanical slide:
     * Upper half retracts UP into the vault roof, lower half retracts DOWN into the floor!
     */
    private void renderSlidingGate(Graphics2D g, int gx, int gy, int fullH, List<PuzzleSwitch> allSwitches) {
        if (openProgress >= 1.0) {
            return;
        }
        int halfH = fullH / 2;
        // Smooth cubic ease-in-out for weighty mechanical steel doors
        double t = openProgress;
        double eased = t * t * (3.0 - 2.0 * t);
        int slidePx = (int) Math.round(eased * (halfH + 1));

        Shape prevClip = g.getClip();
        // Clip strictly to the doorway opening [gy .. gy + fullH] so each half slides INTO the iron roof/floor!
        g.clipRect(gx - 2, gy, 20, fullH);

        // Upper half sliding UPWARD
        int topDrawY = gy - slidePx;
        drawIronGateSegment(g, gx, topDrawY, 0, halfH);
        // Bottom metallic lip of upper door
        g.setColor(Palette.OUTLINE);
        g.fillRect(gx, topDrawY + halfH - 2, 16, 2);
        g.setColor(Palette.TEXT_GOLD);
        g.fillRect(gx + 2, topDrawY + halfH - 2, 12, 1);

        // Lower half sliding DOWNWARD
        int botDrawY = gy + slidePx;
        drawIronGateSegment(g, gx, botDrawY, halfH, fullH - halfH);
        // Top metallic lip of lower door
        g.setColor(Palette.OUTLINE);
        g.fillRect(gx, botDrawY + halfH, 16, 2);
        g.setColor(Palette.TEXT_GOLD);
        g.fillRect(gx + 2, botDrawY + halfH + 1, 12, 1);

        // Brief warm mechanical glow along the freshly parted center seam
        if (openProgress < 0.45) {
            int alpha = (int) Math.round((1.0 - openProgress / 0.45) * 145);
            g.setColor(new Color(255, 224, 102, Math.max(0, Math.min(255, alpha))));
            g.fillRect(gx + 1, gy + halfH - slidePx, 14, Math.max(1, slidePx * 2));
        }

        g.setClip(prevClip);
    }

    /**
     * Brute-force smash (Rolling Boulder):
     * The top half of the gate stays permanently INTACT with jagged snapped iron bar ends,
     * while the lower half breaks apart into spinning iron shards falling away!
     */
    private void renderBruteBrokenGate(Graphics2D g, int gx, int gy, int fullH) {
        int splitY = getBruteSplitY(fullH);

        // 1. Permanently INTACT upper half with jagged snapped iron bar ends!
        int[] barXs = {gx + 2, gx + 7, gx + 12};
        int[] jaggedLengths = {splitY - 2, splitY + 2, splitY - 1};
        for (int i = 0; i < barXs.length; i++) {
            int bx = barXs[i];
            int len = Math.max(6, jaggedLengths[i]);
            g.setColor(Palette.OUTLINE);
            g.fillRect(bx - 1, gy, 4, len + 1);
            g.setColor(new Color(0x455863));
            g.fillRect(bx, gy, 2, len);
            g.setColor(new Color(0xD8E6EE));
            g.fillRect(bx, gy, 1, len);
            // Bright sheared jagged metal fracture tip at the broken bottom edge
            g.setColor(new Color(0xEDF6FA));
            g.fillRect(bx, gy + len - 1, 2, 1);
        }
        // Intact upper horizontal cross-beam(s)
        for (int cy = 4; cy < splitY - 4; cy += 14) {
            g.setColor(Palette.OUTLINE);
            g.fillRect(gx + 1, gy + cy, 14, 4);
            g.setColor(new Color(0x5B6E78));
            g.fillRect(gx + 2, gy + cy + 1, 12, 2);
            g.setColor(new Color(0xC2D4DB));
            g.fillRect(gx + 2, gy + cy + 1, 12, 1);
        }

        // 2. Tumbling lower-half iron shards falling apart & fading out smoothly
        if (openProgress < 1.0 && !debris.isEmpty()) {
            float alpha = (float) Math.max(0.0, 1.0 - Math.max(0.0, (openProgress - 0.58) / 0.42));
            Composite prevComp = g.getComposite();
            AffineTransform prevTx = g.getTransform();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));

            for (DebrisPiece p : debris) {
                double cx = gx + p.lx + p.w * 0.5;
                double cy = gy + p.ly + p.h * 0.5;
                g.setTransform(prevTx);
                g.rotate(p.angle, cx, cy);
                int px = (int) Math.round(gx + p.lx);
                int py = (int) Math.round(gy + p.ly);
                int pw = (int) Math.round(p.w);
                int ph = (int) Math.round(p.h);

                g.setColor(Palette.OUTLINE);
                g.fillRect(px - 1, py - 1, pw + 2, ph + 2);
                g.setColor(p.horizontal ? new Color(0x5B6E78) : new Color(0x455863));
                g.fillRect(px, py, pw, ph);
                g.setColor(new Color(0xD8E6EE));
                if (p.horizontal) {
                    g.fillRect(px, py, pw, 1);
                } else {
                    g.fillRect(px, py, 1, ph);
                }
            }

            g.setTransform(prevTx);
            g.setComposite(prevComp);
        }
    }

    private static void drawIronGateSegment(Graphics2D g, int gx, int gy, int startY, int segH) {
        if (segH <= 0) {
            return;
        }
        int endY = startY + segH;
        int[] barXs = {gx + 2, gx + 7, gx + 12};
        for (int bx : barXs) {
            g.setColor(Palette.OUTLINE);
            g.fillRect(bx - 1, gy + startY, 4, segH);
            g.setColor(new Color(0x455863));
            g.fillRect(bx, gy + startY, 2, segH);
            g.setColor(new Color(0xD8E6EE));
            g.fillRect(bx, gy + startY, 1, segH);
        }
        for (int cy = 4; cy < endY - 2; cy += 14) {
            if (cy + 4 <= startY || cy >= endY) {
                continue;
            }
            g.setColor(Palette.OUTLINE);
            g.fillRect(gx + 1, gy + cy, 14, 4);
            g.setColor(new Color(0x5B6E78));
            g.fillRect(gx + 2, gy + cy + 1, 12, 2);
            g.setColor(new Color(0xC2D4DB));
            g.fillRect(gx + 2, gy + cy + 1, 12, 1);
        }
    }

    private void drawLockPlate(Graphics2D g, int gx, int gy, int fullH, List<PuzzleSwitch> allSwitches) {
        if (fullH < 18) {
            return;
        }
        int linkedCount = 0;
        if (allSwitches != null) {
            for (PuzzleSwitch sw : allSwitches) {
                if (sw.getVaultGroupId() == vaultGroupId) {
                    linkedCount++;
                }
            }
        }
        if (linkedCount > 0) {
            int plateH = Math.min(fullH - 6, 4 + linkedCount * 6);
            int ly = gy + (fullH - plateH) / 2;
            g.setColor(Palette.OUTLINE);
            g.fillRect(gx + 3, ly, 10, plateH);
            g.setColor(new Color(0x455863));
            g.fillRect(gx + 4, ly + 1, 8, plateH - 2);

            int pipY = ly + 3;
            for (PuzzleSwitch sw : allSwitches) {
                if (sw.getVaultGroupId() != vaultGroupId) {
                    continue;
                }
                Color pipColor = pipColorFor(sw);
                g.setColor(Palette.OUTLINE);
                g.fillRect(gx + 5, pipY - 1, 6, 5);
                g.setColor(pipColor);
                g.fillRect(gx + 6, pipY, 4, 3);
                if (sw.isActivated()) {
                    g.setColor(Color.WHITE);
                    g.fillRect(gx + 6, pipY, 2, 1);
                }
                pipY += 6;
                if (pipY + 3 > ly + plateH - 1) {
                    break;
                }
            }
        } else {
            int ly = gy + fullH / 2 - 4;
            g.setColor(Palette.OUTLINE);
            g.fillRect(gx + 4, ly, 8, 8);
            g.setColor(new Color(0x8FA3AD));
            g.fillRect(gx + 5, ly + 1, 6, 6);
            g.setColor(Palette.TEXT_GOLD);
            g.fillRect(gx + 7, ly + 3, 2, 3);
        }
    }

    private static Color pipColorFor(PuzzleSwitch sw) {
        boolean on = sw.isActivated();
        return switch (sw.getKind()) {
            case SPROUT_PEDESTAL -> on ? Palette.TEXT_GOLD : new Color(0x1E4D2C);
            case STEAM_BOILER -> on ? Palette.STEAM : (sw.isWaterFilled() ? Palette.WATER_SPLASH : new Color(0x52342A));
            case CRYO_CRYSTAL -> on ? Palette.WATER_SPLASH : new Color(0x1B4B6B);
            case FIRE_BRAZIER -> on ? Palette.FIRE_GOLD : new Color(0x5A2722);
            case PRESSURE_PLATE -> on ? Palette.TAME_PINK : new Color(0x4A3A52);
        };
    }
}
