package com.acornhop.entity;

import com.acornhop.core.ElementType;
import com.acornhop.gfx.Palette;
import com.acornhop.world.TileMap;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * World-1 Boss: The Clockwork Queen — a giant undercover Robo-Bug with
 * cycling Elemental Shields (FIRE -> WATER -> GRASS), a clean Finite State Machine
 * ({@link Phase}), telegraphed attacks, vine-wrap stun vulnerability, and minion summons.
 *
 * Java design showcase:
 *   - Explicit Finite State Machine ({@code enum Phase})
 *   - Immutable event records ({@link TickEvents}, {@link HitResult})
 *   - Encapsulated boss projectile management ({@link BossBolt})
 */
public final class ClockworkQueen extends Entity {

    public static final int MAX_HP = 18;
    public static final int MAX_SHIELD_PIPS = 2;

    private static final double BOSS_W = 34.0;
    private static final double BOSS_H = 26.0;
    private static final double GRAVITY = 560.0;

    private static final Font BAR_TITLE_FONT = new Font(Font.MONOSPACED, Font.BOLD, 8);
    private static final Font BAR_TAG_FONT = new Font(Font.MONOSPACED, Font.BOLD, 7);

    public enum Phase {
        INTRO,
        HOVER_PATROL,
        TELEGRAPH_CHARGE,
        DASH_CHARGE,
        VOLLEY_CAST,
        SLAM_RISE,
        SLAM_DROP,
        STUNNED,
        PHASE_SHIFT,
        DEFEATED
    }

    public enum HitOutcome {
        IGNORED,
        SHIELD_RESISTED,
        SHIELD_DAMAGED,
        SHIELD_SHATTERED,
        DIRECT_HIT,
        PHASE_SHIFT_TRIGGERED,
        DEFEATED
    }

    public record HitResult(HitOutcome outcome, ElementType shieldElement, int damageDealt) {}

    public record TickEvents(
        boolean roared,
        boolean firedVolley,
        boolean slammedFloor,
        boolean shiftedPhase,
        boolean defeatedNow,
        Critter summonedMinion
    ) {
        public static final TickEvents NONE = new TickEvents(false, false, false, false, false, null);
    }

    /**
     * Elemental plasma bolts & floor shockwaves launched by the Clockwork Queen.
     * Players can dodge them OR counter-destroy them with the strong opposing element!
     */
    public static final class BossBolt extends Entity {
        private final ElementType element;
        private final boolean shockwave;
        private double life;
        private double anim;

        public BossBolt(double x, double y, double vx, double vy, ElementType element, boolean shockwave) {
            super(x, y, shockwave ? 10 : 7, shockwave ? 8 : 7);
            this.vx = vx;
            this.vy = vy;
            this.element = element;
            this.shockwave = shockwave;
            this.life = shockwave ? 2.4 : 3.0;
        }

        public ElementType getElement() { return element; }
        public boolean isShockwave() { return shockwave; }

        public void update(double dt, TileMap map, double arenaMinX, double arenaMaxX) {
            if (!active) return;
            anim += dt;
            life -= dt;
            x += vx * dt;
            y += vy * dt;

            int col = (int) Math.floor(getCenterX() / TileMap.TILE_SIZE);
            int row = (int) Math.floor(getCenterY() / TileMap.TILE_SIZE);
            if (life <= 0 || x < arenaMinX - 18 || x > arenaMaxX + 18 || y < 0 || y > map.getHeightPx() + 16) {
                active = false;
                return;
            }
            if (!shockwave && map.isSolidAt(col, row)) {
                active = false;
            }
        }

