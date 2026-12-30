package com.acornhop.entity;

import com.acornhop.core.InputState;
import com.acornhop.gfx.PixelSprite;
import com.acornhop.gfx.SpriteBank;
import com.acornhop.world.TileMap;
import com.acornhop.world.TileType;

import java.awt.Graphics2D;
import java.util.List;

/**
 * Playable cozy woodland hero (Pip the Fox or Bramble the Frog).
 * Supports classic 2D Mario game-feel PLUS riding any tamed ally for unique abilities:
 *   - Riding Hopper Beetle  -> Double Jump & Ground Slam (smashes Bricks & Ice)!
 *   - Riding Winged Beetle  -> Free Flight!
 *   - Riding Water Spider   -> Walk & Skate across Water!
 */
public final class Player extends Entity {

    public enum ActionState {
        IDLE, RUN, JUMP, FALL
    }

    public record UpdateEvents(
        boolean jumped,
        boolean doubleJumped,
        boolean flyingFlap,
        boolean landed,
        boolean slammedGround,
        TileType shatteredTile,
        double shatterX,
        double shatterY,
        boolean skatingOnWater,
        boolean fellInWater,
        boolean touchedHazard,
        Critter.MountTickEvent mountEvent
    ) {}

    // Physics tuning constants (pixels & seconds)
    private static final double MAX_RUN_SPEED = 108.0;
    private static final double WATER_SKATE_SPEED = 132.0;
    private static final double FLIGHT_SPEED = 122.0;
    private static final double GROUND_ACCEL = 940.0;
    private static final double AIR_ACCEL = 660.0;
    private static final double GROUND_FRICTION = 880.0;
    private static final double AIR_DRAG = 180.0;

    private static final double GRAVITY = 610.0;
    private static final double FALL_GRAVITY_MULT = 1.22;
    private static final double JUMP_CUT_GRAVITY_MULT = 2.15;
    private static final double MAX_FALL_SPEED = 290.0;

    // Regular jump peaks at ~40px (2.5 tiles): clears a 2-block stack (32px), not 3 blocks (48px)
    private static final double JUMP_VELOCITY = -226.0;
    private static final double DOUBLE_JUMP_VELOCITY = -258.0;
    private static final double STOMP_BOUNCE_VELOCITY = -205.0;
    private static final double SLAM_SPEED = 390.0;
    private static final double SLAM_STARTUP_DURATION = 0.055;
    private static final double SLAM_SHATTER_REBOUND = -135.0;

    private static final double COYOTE_DURATION = 0.105;
    private static final double JUMP_BUFFER_DURATION = 0.115;

    private boolean facingLeft;
    private boolean onGround;
    private boolean onWaterSurface;
    private double coyoteTimer;
    private double jumpBufferTimer;
    private double invulnTimer;

    private Critter mountedAlly;
    private int airJumpsRemaining;
    private double flightParticleTimer;

    private boolean groundSlamming;
    private double slamStartupTimer;
    private boolean dismountHopping;
    private MovingPlatform standingPlatform;
    private RollingBoulder standingBoulder;

    private ActionState actionState = ActionState.IDLE;
    private double animTime;
    private double squashX = 1.0;
    private double squashY = 1.0;

    private int hearts = 5;
    private int maxHearts = 5;

    public Player(double x, double y) {
        this(x, y, 5);
    }

    public Player(double x, double y, int maxHearts) {
        super(x, y, 10, 13);
        this.maxHearts = Math.max(1, maxHearts);
        this.hearts = this.maxHearts;
    }

    public void mount(Critter ally) {
        if (mountedAlly != null) {
            mountedAlly.setMounted(false);
        }
        this.mountedAlly = ally;
        if (ally != null) {
            ally.setMounted(true);
            this.airJumpsRemaining = (ally.getVariant() == Critter.Variant.HOPPER) ? 1 : 0;
            this.vy = Math.min(this.vy, -95.0);
            this.squashX = 0.82;
            this.squashY = 1.20;
        }
    }

