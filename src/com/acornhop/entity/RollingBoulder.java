package com.acornhop.entity;

import com.acornhop.gfx.SpriteBank;
import com.acornhop.world.TileMap;
import com.acornhop.world.TileType;

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.util.List;

/**
 * A heavy carved Acorn-Stone puzzle ball resting on a {@link SeesawPlatform}.
 * Tilt the platform (burn one support bush or grow the opposite bush taller) to launch it:
 *   - Over frozen Ice: glides across and SLAMS directly into the Iron-Bar Door to knock it down!
 *   - Into unfrozen Water (or wrong-side tilt / blocked wall): resets BOTH the ball AND the seesaw
 *     (plus both bushes!) back to their original flat resting form so there is never an infinite loop!
 */
public final class RollingBoulder extends Entity {

    public enum State {
        PERCHED,
        ROLLING,
        SPLASHED,
        SOLVED
    }

    public enum TickEvent {
        NONE,
        LAUNCHED,
        SPLASHED_IN_WATER,
        RESPAWNED,
        DOOR_SLAMMED
    }

    private static final double GRAVITY = 560.0;
    private static final double MAX_FALL = 260.0;
    private static final double LAUNCH_SPEED = 86.0;
    private static final double ICE_CRUISE_SPEED = 114.0;
    private static final double GROUND_CRUISE_SPEED = 86.0;
    private static final double RESPAWN_DELAY = 1.25;

    private final SeesawPlatform homeSeesaw;
    private final int iceHomeCol;
    private final int iceHomeRow;
    private final double startX;
    private final double startY;

    private State state = State.PERCHED;
    private double vx;
    private double vy;
    private double deltaX;
    private double rotation;
    private double respawnTimer;
    private double stuckTimer;
    private boolean launchedWrongSide;
    private PuzzleGate slammedGate;

    public RollingBoulder(SeesawPlatform homeSeesaw) {
        super(homeSeesaw.getPivotX() - 7.0, homeSeesaw.getSurfaceYAt(homeSeesaw.getPivotX()) - 14.0, 14, 14);
        this.homeSeesaw = homeSeesaw;
        this.iceHomeCol = -1;
        this.iceHomeRow = -1;
        this.startX = this.x;
        this.startY = this.y;
    }

    /** Creates a multi-stage Ice-Drop boulder perched on top of an Ice Block at (col, row + 1). */
    public RollingBoulder(int col, int row) {
        super(col * TileMap.TILE_SIZE + 1.0, row * TileMap.TILE_SIZE + 2.0, 14, 14);
        this.homeSeesaw = null;
        this.iceHomeCol = col;
        this.iceHomeRow = row;
        this.startX = this.x;
        this.startY = this.y;
    }

    public boolean isIceDropBoulder() { return homeSeesaw == null && iceHomeCol >= 0; }

    public State getState() { return state; }
    public PuzzleGate getSlammedGate() { return slammedGate; }
    public double getDeltaX() { return deltaX; }
    public boolean isTangible() { return state == State.PERCHED || state == State.ROLLING; }

    public TickEvent update(double dt, TileMap map, List<PuzzleGate> gates) {
        return update(dt, map, gates, List.of());
    }