        public void render(Graphics2D g, int camX, int camY) {
            if (!active) return;
            int bx = (int) Math.round(x) - camX;
            int by = (int) Math.round(y) - camY;
            Color main = element.stripeColor();
            Color glow = element.particleColor();
            int pulse = ((int) (anim * 14) % 2 == 0) ? 1 : 0;

            if (shockwave) {
                g.setColor(new Color(glow.getRed(), glow.getGreen(), glow.getBlue(), 110));
                g.fillOval(bx - 2, by - 2 - pulse, 14, 11 + pulse);
                g.setColor(Palette.OUTLINE);
                g.fillRoundRect(bx, by, 10, 8, 4, 4);
                g.setColor(main);
                g.fillRoundRect(bx + 1, by + 1, 8, 6, 3, 3);
                g.setColor(Palette.TEXT_CREAM);
                g.fillRect(bx + 3, by + 2, 4, 2);
            } else {
                g.setColor(new Color(glow.getRed(), glow.getGreen(), glow.getBlue(), 100));
                g.fillOval(bx - 2 - pulse, by - 2 - pulse, 11 + pulse * 2, 11 + pulse * 2);
                g.setColor(Palette.OUTLINE);
                g.fillOval(bx, by, 7, 7);
                g.setColor(main);
                g.fillOval(bx + 1, by + 1, 5, 5);
                g.setColor(Color.WHITE);
                g.fillRect(bx + 2, by + 2, 2, 2);
            }
        }
    }

    private final double arenaMinX;
    private final double arenaMaxX;
    private final double floorY;
    private final double hoverBaseY;
    private final List<BossBolt> bolts = new ArrayList<>();

    private Phase phase = Phase.INTRO;
    private ElementType shieldElement = ElementType.FIRE;
    private int hp = MAX_HP;
    private double displayHp = MAX_HP;
    private int shieldPips = MAX_SHIELD_PIPS;
    private int tier = 0; // 0 = Fire (18..13), 1 = Water (12..7), 2 = Grass (6..1)

    private double phaseTimer = 1.6;
    private double animTime;
    private double hurtFlashTimer;
    private double invulnTimer;
    private double stunDamageTaken;
    private boolean facingLeft = true;
    private int attackCounter;
    private int patrolDir = -1;
    private boolean introRoarFired;
    private boolean slamWaveFired;
    private boolean defeatBurstDone;
    private double defeatSmokeTimer;

    public ClockworkQueen(double spawnX, double spawnY, double arenaMinX, double arenaMaxX, double floorY) {
        super(spawnX, spawnY, BOSS_W, BOSS_H);
        this.arenaMinX = arenaMinX;
        this.arenaMaxX = arenaMaxX;
        this.floorY = floorY;
        this.hoverBaseY = floorY - BOSS_H - 34.0;
        this.y = hoverBaseY - 26.0;
    }

    public Phase getPhase() { return phase; }
    public ElementType getShieldElement() { return shieldElement; }
    public int getHp() { return hp; }
    public int getShieldPips() { return shieldPips; }
    public int getTier() { return tier; }
    public boolean isShieldActive() { return shieldPips > 0 && phase != Phase.STUNNED && phase != Phase.DEFEATED; }
    public boolean isStunned() { return phase == Phase.STUNNED; }
    public boolean isDefeated() { return phase == Phase.DEFEATED; }
    public boolean canHurtPlayer() {
        return active && phase != Phase.INTRO && phase != Phase.STUNNED && phase != Phase.PHASE_SHIFT && phase != Phase.DEFEATED;
    }
    public List<BossBolt> getBolts() { return bolts; }

    /** Returns the element that breaks the Queen's current elemental shield. */
    public ElementType getCounterElement() {
        return switch (shieldElement) {
            case FIRE -> ElementType.WATER;
            case WATER -> ElementType.GRASS;
            case GRASS -> ElementType.FIRE;
        };
    }

    /** Helpful combat hint naming the exact hero and button that breaks the current shield. */
    public String getCounterHint() {
        return switch (shieldElement) {
            case FIRE -> "Counter FIRE shield with Frog Water [F]!";
            case WATER -> "Counter WATER shield with Frog Grass [D]!";
            case GRASS -> "Counter GRASS shield with Fox Fire [F]!";
        };
    }