    /**
     * Dismounts the current ally with an optional hop, returning the former mount.
     * Hopping off a jumping ally (HOPPER) launches the hero forward in its facing direction
     * for a crisp extra half-jump arc!
     */
    public Critter dismount(boolean hopUp) {
        Critter prev = mountedAlly;
        if (prev != null) {
            prev.setMounted(false);
            mountedAlly = null;
            airJumpsRemaining = 0;
            onWaterSurface = false;
            groundSlamming = false;
            slamStartupTimer = 0;
            if (hopUp) {
                if (prev.getVariant() == Critter.Variant.HOPPER) {
                    double dir = facingLeft ? -1.0 : 1.0;
                    vy = -176.0; // ~50% of full jump height
                    vx = dir * Math.max(106.0, Math.abs(vx)); // ~half-jump forward reach in facing direction
                    dismountHopping = true;
                    squashX = 0.78;
                    squashY = 1.26;
                } else {
                    vy = -140.0;
                    dismountHopping = false;
                    squashX = 0.84;
                    squashY = 1.18;
                }
                onGround = false;
            }
        }
        return prev;
    }

    public boolean isMounted() { return mountedAlly != null && mountedAlly.isActive(); }
    public Critter getMountedAlly() { return isMounted() ? mountedAlly : null; }

    public Critter.Variant getMountVariant() {
        return isMounted() ? mountedAlly.getVariant() : null;
    }

    public boolean canWalkOnWater() {
        return getMountVariant() == Critter.Variant.WATER_STRIDER;
    }

    public void respawnAt(double spawnX, double spawnY) {
        dismount(false);
        this.x = spawnX;
        this.y = spawnY;
        this.vx = 0;
        this.vy = 0;
        this.onGround = false;
        this.onWaterSurface = false;
        this.coyoteTimer = 0;
        this.jumpBufferTimer = 0;
        this.groundSlamming = false;
        this.slamStartupTimer = 0;
        this.standingPlatform = null;
        this.standingBoulder = null;
        this.invulnTimer = 1.1;
        this.squashX = 1.0;
        this.squashY = 1.0;
    }

    public void resetHearts() {
        this.hearts = maxHearts;
    }

    public UpdateEvents update(double dt, InputState input, TileMap map) {
        return update(dt, input, map, List.of(), List.of(), List.of());
    }

    public UpdateEvents update(double dt, InputState input, TileMap map, List<MovingPlatform> movingPlatforms) {
        return update(dt, input, map, movingPlatforms, List.of(), List.of());
    }

