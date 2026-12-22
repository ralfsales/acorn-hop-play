package com.acornhop.entity;

import com.acornhop.gfx.Palette;
import com.acornhop.world.TileMap;
import com.acornhop.world.TileType;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;

/**
 * A floating mossy-timber seesaw platform balanced on a brass pivot pin.
 * Propped level by support bushes underneath its left and right ends:
 *   - Burn the right (lake-facing) support bush with Fox Fireball [F], OR
 *     grow the left bush taller with Frog Grass Shot [D], to tilt it RIGHT!
 *   - Mirror action tilts it LEFT!
 */
public final class SeesawPlatform extends Entity {

    public static final int BEAM_WIDTH = 48; // 3 tiles wide
    public static final int BEAM_HEIGHT = 7;
    private static final double MAX_ANGLE_RAD = Math.toRadians(22.0);

    private final int pivotCol;
    private final int pivotRow;
    private final double pivotX;
    private final double basePivotY;
    private double pivotY;

    // Normalized tilt in [-1.0 .. +1.0] (+1 = tilted down to the RIGHT toward the lake!)
    private double tilt;
    private int lastTargetTilt;
    private double regrowTimer;

    public SeesawPlatform(int pivotCol, int pivotRow) {
        super(
            pivotCol * TileMap.TILE_SIZE - 16,
            (pivotRow + 1) * TileMap.TILE_SIZE - BEAM_HEIGHT,
            BEAM_WIDTH,
            BEAM_HEIGHT
        );
        this.pivotCol = pivotCol;
        this.pivotRow = pivotRow;
        this.pivotX = pivotCol * TileMap.TILE_SIZE + 8.0;
        // Rests directly flush on top of the two support bushes in (pivotRow + 1)!
        this.basePivotY = (pivotRow + 1) * TileMap.TILE_SIZE - BEAM_HEIGHT * 0.5;
        this.pivotY = this.basePivotY;
    }

    public SeesawPlatform copy() {
        return new SeesawPlatform(pivotCol, pivotRow);
    }

    public int getLeftBushCol() { return pivotCol - 1; }
    public int getRightBushCol() { return pivotCol + 1; }
    public int getSupportRow() { return pivotRow + 1; }

    /** Resets the seesaw AND both support bushes back to their original flat resting state! */
    public void resetToLevel(TileMap map) {
        map.resetSeesawSupports(pivotCol - 1, pivotCol + 1, pivotRow + 1);
        this.tilt = 0;
        this.lastTargetTilt = 0;
        this.regrowTimer = 0;
        this.pivotY = this.basePivotY;
        this.y = this.pivotY - BEAM_HEIGHT * 0.5;
    }

    /**
     * Updates the platform tilt based on its left/right bush supports.
     * Supports BOTH:
     *   - Burning one bush with Fox Fireball [F] so that side drops down!
     *   - Growing one bush taller with Frog Grass Shot [D] so that side lifts up!
     * Returns {@code true} on the exact tick the platform begins tilting so SFX can trigger!
     */
    public boolean update(double dt, TileMap map) {
        int leftCol = pivotCol - 1;
        int rightCol = pivotCol + 1;
        int supportRow = pivotRow + 1;

        TileType leftTile = map.getTile(leftCol, supportRow);
        TileType rightTile = map.getTile(rightCol, supportRow);
        boolean leftSupported = (leftTile == TileType.BUSH);
        boolean rightSupported = (rightTile == TileType.BUSH);

        // Also check if either bush was grown taller into pivotRow!
        boolean leftGrown = (map.getTile(leftCol, pivotRow) == TileType.BUSH);
        boolean rightGrown = (map.getTile(rightCol, pivotRow) == TileType.BUSH);

        // Anti-softlock: if BOTH bushes were burned away, gently sprout the left support bush back!
        if (!leftSupported && !rightSupported && leftTile == TileType.AIR && rightTile == TileType.AIR) {
            regrowTimer += dt;
            if (regrowTimer >= 1.8) {
                regrowTimer = 0;
                map.restoreBushIfAir(leftCol, supportRow);
                leftSupported = true;
            }
        } else {
            regrowTimer = 0;
        }

        int targetTilt = 0;
        double targetPivotY = basePivotY;
        if ((!rightSupported && leftSupported) || (leftGrown && !rightGrown)) {
            targetTilt = 1; // Tilts down toward the RIGHT!
            if (leftGrown) targetPivotY = basePivotY - 6.0;
        } else if ((!leftSupported && rightSupported) || (rightGrown && !leftGrown)) {
            targetTilt = -1; // Tilts down toward the LEFT!
            if (rightGrown) targetPivotY = basePivotY - 6.0;
        }

        boolean justTipped = (targetTilt != 0 && targetTilt != lastTargetTilt);
        lastTargetTilt = targetTilt;

        double smooth = Math.min(1.0, dt * 6.2);
        tilt += (targetTilt - tilt) * smooth;
        if (Math.abs(tilt - targetTilt) < 0.005) {
            tilt = targetTilt;
        }
        pivotY += (targetPivotY - pivotY) * smooth;
        this.y = pivotY - BEAM_HEIGHT * 0.5;
        return justTipped;
    }