    public TickEvents update(double dt, TileMap map, Player player, List<Particle> particles, Random rng) {
        animTime += dt;
        if (hurtFlashTimer > 0) hurtFlashTimer = Math.max(0, hurtFlashTimer - dt);
        if (invulnTimer > 0) invulnTimer = Math.max(0, invulnTimer - dt);
        if (displayHp > hp) {
            displayHp = Math.max(hp, displayHp - dt * 9.0);
        }

        // Update active boss plasma bolts & shockwaves
        Iterator<BossBolt> bit = bolts.iterator();
        while (bit.hasNext()) {
            BossBolt bolt = bit.next();
            bolt.update(dt, map, arenaMinX, arenaMaxX);
            if (!bolt.isActive()) {
                bit.remove();
            }
        }

        if (phase == Phase.DEFEATED) {
            bolts.clear();
            vy = Math.min(260.0, vy + GRAVITY * dt);
            y = Math.min(floorY - height, y + vy * dt);
            defeatSmokeTimer += dt;
            if (defeatSmokeTimer >= 0.14 && phaseTimer > 0) {
                defeatSmokeTimer = 0;
                phaseTimer = Math.max(0, phaseTimer - 0.14);
                Particle.spawnSparkles(particles, rng, getCenterX() + (rng.nextDouble() - 0.5) * 26,
                    getCenterY() + (rng.nextDouble() - 0.5) * 16, Palette.TEXT_GOLD, 5);
                Particle.spawnSparkles(particles, rng, getCenterX(), getCenterY(), Palette.TAME_PINK, 4);
            }
            if (!defeatBurstDone) {
                defeatBurstDone = true;
                return new TickEvents(false, false, false, false, true, null);
            }
            return TickEvents.NONE;
        }

        double speedScale = 1.0 + tier * 0.18;
        boolean roared = false;
        boolean firedVolley = false;
        boolean slammedFloor = false;
        boolean shiftedPhase = false;
        Critter summonedMinion = null;

        switch (phase) {
            case INTRO -> {
                facingLeft = player.getCenterX() < getCenterX();
                y += (hoverBaseY - y) * Math.min(1.0, dt * 3.2);
                phaseTimer -= dt;
                if (!introRoarFired && phaseTimer <= 0.85) {
                    introRoarFired = true;
                    roared = true;
                    Particle.spawnSparkles(particles, rng, getCenterX(), getCenterY(), shieldElement.particleColor(), 16);
                }
                if (phaseTimer <= 0) {
                    phase = Phase.HOVER_PATROL;
                    phaseTimer = 1.65;
                }
            }
            case HOVER_PATROL -> {
                facingLeft = player.getCenterX() < getCenterX();
                double patrolSpeed = 58.0 * speedScale;
                x += patrolDir * patrolSpeed * dt;
                if (x <= arenaMinX + 6) {
                    x = arenaMinX + 6;
                    patrolDir = 1;
                } else if (x + width >= arenaMaxX - 6) {
                    x = arenaMaxX - 6 - width;
                    patrolDir = -1;
                }
                double desiredY = hoverBaseY + Math.sin(animTime * 4.2) * 8.0;
                y += (desiredY - y) * Math.min(1.0, dt * 5.0);

                phaseTimer -= dt;
                if (phaseTimer <= 0) {
                    chooseNextAttack(player);
                }
            }
            case TELEGRAPH_CHARGE -> {
                facingLeft = player.getCenterX() < getCenterX();
                double groundY = floorY - height;
                y += (groundY - y) * Math.min(1.0, dt * 8.0);
                vx = 0;
                phaseTimer -= dt;
                if (rng.nextDouble() < dt * 18.0) {
                    Particle.spawnSparkles(particles, rng, getCenterX(), floorY - 2, shieldElement.particleColor(), 2);
                }
                if (phaseTimer <= 0) {
                    phase = Phase.DASH_CHARGE;
                    double dashSpeed = (142.0 + tier * 22.0);
                    vx = facingLeft ? -dashSpeed : dashSpeed;
                    phaseTimer = 1.35;
                    roared = true;
                }
            }
            case DASH_CHARGE -> {
                y = floorY - height;
                x += vx * dt;
                phaseTimer -= dt;
                if (rng.nextDouble() < dt * 24.0) {
                    Particle.spawnDust(particles, rng, getCenterX(), floorY - 1, 2);
                }
                boolean hitEdge = false;
                if (x <= arenaMinX + 2) {
                    x = arenaMinX + 2;
                    hitEdge = true;
                } else if (x + width >= arenaMaxX - 2) {
                    x = arenaMaxX - 2 - width;
                    hitEdge = true;
                }
                if (hitEdge || phaseTimer <= 0) {
                    vx = 0;
                    phase = Phase.HOVER_PATROL;
                    phaseTimer = Math.max(1.0, 1.55 - tier * 0.2);
                    patrolDir = (x < (arenaMinX + arenaMaxX) * 0.5) ? 1 : -1;
                }
            }
            case VOLLEY_CAST -> {
                facingLeft = player.getCenterX() < getCenterX();
                double desiredY = hoverBaseY - 10.0 + Math.sin(animTime * 6.0) * 4.0;
                y += (desiredY - y) * Math.min(1.0, dt * 5.5);
                phaseTimer -= dt;
                if (phaseTimer <= 0) {
                    spawnElementalVolley(player);
                    firedVolley = true;
                    Particle.spawnSparkles(particles, rng, getCenterX(), getCenterY(), shieldElement.particleColor(), 12);
                    phase = Phase.HOVER_PATROL;
                    phaseTimer = Math.max(1.05, 1.6 - tier * 0.18);
                }
            }
            case SLAM_RISE -> {
                facingLeft = player.getCenterX() < getCenterX();
                double dx = (player.getCenterX() - width * 0.5) - x;
                x += Math.max(-90.0 * dt, Math.min(90.0 * dt, dx * 3.0 * dt));
                x = Math.max(arenaMinX + 8, Math.min(arenaMaxX - 8 - width, x));
                double highY = hoverBaseY - 22.0;
                y += (highY - y) * Math.min(1.0, dt * 5.0);
                phaseTimer -= dt;
                if (phaseTimer <= 0) {
                    phase = Phase.SLAM_DROP;
                    vy = 45.0;
                    slamWaveFired = false;
                }
            }
            case SLAM_DROP -> {
                vy = Math.min(340.0, vy + GRAVITY * 1.35 * dt);
                y += vy * dt;
                if (y >= floorY - height) {
                    y = floorY - height;
                    vy = 0;
                    if (!slamWaveFired) {
                        slamWaveFired = true;
                        slammedFloor = true;
                        double waveSpeed = 95.0 + tier * 16.0;
                        bolts.add(new BossBolt(x - 4, floorY - 8, -waveSpeed, 0, shieldElement, true));
                        bolts.add(new BossBolt(x + width - 6, floorY - 8, waveSpeed, 0, shieldElement, true));
                        Particle.spawnDust(particles, rng, getCenterX(), floorY, 12);
                        Particle.spawnSparkles(particles, rng, getCenterX(), floorY - 4, shieldElement.particleColor(), 14);
                    }
                    phase = Phase.HOVER_PATROL;
                    phaseTimer = Math.max(1.1, 1.6 - tier * 0.2);
                }
            }
            case STUNNED -> {
                vx = 0;
                vy = Math.min(260.0, vy + GRAVITY * dt);
                y = Math.min(floorY - height, y + vy * dt);
                phaseTimer -= dt;
                if (phaseTimer <= 0 || stunDamageTaken >= 4) {
                    // Recover with refreshed shield matching current tier!
                    shieldPips = MAX_SHIELD_PIPS;
                    stunDamageTaken = 0;
                    phase = Phase.HOVER_PATROL;
                    phaseTimer = 1.2;
                    roared = true;
                    Particle.spawnSparkles(particles, rng, getCenterX(), getCenterY(), shieldElement.particleColor(), 14);
                }
            }
            case PHASE_SHIFT -> {
                vx = 0;
                double midX = (arenaMinX + arenaMaxX - width) * 0.5;
                x += (midX - x) * Math.min(1.0, dt * 4.5);
                y += (hoverBaseY - 12.0 - y) * Math.min(1.0, dt * 4.5);
                phaseTimer -= dt;
                if (rng.nextDouble() < dt * 20.0) {
                    Particle.spawnSparkles(particles, rng, getCenterX(), getCenterY(), shieldElement.particleColor(), 3);
                }
                if (phaseTimer <= 0) {
                    shieldPips = MAX_SHIELD_PIPS;
                    stunDamageTaken = 0;
                    phase = Phase.HOVER_PATROL;
                    phaseTimer = 1.05;
                    shiftedPhase = true;
                    summonedMinion = createHelperBot();
                }
            }
            case DEFEATED -> {}
        }

        return new TickEvents(roared, firedVolley, slammedFloor, shiftedPhase, false, summonedMinion);
    }