    public UpdateEvents update(
        double dt,
        InputState input,
        TileMap map,
        List<MovingPlatform> movingPlatforms,
        List<SeesawPlatform> seesaws,
        List<RollingBoulder> boulders
    ) {
        animTime += dt;
        if (invulnTimer > 0) {
            invulnTimer = Math.max(0, invulnTimer - dt);
        }

        // Clean up mount if it was deactivated externally
        if (mountedAlly != null && !mountedAlly.isActive()) {
            mountedAlly = null;
            airJumpsRemaining = 0;
        }

        squashX += (1.0 - squashX) * Math.min(1.0, dt * 14.0);
        squashY += (1.0 - squashY) * Math.min(1.0, dt * 14.0);

        Critter.Variant mountKind = getMountVariant();
        boolean isFlyingMount = mountKind == Critter.Variant.FLYER;
        boolean isWaterMount = mountKind == Critter.Variant.WATER_STRIDER;
        boolean isDoubleJumpMount = mountKind == Critter.Variant.HOPPER;

        // Carry the hero smoothly with any sideways-moving platform or rolling boulder underfoot!
        if (standingPlatform != null && onGround && !isFlyingMount && !groundSlamming) {
            carryHorizontal(standingPlatform.getDeltaX(), map);
        } else if (standingBoulder != null && standingBoulder.isTangible() && onGround && !isFlyingMount && !groundSlamming) {
            carryHorizontal(standingBoulder.getDeltaX(), map);
        }

        // 1. Mid-air Ground Slam trigger — exclusive bulky Beetle-Bot (HOPPER) mount ability!
        if (isDoubleJumpMount && !onGround && !groundSlamming && input.isDownJustPressed()) {
            groundSlamming = true;
            slamStartupTimer = SLAM_STARTUP_DURATION;
            vx = 0;
            vy = -24.0;
            squashX = 1.26;
            squashY = 0.76;
        }
        if (!isDoubleJumpMount) {
            groundSlamming = false;
            slamStartupTimer = 0;
        }

        // 2. Horizontal input (locked straight downward during Ground Slam)
        int moveDir = 0;
        if (!groundSlamming) {
            if (input.isLeftHeld()) moveDir -= 1;
            if (input.isRightHeld()) moveDir += 1;
        }

        double maxSpeed = isFlyingMount
            ? FLIGHT_SPEED
            : (isWaterMount && onWaterSurface ? WATER_SKATE_SPEED : MAX_RUN_SPEED);

        if (groundSlamming) {
            vx = 0;
        } else if (moveDir != 0) {
            facingLeft = moveDir < 0;
            double accel = (onGround || isFlyingMount) ? GROUND_ACCEL : AIR_ACCEL;
            vx += moveDir * accel * dt;
            vx = Math.max(-maxSpeed, Math.min(maxSpeed, vx));
        } else {
            double decel = onGround ? (onWaterSurface ? GROUND_FRICTION * 0.45 : GROUND_FRICTION) : (isFlyingMount ? 420.0 : AIR_DRAG);
            if (Math.abs(vx) <= decel * dt) {
                vx = 0;
            } else {
                vx -= Math.signum(vx) * decel * dt;
            }
        }

        // 3. Vertical movement: Ground Slam, Free Flight, or Jump + Double Jump
        boolean jumped = false;
        boolean doubleJumped = false;
        boolean flyingFlap = false;

        if (groundSlamming) {
            if (slamStartupTimer > 0) {
                slamStartupTimer = Math.max(0, slamStartupTimer - dt);
                vy = 0;
            } else {
                vy = SLAM_SPEED;
                squashX = 0.72;
                squashY = 1.34;
            }
        } else if (isFlyingMount) {
            if (input.isUpHeld() || input.isJumpHeld()) {
                vy = Math.max(-124.0, vy - 560.0 * dt);
                flightParticleTimer += dt;
                if (flightParticleTimer >= 0.09) {
                    flightParticleTimer = 0;
                    flyingFlap = true;
                }
            } else if (input.isDownHeld()) {
                vy = Math.min(130.0, vy + 460.0 * dt);
            } else {
                // Automatic cozy hover: stays level in mid-air and maintains a hover cushion above any floor/water/magma!
                double floorDist = distanceToSurfaceBelow(map, movingPlatforms, seesaws, boulders, 22.0);
                double desiredClearance = 12.0;
                double bobVy = Math.sin(animTime * 4.2) * 7.5;
                double targetHoverVy;
                if (floorDist < desiredClearance) {
                    // Gently lift up to keep hovering off the floor (never clashes with floor!)
                    targetHoverVy = -Math.min(75.0, (desiredClearance - floorDist) * 10.0) + bobVy * 0.4;
                } else {
                    targetHoverVy = bobVy;
                }
                vy += (targetHoverVy - vy) * Math.min(1.0, dt * 10.0);
            }
            onGround = false;
        } else {
            if (onGround) {
                coyoteTimer = COYOTE_DURATION;
                if (isDoubleJumpMount) {
                    airJumpsRemaining = 1;
                }
            } else {
                coyoteTimer = Math.max(0, coyoteTimer - dt);
            }

            if (input.isJumpJustPressed()) {
                jumpBufferTimer = JUMP_BUFFER_DURATION;
            } else {
                jumpBufferTimer = Math.max(0, jumpBufferTimer - dt);
            }

            if (jumpBufferTimer > 0 && coyoteTimer > 0) {
                vy = JUMP_VELOCITY;
                onGround = false;
                onWaterSurface = false;
                coyoteTimer = 0;
                jumpBufferTimer = 0;
                squashX = 0.78;
                squashY = 1.24;
                jumped = true;
            } else if (input.isJumpJustPressed() && !onGround && isDoubleJumpMount && airJumpsRemaining > 0) {
                vy = DOUBLE_JUMP_VELOCITY;
                airJumpsRemaining--;
                jumpBufferTimer = 0;
                squashX = 0.74;
                squashY = 1.28;
                doubleJumped = true;
            }

            if (vy >= 0 || onGround) {
                dismountHopping = false;
            }
            double gravityMult = 1.0;
            if (vy > 0) {
                gravityMult = FALL_GRAVITY_MULT;
            } else if (vy < 0 && !input.isJumpHeld() && !dismountHopping) {
                gravityMult = JUMP_CUT_GRAVITY_MULT;
            }
            vy = Math.min(MAX_FALL_SPEED, vy + GRAVITY * gravityMult * dt);
        }

        // 3.5 Directional Wind Currents — fierce enough that a flying Wing-Bot CANNOT enter or fly through even slightly!
        //     - 'v' (WIND_DOWN)      : impenetrable down-draft wall for flying Wing-Bots; presses high jumps down
        //     - '[' (WIND_LEFT)      : fierce headwind blowing flying Wing-Bots strongly backwards
        //     - 'b' (WIND_BACK_DOWN) : fierce curved gale blowing backwards & down a hill face
        if (isFlyingMount && y < 2.0) {
            y = 2.0;
            if (vy < 0) vy = 0;
        }
        if (isFlyingMount) {
            // Check full Wing-Bot hitbox (plus slight headroom so you can't skim underneath a down-draft!)
            TileType currentWind = findWindInBox(map, x, y - 5.0, width, height + 5.0);
            if (currentWind != null) {
                switch (currentWind) {
                    case WIND_DOWN -> {
                        vx = 0;
                        vy = Math.max(vy + 1800.0 * dt, 260.0);
                    }
                    case WIND_LEFT -> {
                        vx = Math.min(vx - 1800.0 * dt, -260.0);
                        vy = Math.max(vy + 600.0 * dt, 90.0);
                    }
                    case WIND_BACK_DOWN -> {
                        vx = Math.min(vx - 1800.0 * dt, -260.0);
                        vy = Math.max(vy + 1800.0 * dt, 260.0);
                    }
                    default -> {}
                }
            } else {
                // Next-step lookahead: reject even 1px of horizontal or upward flight into a wind zone!
                TileType nextHorizWind = findWindInBox(map, x + vx * dt, y - 5.0, width, height + 5.0);
                if (nextHorizWind != null) {
                    if (nextHorizWind == TileType.WIND_LEFT || nextHorizWind == TileType.WIND_BACK_DOWN) {
                        vx = -220.0;
                    } else if (vx > 0) {
                        vx = -175.0;
                    } else if (vx < 0) {
                        vx = 175.0;
                    }
                    vy = Math.max(vy, nextHorizWind == TileType.WIND_LEFT ? 95.0 : 220.0);
                }
                TileType nextVertWind = findWindInBox(map, x, (y + vy * dt) - 5.0, width, height + 5.0);
                if (nextVertWind != null && vy < 0) {
                    vy = 220.0;
                    vx *= 0.25;
                }
            }
        } else {
            int windCol = (int) Math.floor(getCenterX() / TileMap.TILE_SIZE);
            int windRow = (int) Math.floor(getCenterY() / TileMap.TILE_SIZE);
            if (map.isWindDownAt(windCol, windRow) && !onGround) {
                vy = Math.min(MAX_FALL_SPEED, vy + 460.0 * dt);
            }
        }

        // 4. Axis-separated collision
        moveHorizontal(dt, map, boulders, isWaterMount);

        boolean wasOnGround = onGround;
        VerticalResult vRes = moveVertical(dt, map, movingPlatforms, seesaws, boulders, isWaterMount, wasOnGround);
        boolean landed = !wasOnGround && onGround && !vRes.slammed;
        if (landed) {
            squashX = 1.24;
            squashY = 0.78;
        }

        // Keep mounted ally synced directly underneath the hero & drain riding stamina
        Critter.MountTickEvent mountEvent = Critter.MountTickEvent.NONE;
        if (mountedAlly != null) {
            mountEvent = mountedAlly.syncWithRider(getCenterX(), y + height, facingLeft, dt);
            if (mountEvent == Critter.MountTickEvent.ALLY_COLLAPSED) {
                mountedAlly = null;
                airJumpsRemaining = 0;
                onWaterSurface = false;
                vy = Math.min(vy, -135.0);
                onGround = false;
            }
        }

        // 5. Water & Elemental Hazard check (Fire, Magma, Burning Bush)
        boolean fellInWater = false;
        boolean touchedHazard = false;
        int centerCol = (int) Math.floor(getCenterX() / TileMap.TILE_SIZE);
        int midRow = (int) Math.floor(getCenterY() / TileMap.TILE_SIZE);
        int footRow = (int) Math.floor((y + height - 2) / TileMap.TILE_SIZE);
        if (!isWaterMount && map.isWaterAt(centerCol, footRow)) {
            fellInWater = true;
        }
        if (map.isHazardAt(centerCol, midRow) || map.isHazardAt(centerCol, footRow)) {
            touchedHazard = true;
        }

        // 6. Animation state
        if (!onGround) {
            actionState = vy < 0 ? ActionState.JUMP : ActionState.FALL;
        } else if (Math.abs(vx) > 8.0) {
            actionState = ActionState.RUN;
        } else {
            actionState = ActionState.IDLE;
        }

        boolean skating = isWaterMount && onWaterSurface && Math.abs(vx) > 15.0;
        return new UpdateEvents(
            jumped,
            doubleJumped,
            flyingFlap,
            landed,
            vRes.slammed,
            vRes.shatteredTile,
            vRes.shatterX,
            vRes.shatterY,
            skating,
            fellInWater,
            touchedHazard,
            mountEvent
        );
    }

