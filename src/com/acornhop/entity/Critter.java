package com.acornhop.entity;

import com.acornhop.core.ElementType;
import com.acornhop.gfx.Palette;
import com.acornhop.gfx.PixelSprite;
import com.acornhop.gfx.SpriteBank;
import com.acornhop.world.TileMap;

import java.awt.Color;
import java.awt.Graphics2D;
import java.util.List;

/**
 * Cozy woodland Ally/Foe critter in three rideable variants:
 *  - HOPPER:        Jumping Moss-Beetle  -> Mount ability: Double Jump & Ground Slam!
 *  - FLYER:         Winged Flying Beetle -> Mount ability: Free Flight + Secondary: Glows in the Dark!
 *  - WATER_STRIDER: Pond Water Spider    -> Mount ability: Walk & Skate over Water!
 */
public final class Critter extends Entity {

    public enum Variant {
        HOPPER("Beetle-Bot", "2xJump+Slam"),
        FLYER("Wing-Bot", "Fly+Glow"),
        WATER_STRIDER("Strider-Bot", "Water");

        private final String displayName;
        private final String mountTag;

        Variant(String displayName, String mountTag) {
            this.displayName = displayName;
            this.mountTag = mountTag;
        }

        public String displayName() { return displayName; }
        public String mountTag() { return mountTag; }
    }

    public enum HitOutcome {
        SUPER_EFFECTIVE_KO,
        DAMAGED,
        DEFEATED,
        RESISTED
    }

    public enum MountTickEvent {
        NONE,
        LOW_STAMINA_WARN,
        HP_DRAINED,
        ALLY_COLLAPSED
    }

    public static final int MAX_TAME_POINTS = 3;
    public static final int MAX_WILD_HP = 2;
    public static final int MAX_ALLY_HP = 3;
    public static final double ALLY_BASE_DAMAGE = 0.5;
    public static final double ALLY_ADVANTAGE_DAMAGE = 1.0;
    public static final double MAX_MOUNT_STAMINA = 5.0;
    public static final double STAMINA_REGEN_RATE = 2.0; // Full cool-off in 2.5s while dismounted

    private static final double WILD_WALK_SPEED = 28.0;
    private static final double WILD_FLY_SPEED = 32.0;
    private static final double WILD_WATER_SPEED = 36.0;
    private static final double TAMED_GROUND_SPEED = 74.0;
    private static final double TAMED_FLY_SPEED = 88.0;
    private static final double GRAVITY = 560.0;
    private static final double BATTLE_DETECT_RANGE = 92.0;
    private static final double ATTACK_ENGAGE_DELAY = 2.2;
    private static final double POST_BATTLE_COOLDOWN = 2.6;

    private final Variant variant;
    private final ElementType element;
    private double startX;
    private double startY;
    private boolean movingLeft = true;
    private boolean onGround;
    private double animTime;
    private double wildHopTimer;
    private double releaseGraceTimer;

    public record AllyDamageResult(boolean tookDamage, double damageTaken, boolean typeAdvantage, boolean defeated) {
        public static final AllyDamageResult NONE = new AllyDamageResult(false, 0.0, false, false);
    }

    private int hp = MAX_WILD_HP;
    private int allyHalfHp = MAX_ALLY_HP * 2; // Exact 0.5 HP increments (0..6 -> 0.0..3.0 HP)
    private double allyDamageInvuln;
    private double stamina = MAX_MOUNT_STAMINA;
    private boolean lowStaminaWarned;
    private double hurtFlashTimer;
    private double happyChirpTimer;
    private boolean tamed;
    private boolean mounted;
    private boolean parkedOnPlate;
    private int tameProgress;
    private double tameFlashTimer;
    private double vineTrapTimer;
    private double battleCooldown;
    private double engageDelayTimer;
    private Critter pendingTarget;
    private boolean teleportedThisTick;

    public Critter(double x, double y) {
        this(x, y, Variant.HOPPER, ElementType.GRASS);
    }

    public Critter(double x, double y, Variant variant) {
        this(x, y, variant, switch (variant) {
            case FLYER -> ElementType.FIRE;
            case WATER_STRIDER -> ElementType.WATER;
            case HOPPER -> ElementType.GRASS;
        });
    }

    public Critter(double x, double y, Variant variant, ElementType element) {
        super(x, y, 14, 11);
        this.variant = variant;
        this.element = element;
        this.startX = x;
        this.startY = y;
        this.vx = switch (variant) {
            case FLYER -> -WILD_FLY_SPEED;
            case WATER_STRIDER -> -WILD_WATER_SPEED;
            case HOPPER -> -WILD_WALK_SPEED;
        };
        this.wildHopTimer = 1.1 + ((x * 0.03) % 1.4);
    }