    public double getTilt() { return tilt; }
    public boolean isTiltedRight() { return tilt > 0.55; }
    public boolean isTiltedLeft() { return tilt < -0.55; }
    public double getPivotX() { return pivotX; }
    public double getPivotY() { return pivotY; }

    /** Returns the world Y of the plank's top surface at a given world X. */
    public double getSurfaceYAt(double worldX) {
        double dx = Math.max(-BEAM_WIDTH * 0.5, Math.min(BEAM_WIDTH * 0.5, worldX - pivotX));
        double angle = tilt * MAX_ANGLE_RAD;
        return (pivotY - BEAM_HEIGHT * 0.5) + dx * Math.sin(angle);
    }

    public boolean spansX(double worldX) {
        return worldX >= pivotX - BEAM_WIDTH * 0.52 && worldX <= pivotX + BEAM_WIDTH * 0.52;
    }

    public void render(Graphics2D g, int camX, int camY) {
        int px = (int) Math.round(pivotX) - camX;
        int py = (int) Math.round(pivotY) - camY;

        AffineTransform prev = g.getTransform();
        g.rotate(tilt * MAX_ANGLE_RAD, px, py);

        int bx = px - BEAM_WIDTH / 2;
        int by = py - BEAM_HEIGHT / 2;

        // Crisp dark outline
        g.setColor(Palette.OUTLINE);
        g.fillRoundRect(bx - 1, by - 1, BEAM_WIDTH + 2, BEAM_HEIGHT + 2, 3, 3);

        // Warm timber beam body
        g.setColor(new Color(0x9E603B));
        g.fillRect(bx, by + 2, BEAM_WIDTH, BEAM_HEIGHT - 2);
        g.setColor(new Color(0x6E3D26));
        g.fillRect(bx, by + BEAM_HEIGHT - 2, BEAM_WIDTH, 2);

        // Sunlit mossy grass top strip
        g.setColor(new Color(0x46C956));
        g.fillRect(bx, by, BEAM_WIDTH, 2);
        g.setColor(new Color(0x8CF279));
        g.fillRect(bx + 2, by, BEAM_WIDTH - 4, 1);

        // Brass end-caps so the tilting beam reads unmistakably as a puzzle mechanism!
        g.setColor(new Color(0xE89D42));
        g.fillRect(bx, by + 1, 3, BEAM_HEIGHT - 2);
        g.fillRect(bx + BEAM_WIDTH - 3, by + 1, 3, BEAM_HEIGHT - 2);

        g.setTransform(prev);

        // Glowing central brass pivot pin (stationary!)
        g.setColor(Palette.OUTLINE);
        g.fillOval(px - 4, py - 4, 9, 9);
        g.setColor(new Color(0xE89D42));
        g.fillOval(px - 3, py - 3, 7, 7);
        g.setColor(Palette.TEXT_GOLD);
        g.fillOval(px - 2, py - 2, 4, 4);
    }
}