    /** Returns the first wind tile overlapping the given world-space AABB, or {@code null} if none. */
    private static TileType findWindInBox(TileMap map, double bx, double by, double bw, double bh) {
        int leftCol = (int) Math.floor(bx / TileMap.TILE_SIZE);
        int rightCol = (int) Math.floor((bx + bw - 0.001) / TileMap.TILE_SIZE);
        int topRow = Math.max(0, (int) Math.floor(by / TileMap.TILE_SIZE));
        int bottomRow = Math.max(0, (int) Math.floor((by + bh - 0.001) / TileMap.TILE_SIZE));
        for (int r = topRow; r <= bottomRow; r++) {
            for (int c = leftCol; c <= rightCol; c++) {
                TileType t = map.getTile(c, r);
                if (t.isWind()) {
                    return t;
                }
            }
        }
        return null;
    }

    /** Measures vertical pixels from the hero's feet to the nearest floor, log, water, hazard, platform, or boulder below. */
    private double distanceToSurfaceBelow(
        TileMap map,
        List<MovingPlatform> movingPlatforms,
        List<SeesawPlatform> seesaws,
        List<RollingBoulder> boulders,
        double maxCheckPx
    ) {
        double bottom = y + height;
        int leftCol = (int) Math.floor((x + 1) / TileMap.TILE_SIZE);
        int rightCol = (int) Math.floor((x + width - 1) / TileMap.TILE_SIZE);
        int startRow = (int) Math.floor(bottom / TileMap.TILE_SIZE);
        int endRow = (int) Math.floor((bottom + maxCheckPx) / TileMap.TILE_SIZE);

        double best = maxCheckPx + 1.0;
        for (int r = startRow; r <= endRow; r++) {
            double tileTop = r * TileMap.TILE_SIZE;
            if (tileTop < bottom - 2.0) {
                continue;
            }
            for (int c = leftCol; c <= rightCol; c++) {
                TileType t = map.getTile(c, r);
                if (t.isSolid() || t.isOneWay() || t.isWater() || t.isHazard()) {
                    best = Math.min(best, tileTop - bottom);
                }
            }
        }
        for (MovingPlatform mp : movingPlatforms) {
            if (x + width - 1 > mp.getX() && x + 1 < mp.getX() + mp.getWidth()) {
                double dist = mp.getY() - bottom;
                if (dist >= -2.0 && dist <= maxCheckPx) {
                    best = Math.min(best, Math.max(0.0, dist));
                }
            }
        }
        for (SeesawPlatform sp : seesaws) {
            if (sp.spansX(getCenterX())) {
                double dist = sp.getSurfaceYAt(getCenterX()) - bottom;
                if (dist >= -2.0 && dist <= maxCheckPx) {
                    best = Math.min(best, Math.max(0.0, dist));
                }
            }
        }
        for (RollingBoulder b : boulders) {
            if (b.isTangible() && x + width - 1 > b.getX() && x + 1 < b.getX() + b.getWidth()) {
                double dist = b.getY() - bottom;
                if (dist >= -2.0 && dist <= maxCheckPx) {
                    best = Math.min(best, Math.max(0.0, dist));
                }
            }
        }
        return best;
    }