    public Critter copy() {
        return new Critter(startX, startY, variant, element);
    }

    /** Creates an already-tamed copy of this ally (used when carrying your squad into the next level). */
    public Critter createTamedCopyAt(double spawnX, double spawnY) {
        Critter ally = new Critter(spawnX, spawnY, variant, element);
        ally.tamed = true;
        ally.tameProgress = MAX_TAME_POINTS;
        ally.allyHalfHp = MAX_ALLY_HP * 2;
        ally.stamina = MAX_MOUNT_STAMINA;
        return ally;
    }

    public Variant getVariant() { return variant; }
    public ElementType getElement() { return element; }
    public int getHp() { return hp; }
    public double getAllyHp() { return allyHalfHp * 0.5; }
    public String formatAllyHp() {
        return (allyHalfHp % 2 == 0) ? String.valueOf(allyHalfHp / 2) : (allyHalfHp / 2) + ".5";
    }
    public boolean isDamaged() { return tamed && active && allyHalfHp < MAX_ALLY_HP * 2; }
    public boolean isDamageInvulnerable() { return allyDamageInvuln > 0; }
    public boolean isExhausted() { return tamed && active && stamina < MAX_MOUNT_STAMINA - 0.15; }
    public boolean needsCare() { return tamed && active && !mounted && (isDamaged() || isExhausted()); }
    public boolean isHappyChirping() { return happyChirpTimer > 0; }

    /**
     * Feeds a tossed Acorn to this tamed Robo-Bug ally:
     * restores +1.0 Ally HP (up to {@link #MAX_ALLY_HP}), refreshes riding stamina (+55%),
     * and plays a joyful chirp & hop animation! Returns true if Ally HP increased.
     */
    public boolean feedAcorn() {
        if (!tamed || !active) {
            return false;
        }
        boolean healedHp = allyHalfHp < MAX_ALLY_HP * 2;
        if (healedHp) {
            allyHalfHp = Math.min(MAX_ALLY_HP * 2, allyHalfHp + 2);
        }
        stamina = Math.min(MAX_MOUNT_STAMINA, stamina + MAX_MOUNT_STAMINA * 0.55);
        if (stamina > 1.4) {
            lowStaminaWarned = false;
        }
        happyChirpTimer = 1.25;
        tameFlashTimer = 0.45;
        if (variant != Variant.FLYER && !mounted && !parkedOnPlate) {
            vy = -135.0;
        }
        return healedHp;
    }

    /**
     * Applies direct combat or elemental hazard damage to this tamed ally:
     *  - Standard hit: 0.5 HP (1 half-HP)
     *  - Type-advantage hit (attackerElement > ally element): 1.0 HP (2 half-HP)
     */
    public AllyDamageResult takeAllyCombatDamage(ElementType attackerElement, double sourceCenterX) {
        if (!tamed || !active || mounted || allyDamageInvuln > 0) {
            return AllyDamageResult.NONE;
        }
        boolean advantage = attackerElement != null && attackerElement.isStrongAgainst(this.element);
        int halfDmg = advantage ? 2 : 1;
        allyHalfHp = Math.max(0, allyHalfHp - halfDmg);
        allyDamageInvuln = 1.05;
        hurtFlashTimer = 0.36;

        if (!parkedOnPlate) {
            vx = (getCenterX() < sourceCenterX) ? -68.0 : 68.0;
            if (variant != Variant.FLYER) {
                vy = -125.0;
            }
        }

        boolean defeated = allyHalfHp <= 0;
        if (defeated) {
            active = false;
            mounted = false;
            parkedOnPlate = false;
        }
        return new AllyDamageResult(true, halfDmg * 0.5, advantage, defeated);
    }
    public double getStamina() { return stamina; }
    public double getStaminaRatio() { return Math.max(0.0, Math.min(1.0, stamina / MAX_MOUNT_STAMINA)); }
    public boolean isTamed() { return tamed; }
    public boolean isMounted() { return mounted; }
    public boolean isParkedOnPlate() { return parkedOnPlate; }

    public void parkOnPlate(double plateCenterX, double plateTopY) {
        this.parkedOnPlate = true;
        this.x = plateCenterX - width * 0.5;
        this.y = plateTopY - height + 1;
        this.vx = 0;
        this.vy = 0;
        this.pendingTarget = null;
    }

    public void unpark() {
        this.parkedOnPlate = false;
    }

