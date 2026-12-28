package com.acornhop.entity;

import com.acornhop.gfx.Palette;
import com.acornhop.world.TileMap;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.util.List;

/**
 * A sealed solid Iron-Bar vault door protecting a Light Pole area.
 * Cannot be bypassed by jumping, slamming, burning, or shooting through it.
 * When a heavy {@link RollingBoulder} slams directly into the door, it topples
 * and slams flat down (opening all iron doors sharing the same {@code vaultGroupId})!
 */
public final class PuzzleGate extends Entity {

    private final int gateCol;
    private final int topRow;
    private final int rowSpan;
    private final int vaultGroupId;

    private boolean open;
    private double slamProgress; // 0.0 = upright & sealed, 1.0 = slammed flat & cleared
    private int slamDir = 1;     // +1 topples right, -1 topples left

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
        return !open && col == gateCol && row >= topRow && row < topRow + rowSpan;
    }

    public boolean sharesVaultWith(PuzzleGate other) {
        return other != null && this.vaultGroupId == other.vaultGroupId;
    }

    public boolean isOpen() { return open; }
    public int getGateCol() { return gateCol; }
    public int getVaultGroupId() { return vaultGroupId; }

    public boolean slamOpen(int direction) {
        if (open) {
            return false;
        }
        open = true;
        slamDir = direction >= 0 ? 1 : -1;
        return true;
    }

    public void update(double dt) {
        if (open && slamProgress < 1.0) {
            slamProgress = Math.min(1.0, slamProgress + dt * 2.4);
        }
    }

    public void render(Graphics2D g, int camX, int camY) {
        render(g, camX, camY, null);
    }

    public void render(Graphics2D g, int camX, int camY, List<PuzzleSwitch> allSwitches) {
        if (slamProgress >= 1.0) {
            return;
        }

        int fullH = rowSpan * TileMap.TILE_SIZE;
        int gx = (int) Math.round(x) - camX;
        int gy = (int) Math.round(y) - camY;

        AffineTransform prevTx = g.getTransform();
        Composite prevComp = g.getComposite();

        if (open) {
            // Smooth accelerating fall from upright (0 deg) -> slammed flat (90 deg), fading out as it clears!
            double fallT = Math.min(1.0, slamProgress * 1.45);
            double easedAngle = (fallT * fallT) * (Math.PI * 0.5) * slamDir;
            int pivotX = gx + (slamDir > 0 ? 12 : 4);
            int pivotY = gy + fullH;
            g.rotate(easedAngle, pivotX, pivotY);

            float alpha = (float) Math.max(0.0, 1.0 - Math.max(0.0, (slamProgress - 0.55) / 0.45));
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        }

        // Three heavy vertical iron bars with dark gunmetal shadow + brushed chrome highlight
        int[] barXs = {gx + 2, gx + 7, gx + 12};
        for (int bx : barXs) {
            g.setColor(Palette.OUTLINE);
            g.fillRect(bx - 1, gy, 4, fullH);
            g.setColor(new Color(0x455863));
            g.fillRect(bx, gy, 2, fullH);
            g.setColor(new Color(0xD8E6EE));
            g.fillRect(bx, gy, 1, fullH);
        }

        // Riveted horizontal iron cross-beams every 14px
        for (int cy = 4; cy < fullH - 2; cy += 14) {
            g.setColor(Palette.OUTLINE);
            g.fillRect(gx + 1, gy + cy, 14, 4);
            g.setColor(new Color(0x5B6E78));
            g.fillRect(gx + 2, gy + cy + 1, 12, 2);
            g.setColor(new Color(0xC2D4DB));
            g.fillRect(gx + 2, gy + cy + 1, 12, 1);
        }

        // Steel lock housing: shows elemental mechanism lock pips (Grass / Vapor / Water) when linked!
        if (!open && fullH >= 18) {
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

        g.setComposite(prevComp);
        g.setTransform(prevTx);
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