    private void carryHorizontal(double dx, TileMap map) {
        if (Math.abs(dx) < 1e-6) {
            return;
        }
        x += dx;
        int topRow = (int) Math.floor((y + 1) / TileMap.TILE_SIZE);
        int bottomRow = (int) Math.floor((y + height - 1) / TileMap.TILE_SIZE);
        if (dx > 0) {
            int rightCol = (int) Math.floor((x + width) / TileMap.TILE_SIZE);
            for (int r = topRow; r <= bottomRow; r++) {
                if (map.isSolidAt(rightCol, r)) {
                    x = rightCol * TileMap.TILE_SIZE - width - 0.001;
                    break;
                }
            }
        } else {
            int leftCol = (int) Math.floor(x / TileMap.TILE_SIZE);
            for (int r = topRow; r <= bottomRow; r++) {
                if (map.isSolidAt(leftCol, r)) {
                    x = (leftCol + 1) * TileMap.TILE_SIZE + 0.001;
                    break;
                }
            }
        }
    }

    private void moveHorizontal(double dt, TileMap map, List<RollingBoulder> boulders, boolean waterWalker) {
        x += vx * dt;
        int topRow = (int) Math.floor((y + 1) / TileMap.TILE_SIZE);
        int bottomRow = (int) Math.floor((y + height - 1) / TileMap.TILE_SIZE);

        if (vx > 0) {
            int rightCol = (int) Math.floor((x + width) / TileMap.TILE_SIZE);
            for (int r = topRow; r <= bottomRow; r++) {
                if (map.isSolidAt(rightCol, r)) {
                    // Smooth step-up onto shore/ice when water-skating 1-4px below tile top (prevents tripping!)
                    double tileTop = r * TileMap.TILE_SIZE;
                    if (waterWalker && r == bottomRow && (y + height) <= tileTop + 4.0 && !map.isSolidAt(rightCol, r - 1)) {
                        y = tileTop - height;
                        continue;
                    }
                    x = rightCol * TileMap.TILE_SIZE - width - 0.001;
                    vx = 0;
                    break;
                }
            }
        } else if (vx < 0) {
            int leftCol = (int) Math.floor(x / TileMap.TILE_SIZE);
            for (int r = topRow; r <= bottomRow; r++) {
                if (map.isSolidAt(leftCol, r)) {
                    double tileTop = r * TileMap.TILE_SIZE;
                    if (waterWalker && r == bottomRow && (y + height) <= tileTop + 4.0 && !map.isSolidAt(leftCol, r - 1)) {
                        y = tileTop - height;
                        continue;
                    }
                    x = (leftCol + 1) * TileMap.TILE_SIZE + 0.001;
                    vx = 0;
                    break;
                }
            }
        }

        // Heavy puzzle boulders are tangible & solid horizontally — too heavy to push around!
        for (RollingBoulder b : boulders) {
            if (!b.isTangible()) {
                continue;
            }
            if (y + height > b.getY() + 4.0 && y < b.getY() + b.getHeight() - 1.0) {
                if (x + width > b.getX() && x < b.getX() + b.getWidth()) {
                    if (getCenterX() < b.getCenterX()) {
                        x = b.getX() - width - 0.001;
                        if (vx > 0) vx = 0;
                    } else {
                        x = b.getX() + b.getWidth() + 0.001;
                        if (vx < 0) vx = 0;
                    }
                }
            }
        }
    }