    private void chooseNextAttack(Player player) {
        attackCounter++;
        int mod = tier == 0 ? (attackCounter % 2) : (attackCounter % 3);
        if (mod == 0) {
            phase = Phase.VOLLEY_CAST;
            phaseTimer = 0.62;
        } else if (mod == 1) {
            phase = Phase.TELEGRAPH_CHARGE;
            phaseTimer = Math.max(0.55, 0.80 - tier * 0.10);
        } else {
            phase = Phase.SLAM_RISE;
            phaseTimer = 0.72;
        }
    }

    private void spawnElementalVolley(Player player) {
        double dx = player.getCenterX() - getCenterX();
        double dy = player.getCenterY() - getCenterY();
        double baseAngle = Math.atan2(dy, dx);
        double speed = 104.0 + tier * 14.0;
        double[] offsets = {-0.28, 0.0, 0.28};
        for (double off : offsets) {
            double ang = baseAngle + off;
            bolts.add(new BossBolt(
                getCenterX() - 3,
                getCenterY() - 2,
                Math.cos(ang) * speed,
                Math.sin(ang) * speed,
                shieldElement,
                false
            ));
        }
    }

    private Critter createHelperBot() {
        double sx = Math.max(arenaMinX + 12, Math.min(arenaMaxX - 28, getCenterX() + (facingLeft ? -26 : 26)));
        Critter.Variant variant = (tier == 1) ? Critter.Variant.HOPPER : Critter.Variant.FLYER;
        double sy = (variant == Critter.Variant.FLYER) ? hoverBaseY : (floorY - 14);
        return new Critter(sx, sy, variant, shieldElement);
    }

