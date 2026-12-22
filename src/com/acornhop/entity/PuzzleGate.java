package com.acornhop.entity;

import com.acornhop.gfx.Palette;
import com.acornhop.world.TileMap;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;

/**
 * A sealed stone-and-brass portcullis gate paired with a heavy floor socket.
 * While locked, the gate blocks both the hero and projectiles (protecting a Light Pole).
 * When a {@link RollingBoulder} rolls into the socket, the gate retracts open!
 */
public final class PuzzleGate extends Entity {

    private final int gateCol;
    private final int topRow;
    private final int rowSpan;
    private final double socketX;
    private final double socketY;
    private final Rectangle2D.Double socketBounds;

    private boolean open;
    private double openProgress; // 0.0 = closed, 1.0 = fully retracted
    private double animTime;

    public PuzzleGate(int gateCol, int topRow, int rowSpan, int socketCol, int socketRow) {
        super(
            gateCol * TileMap.TILE_SIZE,
            topRow * TileMap.TILE_SIZE,
            TileMap.TILE_SIZE,
            rowSpan * TileMap.TILE_SIZE
        );
        this.gateCol = gateCol;
        this.topRow = topRow;
        this.rowSpan = Math.max(1, rowSpan);
        this.socketX = socketCol * TileMap.TILE_SIZE;
        this.socketY = socketRow * TileMap.TILE_SIZE;
        this.socketBounds = new Rectangle2D.Double(socketX + 1, socketY + 2, 14, 14);
    }

    public boolean occupiesTile(int col, int row) {
        return !open && col == gateCol && row >= topRow && row < topRow + rowSpan;
    }

    public boolean isOpen() { return open; }
    public Rectangle2D.Double getSocketBounds() { return socketBounds; }
    public double getSocketCenterX() { return socketX + 8.0; }
    public double getSocketBottomY() { return socketY + TileMap.TILE_SIZE; }

    public boolean unlock() {
        if (open) {
            return false;
        }
        open = true;
        return true;
    }

    public void update(double dt) {
        animTime += dt;
        if (open && openProgress < 1.0) {
            openProgress = Math.min(1.0, openProgress + dt * 2.2);
        }
    }

    public void render(Graphics2D g, int camX, int camY) {
        // 1. Render the recessed Heavy Floor Socket with pulsing golden chevron when waiting!
        int sx = (int) Math.round(socketX) - camX;
        int sy = (int) Math.round(socketY) - camY;
        g.setColor(Palette.OUTLINE);
        g.fillRoundRect(sx, sy + 11, 16, 6, 3, 3);
        g.setColor(open ? Palette.LEAF_EMERALD : new Color(0xE89D42));
        g.fillRect(sx + 2, sy + 12, 12, 3);
        g.setColor(open ? Palette.TEXT_MINT : Palette.TEXT_GOLD);
        g.fillRect(sx + 4, sy + 12, 8, 1);

        if (!open) {
            int bob = (int) Math.round(Math.sin(animTime * 5.0) * 1.6);
            int cx = sx + 8;
            int ay = sy + 2 + bob;
            g.setColor(Palette.OUTLINE);
            g.fillPolygon(new int[]{cx - 4, cx + 4, cx}, new int[]{ay - 1, ay - 1, ay + 4}, 3);
            g.setColor(Palette.TEXT_GOLD);
            g.fillPolygon(new int[]{cx - 3, cx + 3, cx}, new int[]{ay, ay, ay + 3}, 3);
        }

        // 2. Render the sliding Brass & Stone Gate bars (retracts smoothly upward when open!)
        if (openProgress >= 1.0) {
            return;
        }
        int fullH = rowSpan * TileMap.TILE_SIZE;
        int visibleH = (int) Math.round(fullH * (1.0 - openProgress));
        if (visibleH <= 1) {
            return;
        }
        int gx = (int) Math.round(x) - camX;
        int gy = (int) Math.round(y) - camY;

        // Dark metal backing & vertical iron-brass bars
        g.setColor(Palette.OUTLINE);
        g.fillRect(gx + 2, gy, 12, visibleH);
        g.setColor(new Color(0x455863));
        g.fillRect(gx + 3, gy, 10, visibleH);

        // Two gleaming brass vertical rails
        g.setColor(new Color(0xE89D42));
        g.fillRect(gx + 4, gy, 2, visibleH);
        g.fillRect(gx + 10, gy, 2, visibleH);
        g.setColor(Palette.TEXT_GOLD);
        g.fillRect(gx + 4, gy, 1, visibleH);
        g.fillRect(gx + 10, gy, 1, visibleH);

        // Horizontal crossbars every 12px
        for (int cy = 4; cy < visibleH - 2; cy += 12) {
            g.setColor(Palette.OUTLINE);
            g.fillRect(gx + 2, gy + cy, 12, 3);
            g.setColor(new Color(0xC2D4DB));
            g.fillRect(gx + 3, gy + cy + 1, 10, 1);
        }

        // Glowing central lock gem while sealed
        if (!open && visibleH >= 16) {
            int ly = gy + visibleH / 2 - 4;
            g.setColor(Palette.OUTLINE);
            g.fillRoundRect(gx + 4, ly, 8, 8, 3, 3);
            g.setColor(Palette.TEXT_GOLD);
            g.fillRect(gx + 6, ly + 2, 4, 4);
        }
    }
}