    /**
     * Releases a tamed ally back into the map as an active wild foe right where it stands,
     * with a brief grace window so it never unfairly bumps the hero on the release frame.
     * The hero can immediately re-tame it with [D] or defeat it like any other foe!
     */
    public void releaseToWild(boolean hopRight) {
        this.tamed = false;
        this.mounted = false;
        this.parkedOnPlate = false;
        this.tameProgress = 0;
        this.hp = MAX_WILD_HP;
        this.pendingTarget = null;
        this.battleCooldown = 0;
        this.engageDelayTimer = 0;
        this.vineTrapTimer = 0;
        this.happyChirpTimer = 0;
        this.tameFlashTimer = 0.25;
        this.releaseGraceTimer = 1.15;
        this.movingLeft = !hopRight;
        this.startX = this.x;
        this.startY = this.y;
        this.vx = hopRight ? 46.0 : -46.0;
        if (variant != Variant.FLYER) {
            this.vy = -120.0;
            this.onGround = false;
        } else {
            this.vy = 0;
        }
    }

    /** Brief grace period right after releasing an ally so it doesn't hurt the hero on the same frame. */
    public boolean isInReleaseGrace() {
        return releaseGraceTimer > 0;
    }

    /** Snaps a tamed ally cleanly next to or beneath the hero when switching allies with [W]. */
    public void teleportNear(double targetX, double targetY) {
        this.parkedOnPlate = false;
        this.x = targetX;
        this.y = targetY;
        this.vx = 0;
        this.vy = 0;
        this.pendingTarget = null;
        this.engageDelayTimer = 0;
    }
    public void setMounted(boolean mounted) {
        this.mounted = mounted;
        if (mounted) {
            this.parkedOnPlate = false;
        }
        this.vx = 0;
        this.vy = 0;
    }
    public int getTameProgress() { return tameProgress; }
    public boolean canWalkOnWater() { return variant == Variant.WATER_STRIDER; }
    public boolean isVineWrapped() { return vineTrapTimer > 0; }

    /**
     * Resolves an elemental direct attack (Fireball / Water Shot) using Grass > Water > Fire > Grass:
     *  - Super Effective: instant 1-hit KO!
     *  - Neutral:         deals 1 HP (2 hits to defeat)
     *  - Resisted:        0 damage!
     */
    public HitOutcome takeElementalHit(ElementType attackElement) {
        if (tamed || !active) {
            return HitOutcome.RESISTED;
        }
        if (attackElement.isStrongAgainst(this.element)) {
            hp = 0;
            active = false;
            return HitOutcome.SUPER_EFFECTIVE_KO;
        }
        if (attackElement.isWeakAgainst(this.element)) {
            hurtFlashTimer = 0.14;
            return HitOutcome.RESISTED;
        }
        hp -= 1;
        hurtFlashTimer = 0.25;
        if (variant != Variant.FLYER) {
            vy = -105.0;
        }
        if (hp <= 0) {
            active = false;
            return HitOutcome.DEFEATED;
        }
        return HitOutcome.DAMAGED;
    }

    /**
     * Wraps this wild foe in vines using Grass elemental matchup:
     *  - vs Water (Super Effective): 5.5s wrap + deals 1 HP!
     *  - vs Grass (Neutral):         3.8s wrap
     *  - vs Fire  (Weak):            1.4s brief wrap (fire burns vines quickly!)
     * Returns true if the Super Effective grass damage defeated the foe!
     */
    public boolean applyElementalVineWrap() {
        if (tamed || !active) {
            return false;
        }
        double duration = switch (element) {
            case WATER -> 5.5;
            case GRASS -> Projectile.VINE_WRAP_DURATION;
            case FIRE -> 1.4;
        };
        applyVineWrap(duration);
        if (ElementType.GRASS.isStrongAgainst(element)) {
            hp -= 1;
            hurtFlashTimer = 0.25;
            if (hp <= 0) {
                active = false;
                return true;
            }
        }
        return false;
    }

    /** Wraps this wild foe in tangled forest vines for {@code seconds}, immobilizing it! */
    public void applyVineWrap(double seconds) {
        if (tamed || !active) {
            return;
        }
        vineTrapTimer = Math.max(vineTrapTimer, seconds);
        vx = 0;
        if (variant == Variant.FLYER) {
            vy = 0;
        }
    }

    public boolean canAttackWild() {
        return tamed && !mounted && active && battleCooldown <= 0 && pendingTarget != null && engageDelayTimer <= 0;
    }

    public boolean consumeTeleportedFlag() {
        boolean val = teleportedThisTick;
        teleportedThisTick = false;
        return val;
    }

    public void onBattleVictory() {
        battleCooldown = POST_BATTLE_COOLDOWN;
        pendingTarget = null;
        engageDelayTimer = ATTACK_ENGAGE_DELAY;
        tameFlashTimer = 0.25;
        if (variant != Variant.FLYER) {
            vy = -145.0;
        }
    }