    /**
     * Handles an elemental projectile hit from Pip the Fox or Bramble the Frog.
     */
    public HitResult takeElementalHit(ElementType attackElement) {
        if (!active || attackElement == null || phase == Phase.INTRO || phase == Phase.PHASE_SHIFT || phase == Phase.DEFEATED) {
            return new HitResult(HitOutcome.IGNORED, shieldElement, 0);
        }

        // While STUNNED on the floor, ANY element deals bonus direct damage!
        if (phase == Phase.STUNNED) {
            return applyDirectDamage(2);
        }

        // Shielded: must use the opposing element (WATER > FIRE, GRASS > WATER, FIRE > GRASS)!
        if (isShieldActive()) {
            if (attackElement.isStrongAgainst(shieldElement)) {
                shieldPips--;
                hurtFlashTimer = 0.20;
                hp = Math.max(1, hp - 1); // Counter hits chip 1 HP while cracking the shield
                if (shieldPips <= 0) {
                    enterStunnedState();
                    return new HitResult(HitOutcome.SHIELD_SHATTERED, shieldElement, 1);
                }
                return new HitResult(HitOutcome.SHIELD_DAMAGED, shieldElement, 1);
            }
            return new HitResult(HitOutcome.SHIELD_RESISTED, shieldElement, 0);
        }

        return applyDirectDamage(1);
    }

    /**
     * Handles a hero Stomp or mid-air Ground Slam onto the Clockwork Queen!
     * Ground Slams while stunned deal a massive 3 damage!
     */
    public HitResult takeHeroStomp(boolean groundSlam) {
        if (!active || phase == Phase.INTRO || phase == Phase.PHASE_SHIFT || phase == Phase.DEFEATED) {
            return new HitResult(HitOutcome.IGNORED, shieldElement, 0);
        }
        if (isShieldActive()) {
            return new HitResult(HitOutcome.SHIELD_RESISTED, shieldElement, 0);
        }
        return applyDirectDamage(groundSlam ? 3 : 2);
    }

    private void enterStunnedState() {
        phase = Phase.STUNNED;
        phaseTimer = 3.1;
        stunDamageTaken = 0;
        vx = 0;
        vy = -45.0;
    }