    private record VerticalResult(
        boolean slammed,
        TileType shatteredTile,
        double shatterX,
        double shatterY
    ) {
        static final VerticalResult NONE = new VerticalResult(false, null, 0, 0);
    }

    private VerticalResult moveVertical(
        double dt,
        TileMap map,
        List<MovingPlatform> movingPlatforms,
        List<SeesawPlatform> seesaws,
        List<RollingBoulder> boulders,
        boolean waterWalker,
        boolean wasOnGround
    ) {
        double prevBottom = y + height;
        y += vy * dt;
        onGround = false;
        onWaterSurface = false;
        standingPlatform = null;
        standingBoulder = null;

        int leftCol = (int) Math.floor((x + 1) / TileMap.TILE_SIZE);
        int rightCol = (int) Math.floor((x + width - 1) / TileMap.TILE_SIZE);

        if (vy >= 0) {
            // 1. Tangible heavy puzzle boulders — hero can land & stand right on top of them!
            for (RollingBoulder b : boulders) {
                if (b.isTangible() && x + width - 1 > b.getX() && x + 1 < b.getX() + b.getWidth()) {
                    double ballTop = b.getY();
                    if (prevBottom <= ballTop + 5.0 && y + height >= ballTop) {
                        y = ballTop - height;
                        vy = 0;
                        onGround = true;
                        standingBoulder = b;
                        if (groundSlamming) {
                            groundSlamming = false;
                            squashX = 1.38;
                            squashY = 0.65;
                            return new VerticalResult(true, null, 0, 0);
                        }
                        return VerticalResult.NONE;
                    }
                }
            }

            // 2. Tangible tilting seesaw platforms — hero can land & walk along the plank!
            for (SeesawPlatform sp : seesaws) {
                if (sp.spansX(getCenterX())) {
                    double surfY = sp.getSurfaceYAt(getCenterX());
                    double slopeMargin = wasOnGround ? 5.0 : 0.0;
                    if (prevBottom <= surfY + 6.0 && y + height >= surfY - slopeMargin) {
                        y = surfY - height;
                        vy = 0;
                        onGround = true;
                        if (groundSlamming) {
                            groundSlamming = false;
                            squashX = 1.38;
                            squashY = 0.65;
                            return new VerticalResult(true, null, 0, 0);
                        }
                        return VerticalResult.NONE;
                    }
                }
            }

            // 3. Check one-way sideways-moving sky platforms!
            for (MovingPlatform mp : movingPlatforms) {
                if (x + width - 1 > mp.getX() && x + 1 < mp.getX() + mp.getWidth()) {
                    double platTop = mp.getY();
                    if (prevBottom <= platTop + 4.0 && y + height >= platTop) {
                        y = platTop - height;
                        vy = 0;
                        onGround = true;
                        standingPlatform = mp;
                        if (groundSlamming) {
                            groundSlamming = false;
                            squashX = 1.38;
                            squashY = 0.65;
                            return new VerticalResult(true, null, 0, 0);
                        }
                        return VerticalResult.NONE;
                    }
                }
            }

            int bottomRow = (int) Math.floor((y + height) / TileMap.TILE_SIZE);
            for (int c = leftCol; c <= rightCol; c++) {
                TileType tile = map.getTile(c, bottomRow);
                double tileTop = bottomRow * TileMap.TILE_SIZE;

                boolean hitsSolid = tile.isSolid();
                boolean hitsOneWay = tile.isOneWay() && prevBottom <= tileTop + 3.0;
                boolean hitsWaterWalk = waterWalker && tile.isWater() && !map.isWaterAt(c, bottomRow - 1)
                    && prevBottom <= tileTop + 6.0;

                if (hitsSolid || hitsOneWay || hitsWaterWalk) {
                    // Seat water-skating Strider-Bot flush with Ice/Grass top so water<->ice transitions never trip!
                    y = tileTop - height;

                    // Ground Slam impact: shatter any STONE bricks or frozen ICE blocks directly underneath!
                    if (groundSlamming) {
                        groundSlamming = false;
                        TileType brokenType = null;
                        double breakX = getCenterX();
                        double breakY = bottomRow * TileMap.TILE_SIZE + 8;
                        for (int sc = leftCol; sc <= rightCol; sc++) {
                            TileType shattered = map.shatterBySlam(sc, bottomRow);
                            if (shattered != null) {
                                brokenType = shattered;
                                breakX = sc * TileMap.TILE_SIZE + 8;
                            }
                        }
                        if (brokenType != null) {
                            vy = SLAM_SHATTER_REBOUND;
                            onGround = false;
                            squashX = 1.34;
                            squashY = 0.68;
                            return new VerticalResult(true, brokenType, breakX, breakY);
                        }
                        vy = 0;
                        onGround = true;
                        onWaterSurface = hitsWaterWalk;
                        squashX = 1.38;
                        squashY = 0.65;
                        return new VerticalResult(true, null, 0, 0);
                    }

                    vy = 0;
                    onGround = true;
                    onWaterSurface = hitsWaterWalk;
                    break;
                }
            }
        } else {
            int topRow = (int) Math.floor(y / TileMap.TILE_SIZE);
            for (int c = leftCol; c <= rightCol; c++) {
                if (map.isSolidAt(c, topRow)) {
                    y = (topRow + 1) * TileMap.TILE_SIZE + 0.001;
                    vy = 0;
                    break;
                }
            }
        }
        return VerticalResult.NONE;
    }