    /**
     * Synchronizes this mount's position beneath the riding hero and drains riding stamina (5.0s).
     * Staying mounted after stamina hits 0 consumes 1 Ally HP every 5 seconds until the ally collapses!
     */
    public MountTickEvent syncWithRider(double riderCenterX, double riderBottomY, boolean riderFacingLeft, double dt) {
        this.animTime += dt;
        if (tameFlashTimer > 0) tameFlashTimer = Math.max(0, tameFlashTimer - dt);
        if (hurtFlashTimer > 0) hurtFlashTimer = Math.max(0, hurtFlashTimer - dt);
        if (happyChirpTimer > 0) happyChirpTimer = Math.max(0, happyChirpTimer - dt);
        if (allyDamageInvuln > 0) allyDamageInvuln = Math.max(0, allyDamageInvuln - dt);
        this.x = riderCenterX - width * 0.5;
        this.y = riderBottomY - height;
        this.movingLeft = riderFacingLeft;

        stamina -= dt;
        if (stamina <= 1.25 && stamina > 0 && !lowStaminaWarned) {
            lowStaminaWarned = true;
            return MountTickEvent.LOW_STAMINA_WARN;
        }
        if (stamina <= 0.0) {
            allyHalfHp = Math.max(0, allyHalfHp - 2);
            hurtFlashTimer = 0.40;
            lowStaminaWarned = false;
            if (allyHalfHp <= 0) {
                stamina = 0.0;
                mounted = false;
                active = false;
                return MountTickEvent.ALLY_COLLAPSED;
            }
            // Start the next 5-second cycle if the rider still stays on top
            stamina = MAX_MOUNT_STAMINA;
            return MountTickEvent.HP_DRAINED;
        }
        return MountTickEvent.NONE;
    }

    /**
     * Applies taming power from Pip's Taming Orb.
     * If {@code canCompleteTame} is false (e.g., ally slots full), fills progress up to MAX-1
     * without converting yet. Returns true on the exact hit that completes taming.
     */
    public boolean applyTamePulse(int power, boolean canCompleteTame) {
        if (tamed || !active) {
            return false;
        }
        int nextProgress = Math.min(MAX_TAME_POINTS, tameProgress + Math.max(1, power));
        tameFlashTimer = 0.25;
        if (variant != Variant.FLYER) {
            vy = -90.0;
        }
        if (nextProgress >= MAX_TAME_POINTS) {
            if (!canCompleteTame) {
                tameProgress = MAX_TAME_POINTS - 1;
                return false;
            }
            tameProgress = MAX_TAME_POINTS;
            tamed = true;
            allyHalfHp = MAX_ALLY_HP * 2;
            allyDamageInvuln = 0;
            stamina = MAX_MOUNT_STAMINA;
            lowStaminaWarned = false;
            vineTrapTimer = 0; // Release vines as soon as it becomes your friend!
            if (variant != Variant.FLYER) {
                vy = -150.0;
            }
            return true;
        }
        tameProgress = nextProgress;
        return false;
    }

    public void update(double dt, TileMap map, Player hero, List<Critter> allCritters, int allySlotIndex) {
        if (!active || mounted) {
            return;
        }
        animTime += dt;
        if (tameFlashTimer > 0) tameFlashTimer = Math.max(0, tameFlashTimer - dt);
        if (hurtFlashTimer > 0) hurtFlashTimer = Math.max(0, hurtFlashTimer - dt);
        if (happyChirpTimer > 0) happyChirpTimer = Math.max(0, happyChirpTimer - dt);
        if (allyDamageInvuln > 0) allyDamageInvuln = Math.max(0, allyDamageInvuln - dt);
        if (battleCooldown > 0) battleCooldown = Math.max(0, battleCooldown - dt);
        if (releaseGraceTimer > 0) releaseGraceTimer = Math.max(0, releaseGraceTimer - dt);

        if (vineTrapTimer > 0) {
            vineTrapTimer = Math.max(0, vineTrapTimer - dt);
            vx = 0;
            if (variant != Variant.FLYER) {
                applyGravityAndFloor(dt, map, variant == Variant.WATER_STRIDER);
            }
            return;
        }

        if (tamed) {
            // Cool off & recover stamina while not being ridden!
            if (stamina < MAX_MOUNT_STAMINA) {
                stamina = Math.min(MAX_MOUNT_STAMINA, stamina + STAMINA_REGEN_RATE * dt);
                if (stamina > 1.4) {
                    lowStaminaWarned = false;
                }
            }
            if (parkedOnPlate) {
                vx = 0;
                vy = 0;
                return;
            }
            Critter battleTarget = resolveDelayedBattleTarget(dt, allCritters);
            if (variant == Variant.FLYER) {
                updateTamedFlyer(dt, map, hero, battleTarget, allySlotIndex);
            } else {
                updateTamedGroundOrWater(dt, map, hero, battleTarget, allySlotIndex);
            }
        } else {
            switch (variant) {
                case FLYER -> updateWildFlyer(dt, map);
                case WATER_STRIDER -> updateWildWaterStrider(dt, map);
                case HOPPER -> updateWildHopper(dt, map);
            }
        }
    }