    private HitResult applyDirectDamage(int dmg) {
        if (invulnTimer > 0) {
            return new HitResult(HitOutcome.IGNORED, shieldElement, 0);
        }
        hp = Math.max(0, hp - dmg);
        stunDamageTaken += dmg;
        hurtFlashTimer = 0.22;
        invulnTimer = 0.16;

        if (hp <= 0) {
            phase = Phase.DEFEATED;
            phaseTimer = 2.4;
            shieldPips = 0;
            vx = 0;
            vy = -90.0;
            bolts.clear();
            return new HitResult(HitOutcome.DEFEATED, shieldElement, dmg);
        }

        // Check phase threshold transitions (12 HP -> Tier 1 Water, 6 HP -> Tier 2 Grass)
        int desiredTier = (hp <= 6) ? 2 : (hp <= 12 ? 1 : 0);
        if (desiredTier > tier) {
            tier = desiredTier;
            shieldElement = switch (tier) {
                case 1 -> ElementType.WATER;
                case 2 -> ElementType.GRASS;
                default -> ElementType.FIRE;
            };
            phase = Phase.PHASE_SHIFT;
            phaseTimer = 1.15;
            bolts.clear();
            return new HitResult(HitOutcome.PHASE_SHIFT_TRIGGERED, shieldElement, dmg);
        }

        return new HitResult(HitOutcome.DIRECT_HIT, shieldElement, dmg);
    }

    public Rectangle2D.Double getHurtbox() {
        return new Rectangle2D.Double(x + 3, y + 3, width - 6, height - 4);
    }