    public void bounceOffCritter() {
        groundSlamming = false;
        vy = STOMP_BOUNCE_VELOCITY;
        onGround = false;
        if (getMountVariant() == Critter.Variant.HOPPER) {
            airJumpsRemaining = 1;
        }
        squashX = 0.80;
        squashY = 1.22;
    }

    /** Returns true if damage was applied (not currently invulnerable). */
    public boolean takeCozyBump(double fromCenterX) {
        if (invulnTimer > 0) {
            return false;
        }
        hearts = Math.max(0, hearts - 1);
        invulnTimer = 1.35;
        vy = -155.0;
        vx = (getCenterX() < fromCenterX) ? -90.0 : 90.0;
        onGround = false;
        squashX = 1.20;
        squashY = 0.82;
        return true;
    }

    public boolean isFallingOn(Entity target) {
        return vy > 0 && (y + height - vy * 0.03) <= target.getY() + target.getHeight() * 0.65;
    }

    public void render(Graphics2D g, SpriteBank allSprites, SpriteBank.HeroSprites heroSprites, int camX, int camY) {
        if (invulnTimer > 0 && ((int) (invulnTimer * 16) % 2 == 0)) {
            return;
        }

        // Draw mounted ally snugly beneath the hero first!
        int riderLift = 0;
        if (isMounted()) {
            mountedAlly.render(g, allSprites, camX, camY);
            riderLift = 7;
        }

        PixelSprite frame = isMounted()
            ? (Math.abs(vx) > 10 ? heroSprites.jump() : heroSprites.idle0())
            : switch (actionState) {
                case IDLE -> ((int) (animTime * 2.2) % 2 == 0) ? heroSprites.idle0() : heroSprites.idle1();
                case RUN -> ((int) (animTime * 10.0) % 2 == 0) ? heroSprites.run0() : heroSprites.run1();
                case JUMP -> heroSprites.jump();
                case FALL -> heroSprites.fall();
            };

        int drawW = (int) Math.round(frame.width() * squashX);
        int drawH = (int) Math.round(frame.height() * squashY);

        int footX = (int) Math.round(x + width * 0.5) - camX;
        int footY = (int) Math.round(y + height) - camY - riderLift;
        int drawX = footX - drawW / 2;
        int drawY = footY - drawH;

        g.drawImage(frame.image(facingLeft), drawX, drawY, drawW, drawH, null);
    }