    /**
     * Waits {@link #ATTACK_ENGAGE_DELAY} seconds after spotting a wild foe before engaging,
     * and never attacks a foe that Pip has already started taming (tameProgress > 0).
     */
    private Critter resolveDelayedBattleTarget(double dt, List<Critter> allCritters) {
        if (battleCooldown > 0) {
            pendingTarget = null;
            return null;
        }
        Critter nearest = findNearestWildFoe(allCritters);
        if (nearest == null) {
            pendingTarget = null;
            engageDelayTimer = 0;
            return null;
        }
        if (nearest != pendingTarget) {
            pendingTarget = nearest;
            engageDelayTimer = ATTACK_ENGAGE_DELAY;
            return null;
        }
        if (engageDelayTimer > 0) {
            engageDelayTimer = Math.max(0, engageDelayTimer - dt);
            return null;
        }
        return pendingTarget;
    }

    private Critter findNearestWildFoe(List<Critter> allCritters) {
        Critter nearest = null;
        double bestDistSq = BATTLE_DETECT_RANGE * BATTLE_DETECT_RANGE;
        for (Critter other : allCritters) {
            if (other == this || !other.isActive() || other.isTamed() || other.getTameProgress() > 0) {
                continue;
            }
            double dx = other.getCenterX() - getCenterX();
            double dy = other.getCenterY() - getCenterY();
            double distSq = dx * dx + dy * dy;
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                nearest = other;
            }
        }
        return nearest;
    }

    private void updateWildHopper(double dt, TileMap map) {
        vx = movingLeft ? -WILD_WALK_SPEED : WILD_WALK_SPEED;
        double nextX = x + vx * dt;
        int sideCol = (int) Math.floor((movingLeft ? nextX : nextX + width) / TileMap.TILE_SIZE);
        int midRow = (int) Math.floor((y + height * 0.5) / TileMap.TILE_SIZE);
        int footRow = (int) Math.floor((y + height + 2) / TileMap.TILE_SIZE);

        boolean hitsWall = map.isSolidAt(sideCol, midRow);
        boolean edgeAhead = onGround && !map.isSupportAt(sideCol, footRow, false);

        if (hitsWall || edgeAhead) {
            movingLeft = !movingLeft;
        } else {
            x = nextX;
        }

        // Cute periodic woodland hop!
        wildHopTimer -= dt;
        if (wildHopTimer <= 0 && onGround) {
            vy = -158.0;
            onGround = false;
            wildHopTimer = 1.9 + ((animTime * 0.7) % 1.1);
        }

        applyGravityAndFloor(dt, map, false);
    }

    private void updateWildWaterStrider(double dt, TileMap map) {
        vx = movingLeft ? -WILD_WATER_SPEED : WILD_WATER_SPEED;
        double nextX = x + vx * dt;
        int sideCol = (int) Math.floor((movingLeft ? nextX : nextX + width) / TileMap.TILE_SIZE);
        int midRow = (int) Math.floor((y + height * 0.5) / TileMap.TILE_SIZE);
        int footRow = (int) Math.floor((y + height + 2) / TileMap.TILE_SIZE);

        boolean hitsWall = map.isSolidAt(sideCol, midRow);
        // Water spiders glide across water surfaces and land shores!
        boolean edgeAhead = onGround && !map.isSupportAt(sideCol, footRow, true);

        if (hitsWall || edgeAhead) {
            movingLeft = !movingLeft;
        } else {
            x = nextX;
        }

        applyGravityAndFloor(dt, map, true);
    }

    private void updateWildFlyer(double dt, TileMap map) {
        vx = movingLeft ? -WILD_FLY_SPEED : WILD_FLY_SPEED;
        double nextX = x + vx * dt;
        int sideCol = (int) Math.floor((movingLeft ? nextX : nextX + width) / TileMap.TILE_SIZE);
        int midRow = (int) Math.floor((y + height * 0.5) / TileMap.TILE_SIZE);

        boolean outOfPatrol = Math.abs(nextX - startX) > 48.0;
        if (outOfPatrol || map.isSolidAt(sideCol, midRow)) {
            movingLeft = !movingLeft;
        } else {
            x = nextX;
        }
        y = startY + Math.sin(animTime * 3.4) * 9.0;
    }

    private void updateTamedGroundOrWater(double dt, TileMap map, Player hero, Critter target, int slotIndex) {
        boolean waterWalker = canWalkOnWater();
        double heroDist = Math.hypot(hero.getCenterX() - getCenterX(), hero.getCenterY() - getCenterY());
        if (y > map.getHeightPx() + 16 || heroDist > 175.0) {
            x = hero.getX() + (hero.isFacingLeft() ? 14 : -16);
            y = hero.getY() - 4;
            vx = 0;
            vy = -70;
            teleportedThisTick = true;
            return;
        }

        double goalX;
        double goalY;
        boolean attacking = target != null;
        if (attacking) {
            goalX = target.getCenterX();
            goalY = target.getCenterY();
        } else {
            int followDir = hero.isFacingLeft() ? 1 : -1;
            goalX = hero.getCenterX() + followDir * (20 + slotIndex * 16);
            goalY = hero.getCenterY();
        }

        double dx = goalX - getCenterX();
        if (!attacking && Math.abs(dx) < 8.0) {
            vx = 0;
        } else {
            movingLeft = dx < 0;
            double speed = attacking ? TAMED_GROUND_SPEED * 1.18 : TAMED_GROUND_SPEED;
            vx = movingLeft ? -speed : speed;

            double nextX = x + vx * dt;
            int sideCol = (int) Math.floor((movingLeft ? nextX : nextX + width) / TileMap.TILE_SIZE);
            int midRow = (int) Math.floor((y + height * 0.5) / TileMap.TILE_SIZE);
            int footRow = (int) Math.floor((y + height + 2) / TileMap.TILE_SIZE);

            boolean hitsWall = map.isSolidAt(sideCol, midRow);
            boolean gapAhead = onGround && !map.isSupportAt(sideCol, footRow, waterWalker);

            if (hitsWall) {
                if (onGround) {
                    vy = -218.0;
                    onGround = false;
                }
            } else {
                x = nextX;
                if (gapAhead) {
                    vy = -210.0;
                    onGround = false;
                }
            }
        }

        if (onGround && (goalY < getCenterY() - 18.0) && Math.abs(dx) < 52.0) {
            vy = -225.0;
            onGround = false;
        }

        applyGravityAndFloor(dt, map, waterWalker);
    }

    private void updateTamedFlyer(double dt, TileMap map, Player hero, Critter target, int slotIndex) {
        double heroDist = Math.hypot(hero.getCenterX() - getCenterX(), hero.getCenterY() - getCenterY());
        if (heroDist > 210.0) {
            x = hero.getX() + (hero.isFacingLeft() ? 14 : -16);
            y = hero.getY() - 16;
            teleportedThisTick = true;
            return;
        }

        double goalX;
        double goalY;
        boolean attacking = target != null;
        if (attacking) {
            goalX = target.getCenterX();
            goalY = target.getCenterY();
        } else {
            int followDir = hero.isFacingLeft() ? 1 : -1;
            goalX = hero.getCenterX() + followDir * (18 + slotIndex * 15);
            goalY = hero.getCenterY() - 14 - (slotIndex % 2) * 8 + Math.sin(animTime * 4.2 + slotIndex) * 4.5;
        }

        double dx = goalX - getCenterX();
        double dy = goalY - getCenterY();
        double dist = Math.hypot(dx, dy);

        if (dist > 3.0) {
            movingLeft = dx < 0;
            double speed = attacking ? TAMED_FLY_SPEED * 1.25 : Math.min(TAMED_FLY_SPEED, dist * 3.8);
            double stepX = (dx / dist) * speed * dt;
            double stepY = (dy / dist) * speed * dt;

            int nextCol = (int) Math.floor((getCenterX() + stepX) / TileMap.TILE_SIZE);
            int curRow = (int) Math.floor(getCenterY() / TileMap.TILE_SIZE);
            if (!map.isSolidAt(nextCol, curRow)) {
                x += stepX;
            }
            int curCol = (int) Math.floor(getCenterX() / TileMap.TILE_SIZE);
            int nextRow = (int) Math.floor((getCenterY() + stepY) / TileMap.TILE_SIZE);
            if (!map.isSolidAt(curCol, nextRow)) {
                y += stepY;
            }
        }
    }

    private void applyGravityAndFloor(double dt, TileMap map, boolean waterWalker) {
        double prevBottom = y + height;
        vy = Math.min(280.0, vy + GRAVITY * dt);
        double nextY = y + vy * dt;
        onGround = false;

        int leftCol = (int) Math.floor((x + 2) / TileMap.TILE_SIZE);
        int rightCol = (int) Math.floor((x + width - 2) / TileMap.TILE_SIZE);

        if (vy >= 0) {
            int bottomRow = (int) Math.floor((nextY + height) / TileMap.TILE_SIZE);
            double tileTop = bottomRow * TileMap.TILE_SIZE;
            boolean leftSolid = map.isSolidAt(leftCol, bottomRow);
            boolean rightSolid = map.isSolidAt(rightCol, bottomRow);
            boolean waterSurface = waterWalker && (map.isWaterAt(leftCol, bottomRow) || map.isWaterAt(rightCol, bottomRow));
            boolean oneWayHit = (map.isSupportAt(leftCol, bottomRow, false) || map.isSupportAt(rightCol, bottomRow, false))
                && prevBottom <= tileTop + 4.0;

            if (leftSolid || rightSolid || oneWayHit || waterSurface) {
                y = (waterSurface && !leftSolid && !rightSolid) ? (tileTop + 2.0 - height) : (tileTop - height);
                vy = 0;
                onGround = true;
            } else {
                y = nextY;
            }
        } else {
            int topRow = (int) Math.floor(nextY / TileMap.TILE_SIZE);
            if (map.isSolidAt(leftCol, topRow) || map.isSolidAt(rightCol, topRow)) {
                y = (topRow + 1) * TileMap.TILE_SIZE + 0.001;
                vy = 0;
            } else {
                y = nextY;
            }
        }
    }

    public void render(Graphics2D g, SpriteBank sprites, int camX, int camY) {
        if (!active) {
            return;
        }
        int fps = switch (variant) {
            case FLYER -> 11;
            case WATER_STRIDER -> 7;
            case HOPPER -> tamed ? 8 : 6;
        };
        boolean alt = ((int) (animTime * fps) % 2 == 1);

        int frameIdx = alt ? 1 : 0;
        PixelSprite sprite = switch (variant) {
            case FLYER -> tamed
                ? (alt ? sprites.flyBeetleTamed1 : sprites.flyBeetleTamed0)
                : sprites.wildFlyers.get(element)[frameIdx];
            case WATER_STRIDER -> tamed
                ? (alt ? sprites.waterSpiderTamed1 : sprites.waterSpiderTamed0)
                : sprites.wildWaterSpiders.get(element)[frameIdx];
            case HOPPER -> tamed
                ? (alt ? sprites.beetleTamed1 : sprites.beetleTamed0)
                : sprites.wildHoppers.get(element)[frameIdx];
        };

        int drawX = (int) Math.round(x) - camX - 1;
        int hoverBob = (variant == Variant.WATER_STRIDER && !mounted && !isVineWrapped())
            ? (int) Math.round(Math.sin(animTime * 5.0) * 1.0) : 0;
        int chirpHop = (happyChirpTimer > 0 && !mounted)
            ? (int) Math.round(Math.abs(Math.sin(animTime * 15.0)) * 3.5) : 0;
        // Subtle shake in the last 0.8s right before breaking out of vines
        int vineWiggle = (vineTrapTimer > 0 && vineTrapTimer < 0.8)
            ? (((int) (animTime * 28) % 2 == 0) ? -1 : 1) : 0;
        int drawY = (int) Math.round(y) - camY - 3 + hoverBob - chirpHop;

        if (happyChirpTimer > 0) {
            int pulse = (int) Math.round(Math.sin(animTime * 16.0) * 1.5);
            g.setColor(new Color(255, 224, 102, 115));
            g.fillOval(drawX - 3 - pulse, drawY - 1 - pulse, 22 + pulse * 2, 18 + pulse * 2);
        } else if (tamed || tameFlashTimer > 0) {
            int alpha = tameFlashTimer > 0 ? 120 : 52;
            g.setColor(new Color(255, 130, 210, alpha));
            g.fillOval(drawX - 1, drawY + 1, 18, 15);
        } else if (hurtFlashTimer > 0) {
            g.setColor(new Color(255, 255, 255, 135));
            g.fillOval(drawX - 1, drawY + 1, 18, 15);
        }

        g.drawImage(sprite.image(movingLeft), drawX + vineWiggle, drawY, null);

        // Tangled vine overlay when wrapped by Bramble the Frog's Grass/Vine Shot!
        if (isVineWrapped()) {
            g.drawImage(sprites.vineWrap.image(), drawX + vineWiggle, drawY, null);
            // Tiny emerald duration bar underneath
            int barW = (int) Math.max(2, Math.round(12.0 * Math.min(1.0, vineTrapTimer / Projectile.VINE_WRAP_DURATION)));
            g.setColor(Palette.OUTLINE);
            g.fillRect(drawX + 1, drawY + 15, 14, 3);
            g.setColor(Palette.LEAF_EMERALD);
            g.fillRect(drawX + 2, drawY + 16, barW, 1);
        }

        // Floating heart status (hide heart when mounted so it doesn't overlap the rider!)
        if (tamed && !mounted) {
            int heartBob = (int) Math.round(Math.sin(animTime * 5.0) * 1.6);
            g.drawImage(sprites.miniHeart.image(), drawX + 5, drawY - 4 + heartBob, null);

            // Happy chirp music note & extra rising heart after eating an Acorn!
            if (happyChirpTimer > 0) {
                double progress = 1.0 - (happyChirpTimer / 1.25);
                int noteX = drawX + 12 + (int) Math.round(Math.sin(animTime * 11.0) * 2.0);
                int noteY = drawY - 5 - (int) Math.round(progress * 9.0);
                renderChirpNote(g, noteX, noteY);
                g.drawImage(sprites.miniHeart.image(), drawX - 2, drawY - 4 - (int) Math.round(progress * 7.0), null);
            }

            // Show cool-off stamina bar while resting & recovering
            int pipY = drawY + 15;
            if (stamina < MAX_MOUNT_STAMINA - 0.02) {
                renderStaminaBar(g, drawX + 1, pipY);
                pipY += 4;
            }
            // Show Ally HP pips on foot whenever damaged or just healed so the player can see when to feed an acorn!
            if (allyHalfHp < MAX_ALLY_HP * 2 || happyChirpTimer > 0) {
                renderAllyHpPips(g, drawX + 1, pipY);
            }
        } else if (tamed && mounted) {
            // Live riding stamina bar + remaining Ally HP pips right beneath the mount!
            renderStaminaBar(g, drawX + 1, drawY + 15);
            renderAllyHpPips(g, drawX + 1, drawY + 19);
        } else if (!tamed && tameProgress > 0) {
            int startX = drawX + 1;
            int pipY = drawY - 5;
            for (int i = 0; i < MAX_TAME_POINTS; i++) {
                if (i < tameProgress) {
                    g.drawImage(sprites.miniHeart.image(), startX + i * 5, pipY, null);
                } else {
                    g.setColor(Palette.OUTLINE);
                    g.fillRect(startX + i * 5 + 1, pipY + 1, 3, 3);
                    g.setColor(new Color(230, 210, 245, 150));
                    g.fillRect(startX + i * 5 + 2, pipY + 2, 1, 1);
                }
            }
        }
    }

    private void renderStaminaBar(Graphics2D g, int bx, int by) {
        double ratio = getStaminaRatio();
        int fillW = (int) Math.round(12.0 * ratio);
        g.setColor(Palette.OUTLINE);
        g.fillRect(bx, by, 14, 3);
        Color barColor;
        if (ratio > 0.5) {
            barColor = Palette.LEAF_EMERALD;
        } else if (ratio > 0.25) {
            barColor = Palette.TEXT_GOLD;
        } else {
            // Urgent flash when stamina is nearly empty!
            barColor = (((int) (animTime * 16) % 2) == 0) ? Palette.TEXT_CORAL : Palette.TEXT_CREAM;
        }
        if (fillW > 0) {
            g.setColor(barColor);
            g.fillRect(bx + 1, by + 1, fillW, 1);
        }
    }

    private void renderAllyHpPips(Graphics2D g, int startX, int hy) {
        for (int i = 0; i < MAX_ALLY_HP; i++) {
            int hx = startX + i * 5;
            int remHalf = allyHalfHp - i * 2;
            if (remHalf >= 2) {
                g.setColor(Palette.OUTLINE);
                g.fillRect(hx - 1, hy - 1, 5, 5);
                g.setColor(happyChirpTimer > 0 ? Palette.TEXT_GOLD : Palette.TAME_PINK);
                g.fillRect(hx, hy, 3, 3);
            } else if (remHalf == 1) {
                // Crisp half-pip (0.5 HP): bright left half + dark right half!
                g.setColor(Palette.OUTLINE);
                g.fillRect(hx - 1, hy - 1, 5, 5);
                g.setColor(Palette.TEXT_CORAL);
                g.fillRect(hx, hy, 2, 3);
                g.setColor(new Color(48, 30, 56));
                g.fillRect(hx + 2, hy, 1, 3);
            } else {
                g.setColor(Palette.OUTLINE);
                g.fillRect(hx, hy, 3, 3);
            }
        }
    }

    /** Draws a tiny crisp pixel-art eighth-note ('♪') for the ally's happy chirp animation! */
    private static void renderChirpNote(Graphics2D g, int x, int y) {
        g.setColor(Palette.OUTLINE);
        g.fillRect(x - 1, y + 3, 5, 4);
        g.fillRect(x + 2, y - 1, 3, 6);
        g.fillRect(x + 3, y - 1, 4, 3);
        g.setColor(Palette.TEXT_GOLD);
        g.fillRect(x, y + 4, 3, 2);
        g.fillRect(x + 3, y, 1, 5);
        g.fillRect(x + 4, y, 2, 1);
    }
}