    public void render(Graphics2D g, int camX, int camY) {
        if (!active) return;

        // Render active elemental bolts & floor shockwaves first
        for (BossBolt bolt : bolts) {
            bolt.render(g, camX, camY);
        }

        int bx = (int) Math.round(x) - camX;
        int by = (int) Math.round(y) - camY;
        if (phase == Phase.TELEGRAPH_CHARGE || phase == Phase.PHASE_SHIFT) {
            bx += ((int) (animTime * 42) % 2 == 0) ? -1 : 1;
        }
        if (phase == Phase.STUNNED) {
            by += 2;
        }

        // 1. Soft drop shadow on arena floor
        int shadowY = (int) Math.round(floorY) - camY - 2;
        double altitude = Math.max(0.0, floorY - (y + height));
        int sw = Math.max(14, (int) (34 - altitude * 0.22));
        g.setColor(new Color(18, 12, 28, 90));
        g.fillOval(bx + (int) (width - sw) / 2, shadowY, sw, 5);

        // 2. Shimmering Elemental Shield Aura when active
        if (isShieldActive()) {
            Color sc = shieldElement.stripeColor();
            Color sp = shieldElement.particleColor();
            int pulse = (int) Math.round(Math.sin(animTime * 8.0) * 2.0);
            g.setColor(new Color(sp.getRed(), sp.getGreen(), sp.getBlue(), 52));
            g.fillOval(bx - 7 - pulse, by - 7 - pulse, (int) width + 14 + pulse * 2, (int) height + 14 + pulse * 2);
            g.setColor(new Color(sc.getRed(), sc.getGreen(), sc.getBlue(), 195));
            g.drawOval(bx - 5 - pulse, by - 5 - pulse, (int) width + 10 + pulse * 2, (int) height + 10 + pulse * 2);
        }

        // 3. Flapping translucent clockwork wings (stopped when stunned/defeated)
        int wingLift = (phase == Phase.STUNNED || phase == Phase.DEFEATED)
            ? 2
            : (int) Math.round(Math.sin(animTime * 28.0) * 5.0);
        g.setColor(new Color(220, 245, 255, 160));
        g.fillOval(bx - 5, by - 5 + wingLift, 16, 10);
        g.fillOval(bx + 23, by - 5 - wingLift, 16, 10);
        g.setColor(Palette.OUTLINE);
        g.drawOval(bx - 5, by - 5 + wingLift, 16, 10);
        g.drawOval(bx + 23, by - 5 - wingLift, 16, 10);

        // 4. Spinning brass wind-up key on her back!
        int keyCx = bx + 17;
        int keySpin = (phase == Phase.DEFEATED) ? 2 : Math.max(2, (int) Math.abs(Math.cos(animTime * 11.0) * 8.0));
        g.setColor(Palette.OUTLINE);
        g.fillRect(keyCx - 2, by - 7, 4, 8);
        g.fillOval(keyCx - keySpin - 1, by - 12, keySpin * 2 + 2, 7);
        g.setColor(Palette.TEXT_GOLD);
        g.fillRect(keyCx - 1, by - 6, 2, 6);
        g.fillOval(keyCx - keySpin, by - 11, keySpin * 2, 5);

        // 5. Armored metallic Robo-Queen carapace (flashes white on hit!)
        boolean flash = hurtFlashTimer > 0 && ((int) (animTime * 35) % 2 == 0);
        Color hullDark = flash ? Color.WHITE : new Color(0x42525E);
        Color hullMid = flash ? Color.WHITE : new Color(0x748996);
        Color hullLight = flash ? Color.WHITE : new Color(0xC9DBE3);
        Color stripe = flash ? Color.WHITE : shieldElement.stripeColor();

        // Main dome body
        g.setColor(Palette.OUTLINE);
        g.fillRoundRect(bx, by + 2, 34, 21, 10, 10);
        g.setColor(hullDark);
        g.fillRoundRect(bx + 1, by + 3, 32, 19, 9, 9);
        g.setColor(hullMid);
        g.fillRoundRect(bx + 2, by + 4, 30, 14, 8, 8);
        g.setColor(hullLight);
        g.fillRoundRect(bx + 6, by + 5, 22, 4, 3, 3);

        // Vivid elemental armor racing stripes & glowing core crystal
        g.setColor(stripe);
        g.fillRect(bx + 5, by + 11, 24, 4);
        g.setColor(Palette.OUTLINE);
        g.fillOval(bx + 13, by + 9, 8, 8);
        g.setColor(flash ? Color.WHITE : shieldElement.particleColor());
        g.fillOval(bx + 14, by + 10, 6, 6);

        // Cute tiny golden crown on her brow!
        int crownX = facingLeft ? bx + 5 : bx + 20;
        g.setColor(Palette.OUTLINE);
        g.fillPolygon(
            new int[]{crownX, crownX + 2, crownX + 4, crownX + 6, crownX + 8, crownX + 8, crownX},
            new int[]{by + 3, by - 3, by + 1, by - 3, by + 3, by + 5, by + 5},
            7
        );
        g.setColor(Palette.TEXT_GOLD);
        g.fillPolygon(
            new int[]{crownX + 1, crownX + 2, crownX + 4, crownX + 6, crownX + 7, crownX + 7, crownX + 1},
            new int[]{by + 3, by - 1, by + 2, by - 1, by + 3, by + 4, by + 4},
            7
        );

        // Glowing visor eye panel (turns X_X / dizzy gold stars when stunned or defeated!)
        int visorX = facingLeft ? bx + 3 : bx + 20;
        g.setColor(Palette.OUTLINE);
        g.fillRoundRect(visorX, by + 12, 11, 7, 3, 3);
        Color eyeColor = (phase == Phase.STUNNED || phase == Phase.DEFEATED)
            ? Palette.TEXT_GOLD
            : (phase == Phase.TELEGRAPH_CHARGE ? Color.WHITE : new Color(0xFF4F7B));
        g.setColor(eyeColor);
        g.fillRect(visorX + 2, by + 14, 3, 3);
        g.fillRect(visorX + 6, by + 14, 3, 3);

        // Articulated mechanical legs along underside
        int legShift = (phase == Phase.DASH_CHARGE) ? (int) (Math.sin(animTime * 34.0) * 2.0) : 0;
        g.setColor(Palette.OUTLINE);
        for (int i = 0; i < 4; i++) {
            int lx = bx + 5 + i * 7 + (i % 2 == 0 ? legShift : -legShift);
            g.fillRect(lx, by + 22, 3, 4);
            g.setColor(hullLight);
            g.fillRect(lx + 1, by + 22, 1, 3);
            g.setColor(Palette.OUTLINE);
        }

        // 6. Stunned vines & circling dizzy stars so the attack window is unmistakably clear!
        if (phase == Phase.STUNNED) {
            g.setColor(Palette.LEAF_EMERALD);
            g.drawLine(bx + 2, by + 8, bx + 31, by + 18);
            g.drawLine(bx + 31, by + 8, bx + 2, by + 18);
            for (int i = 0; i < 3; i++) {
                double ang = animTime * 6.0 + i * (Math.PI * 2.0 / 3.0);
                int sx = bx + 17 + (int) Math.round(Math.cos(ang) * 14.0);
                int sy = by - 5 + (int) Math.round(Math.sin(ang) * 3.5);
                g.setColor(Palette.TEXT_GOLD);
                g.fillRect(sx - 1, sy - 1, 3, 3);
            }
        }
    }