    public void triggerCastJuice() {
        squashX = 1.18;
        squashY = 0.88;
    }

    /** Gently lifts the hero on top of a newly sprouted bush block so they never get stuck inside it! */
    public void liftOntoTopOfTile(double tileTopY) {
        this.y = tileTopY - height;
        this.vy = Math.min(this.vy, -85.0);
        this.onGround = false;
        this.squashX = 0.84;
        this.squashY = 1.18;
    }

    /** Smoothly seats the Strider-Bot rider flush on a newly frozen/sprouted tile without bouncing. */
    public void snapFeetToSurface(double tileTopY) {
        if (this.y + this.height > tileTopY && this.y + this.height <= tileTopY + 8.0) {
            this.y = tileTopY - this.height;
            this.vy = Math.min(0, this.vy);
            this.onGround = true;
        }
    }

    /** Revives the hero right where a sacrificing tamed ally stood, without consuming a heart! */
    public void reviveAtAlly(double allyX, double allyY) {
        dismount(false);
        this.x = allyX + 2;
        this.y = allyY - 2;
        this.vx = 0;
        this.vy = -175.0;
        this.onGround = false;
        this.onWaterSurface = false;
        this.coyoteTimer = 0;
        this.jumpBufferTimer = 0;
        this.groundSlamming = false;
        this.slamStartupTimer = 0;
        this.standingPlatform = null;
        this.standingBoulder = null;
        this.invulnTimer = 1.6;
        this.squashX = 0.76;
        this.squashY = 1.28;
    }

    public boolean isInvulnerable() { return invulnTimer > 0; }
    public void loseOneHeart() { hearts = Math.max(0, hearts - 1); }
    public boolean healOneHeart() {
        if (hearts < maxHearts) {
            hearts++;
            return true;
        }
        return false;
    }

    /** Permanently increases the hero's maxHearts and immediately fills the newly gained heart! */
    public void upgradeMaxHearts(int newMaxHearts) {
        if (newMaxHearts > this.maxHearts) {
            int gained = newMaxHearts - this.maxHearts;
            this.maxHearts = newMaxHearts;
            this.hearts = Math.min(this.maxHearts, this.hearts + gained);
        }
    }

    public int getHearts() { return hearts; }
    public int getMaxHearts() { return maxHearts; }
    public boolean isOnGround() { return onGround; }
    public boolean isGroundSlamming() { return groundSlamming; }
    public boolean isOnWaterSurface() { return onWaterSurface; }
    public boolean isFacingLeft() { return facingLeft; }
    public double getVx() { return vx; }
    public double getVy() { return vy; }
}
