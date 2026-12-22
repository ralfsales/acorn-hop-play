package com.acornhop.entity;

import com.acornhop.gfx.SpriteBank;
import com.acornhop.world.TileMap;
import com.acornhop.world.TileType;

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.util.List;

/**
 * A heavy carved Acorn-Stone puzzle ball that starts perched on a {@link SeesawPlatform}.
 * Tilt the platform by burning its lake-side support bush (or growing the opposite bush)
 * to send the ball rolling across frozen Ice paths and into a {@link PuzzleGate} socket!
 * If it splashes into unfrozen Water or gets blocked by a wall, it safely respawns back on its seesaw.
 */
public final class RollingBoulder extends Entity {

    public enum State {
        PERCHED,
        ROLLING,
        SPLASHED,
        LOCKED
    }

    public enum TickEvent {
        NONE,
        LAUNCHED,
        SPLASHED_IN_WATER,
        RESPAWNED,
        SOCKET_LOCKED
    }

    private static final double GRAVITY = 560.0;
    private static final double MAX_FALL = 260.0;
    private static final double LAUNCH_SPEED = 86.0;
    private static final double ICE_CRUISE_SPEED = 112.0;
    private static final double GROUND_CRUISE_SPEED = 82.0;
    private static final double RESPAWN_DELAY = 1.35;

    private final SeesawPlatform homeSeesaw;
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
    private PuzzleGate lockedGate;

    public RollingBoulder(SeesawPlatform homeSeesaw) {
        super(homeSeesaw.getPivotX() - 7.0, homeSeesaw.getSurfaceYAt(homeSeesaw.getPivotX()) - 14.0, 14, 14);
        this.homeSeesaw = homeSeesaw;
        this.startX = this.x;
        this.startY = this.y;
    }

    public State getState() { return state; }
    public PuzzleGate getLockedGate() { return lockedGate; }
    public double getDeltaX() { return deltaX; }
    public boolean isTangible() { return state != State.SPLASHED; }

    public TickEvent update(double dt, TileMap map, List<PuzzleGate> gates) {
        deltaX = 0;
        if (state == State.LOCKED) {
            return TickEvent.NONE;
        }

        if (state == State.SPLASHED) {
            respawnTimer -= dt;
            if (respawnTimer <= 0) {
                if (launchedWrongSide) {
                    // If tilted the wrong way by burning the left bush, gently sprout it back so you can retry!
                    map.restoreBushIfAir(homeSeesaw.getLeftBushCol(), homeSeesaw.getSupportRow());
                }
                resetToSeesaw();
                return TickEvent.RESPAWNED;
            }
            return TickEvent.NONE;
        }

        if (state == State.PERCHED) {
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
            return TickEvent.NONE;
        }

        // state == ROLLING
        // 1. Follow home seesaw surface while still on the plank!
        boolean onSeesaw = false;
        if (homeSeesaw.spansX(getCenterX())) {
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

        // 2. Horizontal movement & solid wall collision
        double prevX = x;
        x += vx * dt;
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

        // 3. Vertical movement & surface interaction (ICE glides fast! WATER splashes & resets!)
        if (!onSeesaw) {
            y += vy * dt;
            int centerCol = (int) Math.floor(getCenterX() / TileMap.TILE_SIZE);
            int footRow = (int) Math.floor((y + height) / TileMap.TILE_SIZE);
            TileType under = map.getTile(centerCol, footRow);

            if (under.isWater()) {
                // Unfrozen lake! Splash and schedule a friendly respawn back on the seesaw!
                state = State.SPLASHED;
                respawnTimer = RESPAWN_DELAY;
                return TickEvent.SPLASHED_IN_WATER;
            }
            if (under.isSolid() || under.isOneWay()) {
                y = footRow * TileMap.TILE_SIZE - height;
                vy = 0;
                // Maintain smooth momentum across frozen ICE and flat shore stones!
                double dir = vx >= 0 ? 1.0 : -1.0;
                if (Math.abs(vx) > 6.0) {
                    if (under == TileType.ICE) {
                        // Slick frozen ice accelerates & maintains brisk glide speed!
                        vx += dir * 95.0 * dt;
                        if (Math.abs(vx) > ICE_CRUISE_SPEED) vx = dir * ICE_CRUISE_SPEED;
                    } else {
                        // Steady cozy roll on grass/stone toward the socket
                        double target = dir * GROUND_CRUISE_SPEED;
                        vx += (target - vx) * Math.min(1.0, dt * 3.5);
                    }
                }
            }
        }

        deltaX = x - prevX;
        rotation += deltaX / 7.0;

        // 4. Check weighted Floor Sockets on PuzzleGates (opens ALL iron bar gates paired to this socket!)
        for (PuzzleGate gate : gates) {
            if (!gate.isOpen() && getBounds().intersects(gate.getSocketBounds())) {
                for (PuzzleGate linked : gates) {
                    if (linked.sharesSocketWith(gate)) {
                        linked.unlock();
                    }
                }
                this.lockedGate = gate;
                this.state = State.LOCKED;
                this.x = gate.getSocketCenterX() - width * 0.5;
                this.y = gate.getSocketBottomY() - height - 2;
                this.vx = 0;
                this.vy = 0;
                return TickEvent.SOCKET_LOCKED;
            }
        }

        // 5. Rolled off the wrong (left) side, blocked by a wall, or out-of-bounds -> respawn neatly back on top of the seesaw!
        if (launchedWrongSide && getCenterX() < homeSeesaw.getPivotX() - 62.0) {
            state = State.SPLASHED;
            respawnTimer = 0.45;
            return TickEvent.NONE;
        }
        if (hitWall || Math.abs(vx) < 12.0) {
            stuckTimer += dt;
        } else {
            stuckTimer = 0;
        }
        if (stuckTimer >= 1.2 || y > map.getHeightPx() + 16 || x < -16 || x > map.getWidthPx() + 16) {
            state = State.SPLASHED;
            respawnTimer = 0.65;
            return TickEvent.NONE;
        }

        return TickEvent.NONE;
    }

    private void resetToSeesaw() {
        this.state = State.PERCHED;
        this.x = startX;
        this.y = homeSeesaw.getSurfaceYAt(getCenterX()) - height;
        this.vx = 0;
        this.vy = 0;
        this.rotation = 0;
        this.stuckTimer = 0;
    }

    public void render(Graphics2D g, SpriteBank sprites, int camX, int camY) {
        if (state == State.SPLASHED) {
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