    /**
     * Renders a crisp cozy pixel-art Boss Health & Elemental Shield Bar along the bottom of the screen.
     */
    public void renderHealthBar(Graphics2D g, int screenW, int screenH) {
        if (!active || phase == Phase.DEFEATED) {
            return;
        }
        int barW = 216;
        int barH = 21;
        int bx = (screenW - barW) / 2;
        int by = screenH - barH - 4;

        g.setColor(new Color(28, 18, 36, 200));
        g.fillRoundRect(bx, by, barW, barH, 6, 6);
        g.setColor(isStunned() ? Palette.TEXT_GOLD : Palette.UI_BORDER);
        g.drawRoundRect(bx, by, barW, barH, 6, 6);

        // Top row inside card: Boss Title + Elemental Shield / Stunned Status + Shield Pips
        g.setFont(BAR_TITLE_FONT);
        drawShadow(g, "CLOCKWORK QUEEN", bx + 6, by + 9, Palette.TEXT_GOLD);

        g.setFont(BAR_TAG_FONT);
        String tag;
        Color tagColor;
        if (isStunned()) {
            tag = "STUNNED! ATTACK!";
            tagColor = Palette.LEAF_EMERALD;
        } else if (phase == Phase.PHASE_SHIFT) {
            tag = "SHIFTING SHIELD...";
            tagColor = Palette.TEXT_CREAM;
        } else {
            tag = shieldElement.displayName().toUpperCase() + " SHIELD";
            tagColor = shieldElement.particleColor();
        }
        FontMetrics fm = g.getFontMetrics();
        int tagX = bx + barW - fm.stringWidth(tag) - (isShieldActive() ? 22 : 6);
        drawShadow(g, tag, tagX, by + 9, tagColor);

        // Shield pips right next to the shield badge
        if (isShieldActive()) {
            for (int i = 0; i < MAX_SHIELD_PIPS; i++) {
                int px = bx + barW - 18 + i * 7;
                g.setColor(Palette.OUTLINE);
                g.fillOval(px, by + 3, 6, 6);
                g.setColor(i < shieldPips ? shieldElement.stripeColor() : new Color(70, 62, 82));
                g.fillOval(px + 1, by + 4, 4, 4);
            }
        }

        // HP bar meter with smooth white damage trail
        int meterX = bx + 6;
        int meterY = by + 13;
        int meterW = barW - 12;
        int meterH = 5;
        g.setColor(Palette.OUTLINE);
        g.fillRect(meterX - 1, meterY - 1, meterW + 2, meterH + 2);
        g.setColor(new Color(52, 34, 54));
        g.fillRect(meterX, meterY, meterW, meterH);

        int trailW = (int) Math.round((displayHp / MAX_HP) * meterW);
        int fillW = (int) Math.round(((double) hp / MAX_HP) * meterW);
        if (trailW > fillW) {
            g.setColor(Palette.TEXT_CREAM);
            g.fillRect(meterX, meterY, trailW, meterH);
        }
        Color hpColor = (hp <= 6) ? Palette.TEXT_CORAL : (hp <= 12 ? Palette.FIRE_ORANGE : new Color(0xFF4769));
        g.setColor(hpColor);
        g.fillRect(meterX, meterY, fillW, meterH);
        g.setColor(new Color(255, 255, 255, 90));
        g.fillRect(meterX, meterY, fillW, 2);

        // Subtle phase divider notches at 1/3 and 2/3 HP
        g.setColor(Palette.OUTLINE);
        g.fillRect(meterX + meterW / 3, meterY, 1, meterH);
        g.fillRect(meterX + (meterW * 2) / 3, meterY, 1, meterH);
    }

    private static void drawShadow(Graphics2D g, String text, int x, int y, Color color) {
        g.setColor(Palette.OUTLINE);
        g.drawString(text, x + 1, y + 1);
        g.setColor(color);
        g.drawString(text, x, y);
    }
}