    public TickEvent update(double dt, TileMap map, List<PuzzleGate> gates, List<PuzzleSwitch> switches) {
        deltaX = 0;
        if (state == State.SOLVED) {
            return TickEvent.NONE;
        }

        if (state == State.SPLASHED) {
            respawnTimer -= dt;
            if (respawnTimer <= 0) {
                // Reset BOTH the platform (+ bushes!) OR home Ice Block AND the ball back to resting state!
                if (homeSeesaw != null) {
                    homeSeesaw.resetToLevel(map);
                } else if (iceHomeCol >= 0) {
                    map.restoreIceTile(iceHomeCol, iceHomeRow + 1);
                }
                resetToSeesaw();
                return TickEvent.RESPAWNED;
            }
            return TickEvent.NONE;
        }

        if (state == State.PERCHED) {
            if (homeSeesaw != null) {
                x = startX;
                y = homeSeesaw.getSurfaceYAt(getCenterX()) - height;
                vx = 0;
                vy = 0;
                if (homeSeesaw.isTiltedRight()) {
                    state = State.ROLLING;
                    vx = LAUNCH_SPEED;
                    stuckTimer = 0;
                    launchedWrongSide = false;
                    return TickEvent.LAUNCHED;
                } else if (homeSeesaw.isTiltedLeft()) {
                    state = State.ROLLING;
                    vx = -LAUNCH_SPEED;
                    stuckTimer = 0;
                    launchedWrongSide = true;
                    return TickEvent.LAUNCHED;
                }
            } else if (iceHomeCol >= 0) {
                x = startX;
                y = startY;
                vx = 0;
                vy = 0;
                // Drops cleanly the moment the supporting Ice Block below is melted/evaporated!
                if (!map.isSolidAt(iceHomeCol, iceHomeRow + 1)) {
                    state = State.ROLLING;
                    vx = 0;
                    vy = 18.0;
                    stuckTimer = 0;
                    launchedWrongSide = false;
                    return TickEvent.LAUNCHED;
                }
            }
            return TickEvent.NONE;
        }

        // state == ROLLING
        // 1. Follow home seesaw surface while still on the plank
        boolean onSeesaw = false;
        if (homeSeesaw != null && homeSeesaw.spansX(getCenterX())) {
            double surfY = homeSeesaw.getSurfaceYAt(getCenterX());
            if (y + height <= surfY + 6.0 && y + height >= surfY - 8.0 && vy >= -10.0) {
                y = surfY - height;
                vy = 0;
                onSeesaw = true;
                vx += homeSeesaw.getTilt() * 230.0 * dt;
                vx = Math.max(-130.0, Math.min(130.0, vx));
            }
        }

        if (!onSeesaw) {
            vy = Math.min(MAX_FALL, vy + GRAVITY * dt);
        }

        // 2. Horizontal movement -> check direct Iron-Bar Door SLAM first (before solid tile bounce!)
        double prevX = x;
        x += vx * dt;
        Rectangle2D.Double hitBox = new Rectangle2D.Double(x - 1, y, width + 2, height);
        for (PuzzleGate gate : gates) {
            if (!gate.isOpen() && hitBox.intersects(gate.getBounds())) {
                int dir = vx >= 0 ? 1 : -1;
                for (PuzzleGate linked : gates) {
                    if (linked.sharesVaultWith(gate)) {
                        linked.breakOpen(dir);
                    }
                }
                this.slammedGate = gate;
                this.state = State.SOLVED;
                this.vx = 0;
                this.vy = 0;
                return TickEvent.DOOR_SLAMMED;
            }
        }

        // Solid wall collision (e.g., unbroken Stone Brick blocker in Puzzle #2)
        int topRow = (int) Math.floor((y + 2) / TileMap.TILE_SIZE);
        int bottomRow = (int) Math.floor((y + height - 2) / TileMap.TILE_SIZE);
        boolean hitWall = false;
        if (vx > 0) {
            int rightCol = (int) Math.floor((x + width) / TileMap.TILE_SIZE);
            for (int r = topRow; r <= bottomRow; r++) {
                if (map.isSolidAt(rightCol, r)) {
                    x = rightCol * TileMap.TILE_SIZE - width - 0.01;
                    vx = -vx * 0.25;
                    hitWall = true;
                    break;
                }
            }
        } else if (vx < 0) {
            int leftCol = (int) Math.floor(x / TileMap.TILE_SIZE);
            for (int r = topRow; r <= bottomRow; r++) {
                if (map.isSolidAt(leftCol, r)) {
                    x = (leftCol + 1) * TileMap.TILE_SIZE + 0.01;
                    vx = -vx * 0.25;
                    hitWall = true;
                    break;
                }
            }
        }

        // 3. Vertical movement & surface interaction (ICE glides fast! WATER splashes & resets seesaw!)
        if (!onSeesaw) {
            y += vy * dt;
            int centerCol = (int) Math.floor(getCenterX() / TileMap.TILE_SIZE);
            int footRow = (int) Math.floor((y + height) / TileMap.TILE_SIZE);
            TileType under = map.getTile(centerCol, footRow);

            if (under.isWater()) {
                state = State.SPLASHED;
                respawnTimer = RESPAWN_DELAY;
                return TickEvent.SPLASHED_IN_WATER;
            }
            if (under.isSolid() || under.isOneWay()) {
                y = footRow * TileMap.TILE_SIZE - height;
                vy = 0;
                // Ice-Drop boulder launches smoothly rightward upon touching the lower track!
                if (isIceDropBoulder() && Math.abs(vx) < 10.0) {
                    int rightCheckCol = (int) Math.floor((x + width + 4) / TileMap.TILE_SIZE);
                    int midRow = (int) Math.floor(getCenterY() / TileMap.TILE_SIZE);
                    vx = map.isSolidAt(rightCheckCol, midRow) ? -LAUNCH_SPEED : LAUNCH_SPEED;
                }
                double dir = vx >= 0 ? 1.0 : -1.0;
                if (Math.abs(vx) > 6.0) {
                    if (under == TileType.ICE) {
                        vx += dir * 95.0 * dt;
                        if (Math.abs(vx) > ICE_CRUISE_SPEED) vx = dir * ICE_CRUISE_SPEED;
                    } else {
                        double target = dir * GROUND_CRUISE_SPEED;
                        vx += (target - vx) * Math.min(1.0, dt * 3.5);
                    }
                }
            }
        }

        // 3.5 Emergent combo: if a rolling/dropped boulder lands onto a Weight Plate ('_'),
        // settle cleanly right on top of the plate to hold it down instead of timing out!
        boolean holdingPlate = false;
        for (PuzzleSwitch sw : switches) {
            if (sw.getKind() == PuzzleSwitch.Kind.PRESSURE_PLATE && !sw.isLockedSolved()) {
                Rectangle2D.Double plateArea = new Rectangle2D.Double(sw.getX() - 3, sw.getY() - 10, sw.getWidth() + 6, sw.getHeight() + 12);
                if (getBounds().intersects(plateArea)) {
                    x = sw.getCenterX() - width * 0.5;
                    y = sw.getY() - height + 3;
                    vx = 0;
                    vy = 0;
                    stuckTimer = 0;
                    holdingPlate = true;
                    break;
                }
            }
        }

        deltaX = x - prevX;
        rotation += deltaX / 7.0;

        // 4. Rolled off the wrong (left) side, blocked by a brick wall, or fell out -> reset ball & seesaw!
        if (holdingPlate) {
            return TickEvent.NONE;
        }
        if (homeSeesaw != null && launchedWrongSide && getCenterX() < homeSeesaw.getPivotX() - 62.0) {
            state = State.SPLASHED;
            respawnTimer = 0.50;
            return TickEvent.NONE;
        }
        if (hitWall || (Math.abs(vx) < 12.0 && Math.abs(vy) < 12.0)) {
            stuckTimer += dt;
        } else {
            stuckTimer = 0;
        }
        if (stuckTimer >= 1.1 || y > map.getHeightPx() + 16 || x < -16 || x > map.getWidthPx() + 16) {
            state = State.SPLASHED;
            respawnTimer = 0.65;
            return TickEvent.NONE;
        }

        return TickEvent.NONE;
    }

    private void resetToSeesaw() {
        this.state = State.PERCHED;
        this.x = startX;
        this.y = (homeSeesaw != null) ? (homeSeesaw.getSurfaceYAt(getCenterX()) - height) : startY;
        this.vx = 0;
        this.vy = 0;
        this.deltaX = 0;
        this.rotation = 0;
        this.stuckTimer = 0;
        this.launchedWrongSide = false;
    }

    public void render(Graphics2D g, SpriteBank sprites, int camX, int camY) {
        if (!isTangible()) {
            return;
        }
        int drawX = (int) Math.round(x) - camX;
        int drawY = (int) Math.round(y) - camY;
        int cx = drawX + 7;
        int cy = drawY + 7;

        AffineTransform prev = g.getTransform();
        g.rotate(rotation, cx, cy);
        g.drawImage(sprites.rollingBoulder.image(), drawX, drawY, null);
        g.setTransform(prev);
    }
}
