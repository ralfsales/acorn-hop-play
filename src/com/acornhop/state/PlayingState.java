package com.acornhop.state;

import com.acornhop.core.Camera;
import com.acornhop.core.ElementType;
import com.acornhop.core.InputState;
import com.acornhop.entity.AcornTreat;
import com.acornhop.entity.ClockworkQueen;
import com.acornhop.entity.Collectible;
import com.acornhop.entity.Critter;
import com.acornhop.entity.LightPole;
import com.acornhop.entity.MovingPlatform;
import com.acornhop.entity.Particle;
import com.acornhop.entity.Player;
import com.acornhop.entity.Projectile;
import com.acornhop.entity.PuzzleGate;
import com.acornhop.entity.PuzzleSwitch;
import com.acornhop.entity.RollingBoulder;
import com.acornhop.entity.SeesawPlatform;
import com.acornhop.gfx.BackgroundRenderer;
import com.acornhop.gfx.Palette;
import com.acornhop.gfx.SpriteBank;
import com.acornhop.world.LevelData;
import com.acornhop.world.LevelLibrary;
import com.acornhop.world.TileMap;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Active platforming gameplay state: manages level loading, entity updates,
 * Pip the Fox's Fireball & Taming Orb (1 Ally Slot by default, upgradable to Max 2 via [U]),
 * riding allies for Double Jump / Free Flight / Water Walking,
 * ally battle assistance, ally-sacrifice revival for both Fox & Frog, checkpoints, and HUD.
 */
public final class PlayingState implements GameState {

    private static final Font HUD_FONT = new Font(Font.MONOSPACED, Font.BOLD, 9);
    private static final Font BANNER_FONT = new Font(Font.MONOSPACED, Font.BOLD, 12);
    private static final Font SMALL_FONT = new Font(Font.MONOSPACED, Font.PLAIN, 8);
    private static final Font PAUSE_LABEL_FONT = new Font(Font.MONOSPACED, Font.BOLD, 7);
    private static final Font PAUSE_BODY_FONT = new Font(Font.MONOSPACED, Font.PLAIN, 7);

    private static final double FIRE_COOLDOWN = 0.36;
    private static final double TAME_COOLDOWN = 0.42;
    private static final double HOLD_STRAIGHT_THRESHOLD = 0.22;
    private static final double STRIDER_TRAIL_HOLD_THRESHOLD = 0.14;
    private static final double MOUNT_RANGE_PX = 54.0;
    private static final double FEED_RANGE_PX = 52.0;

    private record TutorialHint(int triggerCol, String title, String subtitle) {}

    private static final TutorialHint[] FOX_TUTORIAL_HINTS = {
        new TutorialHint(5,   "Move & Jump",                  "Arrows: move · SPACE: jump (clears 2 blocks!)"),
        new TutorialHint(19,  "Fox Fireball [F]",             "Tap F: arc · Hold F: straight · Up+F: burn bushes!"),
        new TutorialHint(31,  "Tame Beetle-Bot [D]",          "Hit Beetle-Bot 3x with [D] to tame · 2nd slot in [U]!"),
        new TutorialHint(41,  "Beetle-Bot Slam [Jump + DOWN]", "Ride Beetle-Bot [S]: Jump + DOWN to smash Bricks!"),
        new TutorialHint(78,  "Beetle-Bot — Double Jump [S]",  "While riding Beetle-Bot, press SPACE mid-air = 2x Jump!"),
        new TutorialHint(102, "Ride Wing-Bot [S] — Flight",   "Tame Wing-Bot & press S · UP/SPACE to fly & hover!"),
        new TutorialHint(128, "Bramble's Cozy Cabin Ahead!",  "Walk up to meet Bramble the Frog at the Cabin!")
    };

    private static final TutorialHint[] FROG_TUTORIAL_HINTS = {
        new TutorialHint(4,   "Meet Bramble! Switch [A]",      "Press A for Frog · Use [F] Water to put out Fire!"),
        new TutorialHint(22,  "Light Poles: Water OFF",        "Douse poles with Frog [F]! Fox [F] re-lights them!"),
        new TutorialHint(46,  "Frog Grass [D] — Grow Bushes!", "Shoot Bushes [D] (or Down+D on top!) to climb high!"),
        new TutorialHint(70,  "Team Combo: Frog [D] + Fox [F]","Wrap Bricks in Vines [D], then blast with Fire [F]!"),
        new TutorialHint(95,  "Cool Magma with Frog [F]",      "Shoot Magma [F] to turn it into solid Obsidian!"),
        new TutorialHint(121, "Freeze Water with Frog [F]",    "Shoot Pond Water [F] to freeze Ice & cross safely!")
    };

    private static final TutorialHint[] LAGOON_PUZZLE_HINTS = {
        new TutorialHint(32,  "Roll the Heavy Stone Ball!",    "Freeze lake [F]! Burn [Fox F] or grow bush [Frog D]"),
        new TutorialHint(100, "Puzzle #2: Clear & Roll!",      "Break Brick, freeze pools, then burn or grow a bush!")
    };

    private static final TutorialHint[] DRIFTWOOD_PUZZLE_HINTS = {
        new TutorialHint(11,  "Iron Grate Puzzle!",            "Shoot DOWN through Grates to freeze & tilt!"),
        new TutorialHint(39,  "Elemental Gate Mechanisms!",    "Bloom Sunflower on Gate, burn bushes, Water+Fire!"),
        new TutorialHint(80,  "Ally Weight Plates!",           "Tame bot [D], park [W] on Plate 1, stand on 2!"),
        new TutorialHint(112, "Ice-Drop Chain Puzzle!",        "Freeze pools, break Brick, melt Ice [Fox F]!")
    };

    private static final TutorialHint[] ATOLL_PUZZLE_HINTS = {
        new TutorialHint(13,  "Separated Gate Mechanisms!",    "Bloom Sunflower on Gate, burn bushes, Water+Fire!"),
        new TutorialHint(87,  "Ice-Drop onto Weight Plate!",   "Melt Ice through Grate to hold Plate 1 down!")
    };

    private final GameContext ctx;
    private final List<LevelData> levels = LevelLibrary.allLevels();
    private final BackgroundRenderer bg;
    private final Camera camera;
    private final Random rng = new Random();

    private int levelIndex;
    private TileMap tileMap;
    private Player player;
    private Point2D.Double respawnPoint;
    private LightPole lastVisitedPole;
    private Critter preferredAlly;

    private List<Collectible> collectibles = new ArrayList<>();
    private List<Critter> critters = new ArrayList<>();
    private List<LightPole> lightPoles = new ArrayList<>();
    private List<MovingPlatform> movingPlatforms = new ArrayList<>();
    private List<SeesawPlatform> seesaws = new ArrayList<>();
    private List<RollingBoulder> boulders = new ArrayList<>();
    private List<PuzzleGate> puzzleGates = new ArrayList<>();
    private List<PuzzleSwitch> puzzleSwitches = new ArrayList<>();
    private ClockworkQueen boss;
    private boolean bossDefeatHandled;
    private double bossHintCooldown;
    private double allyBossCooldown;
    private final List<Projectile> projectiles = new ArrayList<>();
    private final List<AcornTreat> acornTreats = new ArrayList<>();
    private final List<Particle> particles = new ArrayList<>();

    private int totalAcorns;
    private int levelFireflies;
    private int totalFireflies;
    private int totalPossibleFireflies;
    private int tamingCrystals;
    private int tamedFriends;

    private double fireCooldown;
    private double tameCooldown;
    private double waterTrailTimer;
    private double goalReminderCooldown;

    // Tap (< 0.22s) fires short elemental arc; Hold (>= 0.22s) shoots straight!
    private boolean chargingPrimary;
    private double primaryHoldTimer;
    private boolean primaryFiredStraight;
    private boolean chargingVine;
    private double vineHoldTimer;
    private boolean vineFiredStraight;
    private ElementType activeStriderTrail;
    private double striderHoldTimer;
    private double striderTrailSparkTimer;
    private int lastAimY;

    private boolean paused;
    private final FireflyUpgradeOverlay upgradeOverlay = new FireflyUpgradeOverlay();
    private double bannerTimer;
    private String bannerTitle = "";
    private String bannerSubtitle = "";

    private double stageClearTimer;
    private double gameOverTimer;
    private double chimneyTimer;
    private double frogAnimTime;
    private int nextTutorialHintIndex;
    private boolean wasInHiddenCave;

    public PlayingState(GameContext ctx) {
        this(ctx, 0);
    }

    public PlayingState(GameContext ctx, int startLevelIndex) {
        this.ctx = ctx;
        this.bg = new BackgroundRenderer(GameContext.LOGICAL_WIDTH, GameContext.LOGICAL_HEIGHT);
        this.camera = new Camera(GameContext.LOGICAL_WIDTH, GameContext.LOGICAL_HEIGHT);
        int clamped = Math.max(0, Math.min(levels.size() - 1, startLevelIndex));
        loadLevel(clamped, List.of());
    }

    /** Public helper for jumping straight to a stage index (handy for testing/level select). */
    public void jumpToLevel(int index) {
        loadLevel(Math.max(0, Math.min(levels.size() - 1, index)), List.of());
    }

    public ClockworkQueen getBoss() {
        return boss;
    }

    private void loadLevel(int index, List<Critter> carriedAllies) {
        this.levelIndex = index;
        LevelData data = levels.get(index);
        if (data.foxTutorialOnly()) {
            ctx.setHeroKind(SpriteBank.HeroKind.FOX);
        }
        this.nextTutorialHintIndex = 0;
        this.wasInHiddenCave = false;
        this.tileMap = new TileMap(data);
        this.respawnPoint = tileMap.getSpawnPoint();
        this.lastVisitedPole = null;
        this.preferredAlly = null;
        this.player = new Player(respawnPoint.x, respawnPoint.y, ctx.maxHearts());
        this.collectibles = tileMap.createCollectibles();
        this.critters = tileMap.createCritters();
        this.lightPoles = tileMap.createLightPoles();
        this.movingPlatforms = tileMap.createMovingPlatforms();
        this.seesaws = tileMap.createSeesaws();
        this.boulders = tileMap.createBoulders(this.seesaws);
        this.puzzleGates = tileMap.getPuzzleGates();
        this.puzzleSwitches = tileMap.createSwitches();
        this.boss = tileMap.createBoss();
        this.bossDefeatHandled = false;
        this.bossHintCooldown = 0;
        this.allyBossCooldown = 0;
        for (LightPole pole : lightPoles) {
            pole.initHiddenState(tileMap);
        }
        this.projectiles.clear();
        this.acornTreats.clear();
        this.particles.clear();
        clearAttackCharges();

        // Bring your loyal tamed squad along into the next stage (capped at unlocked Ally Slots, max 2)!
        int carryCount = Math.min(carriedAllies.size(), ctx.maxAllySlots());
        for (int i = 0; i < carryCount; i++) {
            Critter prev = carriedAllies.get(i);
            double ax = Math.max(4, respawnPoint.x - 14 - i * 12);
            double ay = respawnPoint.y - (prev.getVariant() == Critter.Variant.FLYER ? 16 : 0);
            this.critters.add(prev.createTamedCopyAt(ax, ay));
        }

        this.levelFireflies = 0;
        int jarsInStage = (int) collectibles.stream()
            .filter(c -> c.getType() == Collectible.Type.FIREFLY_JAR)
            .count();
        this.totalPossibleFireflies += jarsInStage;

        this.stageClearTimer = 0;
        this.gameOverTimer = 0;
        this.paused = false;
        showBanner(data.name(), data.subtitle(), 3.2);

        camera.snapTo(player.getCenterX(), player.getCenterY(), tileMap.getWidthPx(), tileMap.getHeightPx());
    }

    private void showBanner(String title, String subtitle, double seconds) {
        this.bannerTitle = title;
        this.bannerSubtitle = subtitle;
        this.bannerTimer = seconds;
    }

    private int countLitPoles() {
        int count = 0;
        for (LightPole pole : lightPoles) {
            if (pole.isLit()) count++;
        }
        return count;
    }

    private void saveRespawnAtPole(LightPole pole) {
        int col = (int) Math.floor(pole.getCenterX() / TileMap.TILE_SIZE);
        int belowRow = (int) Math.floor((pole.getY() + pole.getHeight() + 2) / TileMap.TILE_SIZE);
        if (tileMap.isSupportAt(col, belowRow) && !tileMap.isHazardAt(col, belowRow)) {
            pole.markCheckpointSaved();
            lastVisitedPole = pole;
            respawnPoint = new Point2D.Double(pole.getX() + 3, pole.getY() + 2);
        }
    }

    private int countActiveWildCritters() {
        int count = 0;
        for (Critter c : critters) {
            if (c.isActive() && !c.isTamed()) count++;
        }
        return count;
    }

    private List<Critter> getActiveAllies() {
        List<Critter> allies = new ArrayList<>();
        for (Critter c : critters) {
            if (c.isActive() && c.isTamed()) {
                allies.add(c);
            }
        }
        return allies;
    }

    private Critter findNearestMountableAlly() {
        if (preferredAlly != null && preferredAlly.isActive() && preferredAlly.isTamed() && !preferredAlly.isMounted()) {
            double pd = Math.hypot(preferredAlly.getCenterX() - player.getCenterX(), preferredAlly.getCenterY() - player.getCenterY());
            if (pd <= MOUNT_RANGE_PX * 1.45) {
                return preferredAlly;
            }
        }
        Critter nearest = null;
        double bestDist = MOUNT_RANGE_PX;
        for (Critter c : critters) {
            if (!c.isActive() || !c.isTamed() || c.isMounted()) {
                continue;
            }
            double d = Math.hypot(c.getCenterX() - player.getCenterX(), c.getCenterY() - player.getCenterY());
            if (d <= bestDist) {
                bestDist = d;
                nearest = c;
            }
        }
        return nearest;
    }

    /**
     * Finds the closest unmounted tamed ally within {@link #FEED_RANGE_PX} that is damaged or exhausted
     * (prioritizing damaged allies first, and skipping allies that already have an acorn in flight).
     */
    private Critter findNearestFeedableAlly() {
        Critter best = null;
        boolean bestDamaged = false;
        double bestDist = FEED_RANGE_PX;
        for (Critter c : critters) {
            if (!c.needsCare() || hasPendingTreatFor(c)) {
                continue;
            }
            double d = Math.hypot(c.getCenterX() - player.getCenterX(), c.getCenterY() - player.getCenterY());
            if (d > FEED_RANGE_PX) {
                continue;
            }
            boolean damaged = c.isDamaged();
            if (best == null || (damaged && !bestDamaged) || (damaged == bestDamaged && d < bestDist)) {
                best = c;
                bestDamaged = damaged;
                bestDist = d;
            }
        }
        return best;
    }

    private boolean hasPendingTreatFor(Critter ally) {
        for (AcornTreat treat : acornTreats) {
            if (treat.isActive() && treat.getTarget() == ally) {
                return true;
            }
        }
        return false;
    }

    private void updateAcornTreats(double dt) {
        Iterator<AcornTreat> it = acornTreats.iterator();
        while (it.hasNext()) {
            AcornTreat treat = it.next();
            boolean arrived = treat.update(dt, particles, rng);
            if (arrived) {
                Critter ally = treat.getTarget();
                boolean healedHp = ally.feedAcorn();
                ctx.sound().playHappyChirp();
                Particle.spawnSparkles(particles, rng, ally.getCenterX(), ally.getCenterY() - 3, Palette.TEXT_GOLD, 12);
                Particle.spawnSparkles(particles, rng, ally.getCenterX(), ally.getCenterY() - 3, Palette.TAME_PINK, 10);
                if (healedHp) {
                    showBanner(
                        "Fed " + ally.getVariant().displayName() + "! (+1 Ally HP)",
                        "Ally HP: " + ally.formatAllyHp() + "/" + Critter.MAX_ALLY_HP + " · Stamina refreshed!",
                        1.8
                    );
                } else {
                    showBanner(
                        "Tossed Acorn to " + ally.getVariant().displayName() + "!",
                        "Happy chirp! Riding stamina refreshed!",
                        1.7
                    );
                }
            }
            if (!treat.isActive()) {
                it.remove();
            }
        }
    }

    /**
     * Triggered ONLY when the hero loses their last heart (0 / 5 hearts):
     *   1. If at least one tamed ally is active -> sacrifice 1 ally and revive right in its place with full 5 hearts!
     *   2. If no tamed allies -> consume 1 Life and revive at the last visited Light Pole with full 5 hearts!
     *   3. If out of Lives -> show brief Game Over banner and return to the World Map with fresh lives.
     */
    private void handleHeroLastHeartDefeat() {
        if (tryReviveViaAlly()) {
            player.resetHearts();
            return;
        }
        ctx.loseLife();
        if (ctx.lives() > 0) {
            player.resetHearts();
            respawnAtCheckpoint(false);
            String sub = ctx.lives() == 1 ? "1 Life left — watch your hearts!" : ctx.lives() + " Lives left!";
            showBanner(
                lastVisitedPole != null ? "Revived at Last Light Pole!" : "Revived at Stage Start!",
                sub,
                2.0
            );
        } else {
            gameOverTimer = 2.0;
            ctx.sound().playHurt();
            showBanner("Out of Lives!", "Returning to the World Map...", 2.0);
        }
    }

    /**
     * Revives the hero right in the place of one current tamed ally when down to the last heart!
     */
    private boolean tryReviveViaAlly() {
        List<Critter> allies = getActiveAllies();
        if (allies.isEmpty()) {
            return false;
        }
        // If currently mounted, the mount shields you in place; otherwise prefer a dry-ground/flying ally!
        Critter guardian = player.getMountedAlly();
        if (guardian == null) {
            guardian = allies.get(allies.size() - 1);
            for (Critter candidate : allies) {
                int col = (int) Math.floor(candidate.getCenterX() / TileMap.TILE_SIZE);
                int footRow = (int) Math.floor((candidate.getY() + candidate.getHeight() + 2) / TileMap.TILE_SIZE);
                if (!tileMap.isWaterAt(col, footRow)) {
                    guardian = candidate;
                    break;
                }
            }
        }

        double rx = Math.max(8, Math.min(tileMap.getWidthPx() - 20, guardian.getX()));
        double ry = Math.max(18, Math.min(tileMap.getHeightPx() - 28, guardian.getY()));

        guardian.setMounted(false);
        guardian.setActive(false);
        player.reviveAtAlly(rx, ry);

        ctx.sound().playAllyRevive();
        camera.triggerShake(2.2, 0.16);
        Particle.spawnSparkles(particles, rng, rx + 7, ry + 5, Palette.TAME_PINK, 16);
        Particle.spawnSparkles(particles, rng, rx + 7, ry + 5, Palette.TEXT_GOLD, 12);

        int remaining = allies.size() - 1;
        String sub = remaining > 0
            ? remaining + (remaining == 1 ? " ally still by your side!" : " allies still by your side!")
            : "No allies left — protect your hearts!";
        showBanner("Revived in Ally's Place!", sub, 2.2);
        return true;
    }

    @Override
    public void update(double dt, InputState input) {
        if (upgradeOverlay.isOpen()) {
            FireflyUpgradeOverlay.Outcome out = upgradeOverlay.update(dt, input, ctx);
            if (out == FireflyUpgradeOverlay.Outcome.MAX_HEART_UPGRADED) {
                player.upgradeMaxHearts(ctx.maxHearts());
                camera.triggerShake(1.6, 0.14);
                Particle.spawnSparkles(particles, rng, player.getCenterX(), player.getCenterY(), Palette.TEXT_CORAL, 14);
                Particle.spawnSparkles(particles, rng, player.getCenterX(), player.getCenterY(), Palette.TEXT_GOLD, 12);
            } else if (out == FireflyUpgradeOverlay.Outcome.ALLY_SLOT_UPGRADED) {
                camera.triggerShake(1.6, 0.14);
                Particle.spawnSparkles(particles, rng, player.getCenterX(), player.getCenterY(), Palette.TAME_PINK, 16);
                Particle.spawnSparkles(particles, rng, player.getCenterX(), player.getCenterY(), Palette.TEXT_GOLD, 12);
            }
            return;
        }
        if (input.isPauseJustPressed()) {
            paused = !paused;
            clearAttackCharges();
            return;
        }
        if (!paused && input.isUpgradeMenuJustPressed()) {
            clearAttackCharges();
            upgradeOverlay.open();
            ctx.sound().playAcorn();
            return;
        }
        if (input.isMuteJustPressed()) {
            ctx.sound().toggleMute();
        }
        if (paused) {
            if (input.isTitleJustPressed()) {
                ctx.setSelectedLevelIndex(levelIndex);
                ctx.states().setState(new WorldMapState(ctx));
            }
            return;
        }

        if (input.isSwitchHeroJustPressed()) {
            if (tileMap.getLevelData().foxTutorialOnly()) {
                ctx.sound().playResist();
                showBanner(
                    "Meet Bramble the Frog First!",
                    "Reach the Cozy Cabin to unlock [A] Hero Switch!",
                    2.2
                );
            } else {
                ctx.toggleHeroKind();
                clearAttackCharges();
                ctx.sound().playAcorn();
                Particle.spawnSparkles(particles, rng, player.getCenterX(), player.getCenterY(), Palette.SPARKLE_GOLD, 10);
            }
        }

        if (input.isRespawnJustPressed()) {
            respawnAtCheckpoint(false);
        }

        if (fireCooldown > 0) fireCooldown = Math.max(0, fireCooldown - dt);
        if (tameCooldown > 0) tameCooldown = Math.max(0, tameCooldown - dt);
        if (goalReminderCooldown > 0) goalReminderCooldown = Math.max(0, goalReminderCooldown - dt);
        if (bossHintCooldown > 0) bossHintCooldown = Math.max(0, bossHintCooldown - dt);
        if (allyBossCooldown > 0) allyBossCooldown = Math.max(0, allyBossCooldown - dt);

        bg.update(dt);
        tileMap.update(dt, player.getX(), player.getY(), player.getWidth(), player.getHeight());
        List<int[]> regrownBushes = tileMap.pollRegrownBushes();
        if (!regrownBushes.isEmpty()) {
            for (int[] cell : regrownBushes) {
                double bx = cell[0] * TileMap.TILE_SIZE + 8.0;
                double by = cell[1] * TileMap.TILE_SIZE + 8.0;
                Particle.spawnLeaves(particles, rng, bx, by, 7);
                Particle.spawnSparkles(particles, rng, bx, by, Palette.LEAF_EMERALD, 5);
            }
        }
        List<int[]> flooded = tileMap.pollFloodedCells();
        if (!flooded.isEmpty()) {
            ctx.sound().playWaterSplash();
            for (int[] cell : flooded) {
                double fx = cell[0] * TileMap.TILE_SIZE + 8.0;
                double fy = cell[1] * TileMap.TILE_SIZE + 8.0;
                Particle.spawnSparkles(particles, rng, fx, fy, Palette.WATER_SPLASH, 6);
                Particle.spawnSparkles(particles, rng, fx, fy, Palette.WATER_MINT, 4);
            }
        }
        updateParticles(dt);
        frogAnimTime += dt;

        // Progressive tutorial signposts as the heroes explore Stages 1-1 through 1-5 puzzles!
        TutorialHint[] activeHints = tileMap.getLevelData().foxTutorialOnly()
            ? FOX_TUTORIAL_HINTS
            : (levelIndex == 1 ? FROG_TUTORIAL_HINTS
                : (levelIndex == 2 ? LAGOON_PUZZLE_HINTS
                    : (levelIndex == 3 ? DRIFTWOOD_PUZZLE_HINTS
                        : (levelIndex == 4 ? ATOLL_PUZZLE_HINTS : null))));
        if (activeHints != null && nextTutorialHintIndex < activeHints.length) {
            int heroCol = (int) Math.floor(player.getCenterX() / TileMap.TILE_SIZE);
            while (nextTutorialHintIndex < activeHints.length
                    && heroCol >= activeHints[nextTutorialHintIndex].triggerCol()) {
                TutorialHint hint = activeHints[nextTutorialHintIndex++];
                showBanner(hint.title(), hint.subtitle(), 3.6);
            }
        }

        // Hidden waterfall cave hint: without a tamed Wing-Bot (Fly-Beetle), only the cave entrance is lit!
        boolean inHiddenCave = tileMap.isHeroAtOrInsideHiddenCave(player.getCenterX(), player.getCenterY());
        if (inHiddenCave && !wasInHiddenCave && !hasTamedFlyer()) {
            showBanner(
                "Dark Waterfall Cave!",
                "Only the entrance is lit — tame a Wing-Bot to glow in the dark!",
                3.4
            );
        }
        wasInHiddenCave = inHiddenCave;

        if (bannerTimer > 0) {
            bannerTimer = Math.max(0, bannerTimer - dt);
        }

        // Cozy chimney smoke puffing from the goal cabin
        chimneyTimer += dt;
        if (chimneyTimer >= 0.45) {
            chimneyTimer = 0;
            double sx = tileMap.getGoalBounds().x + 24;
            double sy = tileMap.getGoalBounds().y + 1;
            particles.add(new Particle(sx, sy, 4 + rng.nextDouble() * 5, -14 - rng.nextDouble() * 8, -4, 0.9, 2, Palette.CLOUD_LIGHT));
        }

        // Out of lives countdown before returning to World Map
        if (gameOverTimer > 0) {
            gameOverTimer -= dt;
            if (gameOverTimer <= 0) {
                ctx.resetLives();
                ctx.states().setState(new WorldMapState(ctx));
            }
            return;
        }

        // Stage clear celebration countdown before advancing
        if (stageClearTimer > 0) {
            stageClearTimer -= dt;
            if (stageClearTimer <= 0) {
                ctx.markLevelCleared(levelIndex);
                if (levelIndex + 1 < levels.size()) {
                    ctx.setSelectedLevelIndex(levelIndex + 1);
                    List<Critter> squad = getActiveAllies();
                    player.dismount(false);
                    loadLevel(levelIndex + 1, squad);
                } else {
                    ctx.setSelectedLevelIndex(levelIndex);
                    ctx.states().setState(new VictoryState(
                        ctx,
                        totalAcorns,
                        totalFireflies,
                        totalPossibleFireflies,
                        tamingCrystals,
                        tamedFriends
                    ));
                }
            }
            return;
        }

        // Mount / Dismount any tamed ally with [S], Switch / Cycle with [W], and Release with [E]!
        if (input.isSwitchAllyJustPressed()) {
            handleSwitchAlly();
        }
        if (input.isMountJustPressed()) {
            handleMountToggle();
        }
        if (input.isReleaseAllyJustPressed()) {
            handleReleaseAlly();
        }

        // Update sideways-moving sky platforms first so their deltaX carries the hero cleanly!
        for (MovingPlatform mp : movingPlatforms) {
            mp.update(dt);
        }

        // Update tilting seesaws, rolling puzzle boulders, and brass puzzle gates!
        for (SeesawPlatform sp : seesaws) {
            if (sp.update(dt, tileMap)) {
                ctx.sound().playSeesawCreak();
                Particle.spawnLeaves(particles, rng, sp.getPivotX(), sp.getPivotY(), 8);
            }
        }
        for (PuzzleGate gate : puzzleGates) {
            gate.update(dt);
        }
        for (PuzzleSwitch sw : puzzleSwitches) {
            if (sw.update(dt, player, critters, boulders)) {
                ctx.sound().playAcorn();
                Particle.spawnSparkles(particles, rng, sw.getCenterX(), sw.getY(), Palette.TAME_PINK, 8);
            }
            int spreadStep;
            while ((spreadStep = sw.pollNextVineSpreadStep()) >= 0) {
                int roofRow = sw.getTileRow() + 1;
                int[] targetCols = (spreadStep == 0)
                    ? new int[]{sw.getTileCol()}
                    : new int[]{sw.getTileCol() + spreadStep, sw.getTileCol() - spreadStep};
                boolean anyWrapped = false;
                for (int tc : targetCols) {
                    if (tileMap.spreadSunflowerVineTo(tc, roofRow)) {
                        anyWrapped = true;
                        double wx = tc * TileMap.TILE_SIZE + 8.0;
                        double wy = roofRow * TileMap.TILE_SIZE + 8.0;
                        Particle.spawnSparkles(particles, rng, wx, wy, Palette.LEAF_EMERALD, 8);
                        Particle.spawnLeaves(particles, rng, wx, wy, 5);
                    }
                }
                if (anyWrapped) {
                    ctx.sound().playVineWrap();
                }
            }
            if (sw.pollVineSpreadFinished()) {
                boolean emerged = emergeLinkedSteamBoilers(sw.getVaultGroupId());
                if (emerged) {
                    showBanner(
                        "Vapor Machine Sprouted Nearby!",
                        "Search nearby platforms & peaks — burn bushes, Water [F], Fire [F]!",
                        3.2
                    );
                }
            }
        }
        evaluateSwitchVaults();
        for (RollingBoulder boulder : boulders) {
            RollingBoulder.TickEvent bev = boulder.update(dt, tileMap, puzzleGates, puzzleSwitches);
            switch (bev) {
                case LAUNCHED -> {
                    ctx.sound().playSlam();
                    camera.triggerShake(1.4, 0.12);
                    Particle.spawnDust(particles, rng, boulder.getCenterX(), boulder.getY() + boulder.getHeight(), 8);
                }
                case SPLASHED_IN_WATER -> {
                    ctx.sound().playWaterSplash();
                    Particle.spawnSparkles(particles, rng, boulder.getCenterX(), boulder.getY() + 6, Palette.WATER_SPLASH, 14);
                    Particle.spawnSparkles(particles, rng, boulder.getCenterX(), boulder.getY() + 6, Palette.WATER_MINT, 8);
                }
                case RESPAWNED -> {
                    Particle.spawnSparkles(particles, rng, boulder.getCenterX(), boulder.getCenterY(), Palette.SPARKLE_GOLD, 10);
                    Particle.spawnLeaves(particles, rng, boulder.getCenterX(), boulder.getY() + 20, 8);
                }
                case DOOR_SLAMMED -> {
                    ctx.sound().playShatter();
                    ctx.sound().playPuzzleSolved();
                    camera.triggerShake(3.4, 0.24);
                    Particle.spawnDust(particles, rng, boulder.getCenterX(), boulder.getCenterY(), 14);
                    Particle.spawnSparkles(particles, rng, boulder.getCenterX(), boulder.getCenterY(), new Color(0xD8E6EE), 16);
                    Particle.spawnSparkles(particles, rng, boulder.getCenterX(), boulder.getCenterY(), Palette.TEXT_GOLD, 16);
                    if (boulder.getSlammedGate() != null) {
                        Particle.spawnSparkles(particles, rng, boulder.getSlammedGate().getCenterX(), boulder.getSlammedGate().getCenterY(), Palette.TEXT_GOLD, 16);
                    }
                    showBanner("Iron Door Slammed Open!", "Douse the uncovered Light Pole with Frog [F]!", 2.4);
                }
                case NONE -> {}
            }
        }

        // Update hero & react to physics / mount ability events
        Player.UpdateEvents events = player.update(dt, input, tileMap, movingPlatforms, seesaws, boulders);
        if (events.jumped()) {
            ctx.sound().playJump();
            Particle.spawnDust(particles, rng, player.getCenterX(), player.getY() + player.getHeight(), 5);
        }
        if (events.doubleJumped()) {
            ctx.sound().playDoubleJump();
            Particle.spawnSparkles(particles, rng, player.getCenterX(), player.getY() + player.getHeight(), Palette.TAME_PINK, 10);
            Particle.spawnSparkles(particles, rng, player.getCenterX(), player.getY() + player.getHeight(), Palette.SPARKLE_GOLD, 6);
        }
        if (events.flyingFlap()) {
            Particle.spawnSparkles(particles, rng, player.getCenterX(), player.getY() + player.getHeight() - 2, Palette.TAME_VIOLET, 3);
        }
        if (events.landed()) {
            Color landColor = player.isOnWaterSurface() ? Palette.WATER_SPLASH : Palette.DUST;
            Particle.spawnSparkles(particles, rng, player.getCenterX(), player.getY() + player.getHeight(), landColor, 4);
        }
        if (events.slammedGround()) {
            camera.triggerShake(events.shatteredTile() != null ? 3.2 : 2.1, 0.18);
            if (events.shatteredTile() != null) {
                ctx.sound().playShatter();
                Color shardColor = events.shatteredTile() == com.acornhop.world.TileType.ICE
                    ? Palette.ICE_FROST
                    : new Color(0xA6BAC4);
                Particle.spawnSparkles(particles, rng, events.shatterX(), events.shatterY(), shardColor, 16);
                Particle.spawnDust(particles, rng, events.shatterX(), events.shatterY(), 8);
            } else {
                ctx.sound().playSlam();
                Particle.spawnDust(particles, rng, player.getCenterX(), player.getY() + player.getHeight(), 10);
            }
        }
        if (events.skatingOnWater()) {
            waterTrailTimer += dt;
            if (waterTrailTimer >= 0.06) {
                waterTrailTimer = 0;
                particles.add(new Particle(
                    player.getCenterX() + (rng.nextDouble() - 0.5) * 8,
                    player.getY() + player.getHeight() - 1,
                    -player.getVx() * 0.25 + (rng.nextDouble() - 0.5) * 16,
                    -22 - rng.nextDouble() * 18,
                    110,
                    0.28,
                    2,
                    rng.nextBoolean() ? Palette.WATER_SPLASH : Palette.WATER_MINT
                ));
            }
        }
        switch (events.mountEvent()) {
            case LOW_STAMINA_WARN -> {
                ctx.sound().playResist();
                Particle.spawnSparkles(particles, rng, player.getCenterX(), player.getY() + player.getHeight(), Palette.TEXT_GOLD, 5);
            }
            case HP_DRAINED -> {
                ctx.sound().playHurt();
                camera.triggerShake(1.8, 0.12);
                Particle.spawnSparkles(particles, rng, player.getCenterX(), player.getY() + player.getHeight(), Palette.TEXT_CORAL, 10);
                String hpLeft = player.isMounted() ? player.getMountedAlly().formatAllyHp() : "0";
                showBanner(
                    "Ally Tired! (-1 HP, " + hpLeft + "/" + Critter.MAX_ALLY_HP + " left)",
                    "Hop off [S] so your ally can cool off!",
                    1.8
                );
            }
            case ALLY_COLLAPSED -> {
                ctx.sound().playHurt();
                camera.triggerShake(2.6, 0.18);
                Particle.spawnLeaves(particles, rng, player.getCenterX(), player.getY() + player.getHeight(), 14);
                showBanner(
                    "Ally Collapsed from Exhaustion!",
                    "Watch the stamina bar & hop off [S] to rest!",
                    2.4
                );
            }
            case NONE -> {}
        }

        // Hero special attacks (Tap = short arc, Hold = straight shot for Fire/Water/Vine!)
        handleHeroSpecialAttacks(dt, input);
        updateProjectiles(dt);
        updateAcornTreats(dt);

        // Water dunk (on foot), Fire/Magma hazard, or Pit fall:
        // Consume 5 hearts first; only on the LAST heart revive in a tamed ally's place (or spend 1 Life at last Light Pole)!
        if (events.fellInWater() || events.touchedHazard() || player.getY() > tileMap.getHeightPx() + 24) {
            if (events.fellInWater()) {
                ctx.sound().playWaterSplash();
                Particle.spawnSparkles(particles, rng, player.getCenterX(), player.getY() + 6, Palette.WATER_SPLASH, 12);
                Particle.spawnSparkles(particles, rng, player.getCenterX(), player.getY() + 6, Palette.WATER_MINT, 8);
            } else if (events.touchedHazard()) {
                if (!player.isInvulnerable()) {
                    Particle.spawnSparkles(particles, rng, player.getCenterX(), player.getCenterY(), Palette.FIRE_ORANGE, 10);
                    if (player.takeCozyBump(player.getCenterX() + (player.isFacingLeft() ? -12 : 12))) {
                        ctx.sound().playHurt();
                        camera.triggerShake(2.2, 0.15);
                        if (player.getHearts() <= 0) {
                            handleHeroLastHeartDefeat();
                        }
                    }
                }
            }
            if (events.fellInWater() || player.getY() > tileMap.getHeightPx() + 24) {
                player.loseOneHeart();
                if (player.getHearts() <= 0) {
                    handleHeroLastHeartDefeat();
                } else {
                    respawnAtCheckpoint(!events.fellInWater());
                }
            }
        }

        // Collectibles (Golden Acorns, Firefly Jars, Taming Crystals, and random Extra-Life 1-UPs!)
        for (Collectible item : collectibles) {
            item.update(dt);
            if (item.isActive() && player.intersects(item)) {
                item.setActive(false);
                switch (item.getType()) {
                    case ACORN -> {
                        totalAcorns++;
                        ctx.sound().playAcorn();
                        Particle.spawnSparkles(particles, rng, item.getCenterX(), item.getCenterY(), Palette.SPARKLE_GOLD, 8);
                    }
                    case FIREFLY_JAR -> {
                        boolean wasReady = ctx.canAffordAnyUpgrade();
                        levelFireflies++;
                        totalFireflies++;
                        ctx.addFireflyJar();
                        Particle.spawnSparkles(particles, rng, item.getCenterX(), item.getCenterY(), Palette.FIREFLY_CORE, 14);
                        if (!wasReady && ctx.canAffordAnyUpgrade()) {
                            ctx.sound().playTameUpgrade();
                            Particle.spawnSparkles(particles, rng, player.getCenterX(), player.getCenterY(), Palette.TEXT_GOLD, 16);
                            String sub;
                            if (ctx.canAffordHeartUpgrade() && ctx.canAffordAllySlotUpgrade()) {
                                sub = "Press [U] for +1 Max Heart or +1 Ally Slot!";
                            } else if (ctx.canAffordAllySlotUpgrade()) {
                                sub = "Press [U] anytime to unlock a 2nd Ally Slot!";
                            } else {
                                sub = "Press [U] anytime to claim +1 Max Heart!";
                            }
                            showBanner("Firefly Upgrade Ready!", sub, 2.8);
                        } else {
                            ctx.sound().playFirefly();
                        }
                    }
                    case TAMING_CRYSTAL -> {
                        tamingCrystals++;
                        ctx.sound().playCrystal();
                        Particle.spawnSparkles(particles, rng, item.getCenterX(), item.getCenterY(), Palette.TAME_VIOLET, 14);
                        boolean refreshedAny = false;
                        for (Critter ally : getActiveAllies()) {
                            if (ally.isDamaged() || ally.isExhausted()) {
                                ally.feedAcorn();
                                refreshedAny = true;
                                Particle.spawnSparkles(particles, rng, ally.getCenterX(), ally.getCenterY(), Palette.TAME_PINK, 10);
                            }
                        }
                        if (refreshedAny) {
                            showBanner("Taming Crystal! Ally Energized!", "Restored Ally HP & riding stamina!", 2.0);
                        } else if (ctx.canUpgradeAllySlots()) {
                            showBanner("Taming Crystal Collected!", "Unlock a 2nd Ally Slot (Max 2) in [U] Upgrades!", 2.0);
                        }
                    }
                    case HEART_HEAL -> {
                        boolean healed = player.healOneHeart();
                        ctx.sound().playHeal();
                        Particle.spawnSparkles(particles, rng, item.getCenterX(), item.getCenterY(), Palette.TEXT_CORAL, 12);
                        Particle.spawnSparkles(particles, rng, item.getCenterX(), item.getCenterY(), Palette.TAME_PINK, 8);
                        if (healed) {
                            showBanner("+1 Heart Restored!", "Health: " + player.getHearts() + "/" + player.getMaxHearts() + " Hearts", 1.5);
                        }
                    }
                    case EXTRA_LIFE -> {
                        ctx.addLife();
                        ctx.sound().playExtraLife();
                        camera.triggerShake(1.4, 0.12);
                        Particle.spawnSparkles(particles, rng, item.getCenterX(), item.getCenterY(), new Color(0xE4F1F8), 16);
                        Particle.spawnSparkles(particles, rng, item.getCenterX(), item.getCenterY(), Palette.SPARKLE_GOLD, 10);
                        showBanner("Silver Orb! +1 Life!", "You now have " + ctx.lives() + " Lives!", 2.2);
                    }
                }
            }
        }

        // Unified Light Poles: spawn bugs while LIT, reveal when covering Bush/Ice/Brick is destroyed,
        // and serve as respawn checkpoints once uncovered!
        int litPoles = countLitPoles();
        int activeWild = countActiveWildCritters();
        int wildCap = litPoles * 3 + 2;
        for (LightPole pole : lightPoles) {
            if (pole.pollJustRevealed(tileMap)) {
                ctx.sound().playCheckpoint();
                Particle.spawnSparkles(particles, rng, pole.getCenterX(), pole.getCenterY(), Palette.TEXT_GOLD, 16);
                showBanner("Hidden Light Pole Revealed!", "Douse it with Water [F as Frog]!", 2.2);
            }
            boolean hidden = pole.isHiddenBehindBlock(tileMap);
            Critter spawned = pole.updateAndMaybeSpawn(dt, litPoles, activeWild < wildCap, hidden);
            if (spawned != null) {
                critters.add(spawned);
                activeWild++;
                double sy = hidden ? (pole.getY() - 8) : (pole.getY() + 4);
                Particle.spawnSparkles(particles, rng, pole.getCenterX(), sy, Palette.FIREFLY_CORE, 8);
            }
            if (!hidden && pole != lastVisitedPole && player.intersects(pole)) {
                saveRespawnAtPole(pole);
            }
        }

        // Update all critters (wild jumpers/flyers/water spiders & unmounted tamed allies)
        int allyIndex = 0;
        for (Critter beetle : critters) {
            if (beetle.isMounted()) {
                continue;
            }
            int slotIdx = beetle.isTamed() ? allyIndex++ : 0;
            beetle.update(dt, tileMap, player, critters, slotIdx);
            if (beetle.consumeTeleportedFlag()) {
                Particle.spawnSparkles(particles, rng, beetle.getCenterX(), beetle.getCenterY(), Palette.TAME_PINK, 8);
            }
        }

        // Unmounted tamed allies help fight wild foes!
        resolveAllyBattles();

        // World-1 Boss Fight (Stage 1-10: The Clockwork Queen!)
        if (boss != null) {
            updateBoss(dt);
        }

        // Player vs Critters
        for (Critter beetle : critters) {
            if (!beetle.isActive() || beetle.isMounted() || !player.intersects(beetle)) {
                continue;
            }
            if (beetle.isTamed()) {
                if (player.isFallingOn(beetle)) {
                    player.bounceOffCritter();
                    ctx.sound().playBounce();
                    Particle.spawnSparkles(particles, rng, beetle.getCenterX(), beetle.getY(), Palette.TAME_PINK, 8);
                }
            } else if (player.isFallingOn(beetle)) {
                beetle.setActive(false);
                player.bounceOffCritter();
                ctx.sound().playStomp();
                camera.triggerShake(1.4, 0.10);
                Particle.spawnLeaves(particles, rng, beetle.getCenterX(), beetle.getCenterY(), 10);
                maybeDropFromDefeatedFoe(beetle.getX(), beetle.getY());
            } else if (!beetle.isVineWrapped() && !beetle.isInReleaseGrace() && !player.isInvulnerable()) {
                // Vine-wrapped foes are safely immobilized and cannot hurt you!
                // Lose hearts first; only on the LAST heart revive in a tamed ally's place (or spend 1 Life)!
                if (player.takeCozyBump(beetle.getCenterX())) {
                    ctx.sound().playHurt();
                    camera.triggerShake(2.4, 0.16);
                    Particle.spawnLeaves(particles, rng, player.getCenterX(), player.getCenterY(), 8);
                    if (player.getHearts() <= 0) {
                        handleHeroLastHeartDefeat();
                    }
                }
            }
        }

        // Goal Cozy Cabin check:
        //  - Stage 1-1 (Fox Tutorial): Meet Bramble the Frog right outside the Cabin (no Water Shot yet)!
        //  - Stages 1-2+: Requires ALL Light Poles to be turned OFF first!
        java.awt.geom.Rectangle2D.Double goalZone = tileMap.getLevelData().foxTutorialOnly()
            ? new java.awt.geom.Rectangle2D.Double(
                tileMap.getGoalBounds().x - 24,
                tileMap.getGoalBounds().y,
                tileMap.getGoalBounds().width + 24,
                tileMap.getGoalBounds().height
            )
            : tileMap.getGoalBounds();

        if (player.getBounds().intersects(goalZone)) {
            if (tileMap.getLevelData().foxTutorialOnly()) {
                stageClearTimer = 2.6;
                showBanner(
                    "You Met Bramble the Frog!",
                    "Bramble joins you — learn Frog powers in 1-2!",
                    2.6
                );
                ctx.sound().playLevelClear();
                double fx = tileMap.getGoalBounds().x - 12;
                double fy = tileMap.getGoalBounds().y + 20;
                Particle.spawnSparkles(particles, rng, fx, fy, Palette.LEAF_EMERALD, 18);
                Particle.spawnSparkles(particles, rng, tileMap.getGoalBounds().getCenterX(), tileMap.getGoalBounds().getCenterY(), Palette.TEXT_GOLD, 22);
            } else if (tileMap.getLevelData().bossStage()) {
                if (boss == null || boss.isDefeated()) {
                    stageClearTimer = 2.4;
                    showBanner(
                        "World 1 Complete!",
                        "The Clockwork Queen is vanquished — cozy victory!",
                        2.4
                    );
                    ctx.sound().playLevelClear();
                    Particle.spawnSparkles(particles, rng, tileMap.getGoalBounds().getCenterX(), tileMap.getGoalBounds().getCenterY(), Palette.TEXT_GOLD, 26);
                } else if (goalReminderCooldown <= 0) {
                    goalReminderCooldown = 2.2;
                    ctx.sound().playResist();
                    showBanner("Defeat the Clockwork Queen!", boss.getCounterHint(), 2.0);
                }
            } else {
                int remainingLit = countLitPoles();
                if (remainingLit == 0) {
                    stageClearTimer = 2.0;
                    showBanner(
                        "Cozy Cabin Reached!",
                        levelIndex + 1 < levels.size() ? "Your squad heads to the next glade..." : "All lights out — cozy victory!",
                        2.0
                    );
                    ctx.sound().playLevelClear();
                    Particle.spawnSparkles(particles, rng, tileMap.getGoalBounds().getCenterX(), tileMap.getGoalBounds().getCenterY(), Palette.TEXT_GOLD, 22);
                } else if (goalReminderCooldown <= 0) {
                    goalReminderCooldown = 2.4;
                    ctx.sound().playResist();
                    showBanner(
                        remainingLit + (remainingLit == 1 ? " Light Pole Still Lit!" : " Light Poles Still Lit!"),
                        "Douse all poles with Water [F as Frog] to finish!",
                        2.2
                    );
                }
            }
        }

        camera.follow(player.getCenterX(), player.getCenterY(), tileMap.getWidthPx(), tileMap.getHeightPx(), dt);
    }

    private void handleSwitchAlly() {
        List<Critter> allies = getActiveAllies();
        if (allies.isEmpty()) {
            ctx.sound().playResist();
            showBanner("No Tamed Allies Yet!", "Hit wild bots 3x with [D as Fox] to tame!", 1.8);
            return;
        }

        if (player.isMounted()) {
            Critter currentMount = player.getMountedAlly();
            if (allies.size() == 1) {
                ctx.sound().playResist();
                String sub = ctx.canUpgradeAllySlots()
                    ? "Unlock 2nd Ally Slot in [U] Upgrades to swap [W]!"
                    : "Tame a 2nd bot (max " + GameContext.MAX_ALLY_SLOTS_CAP + ") to swap with [W]!";
                showBanner("Only 1 Tamed Ally!", sub, 1.8);
                return;
            }
            int curIdx = allies.indexOf(currentMount);
            Critter next = allies.get((curIdx + 1) % allies.size());

            // Smoothly dismount previous ally nearby (so it cools off) & swap next ally underneath!
            Critter prev = player.dismount(false);
            if (prev != null) {
                double backX = Math.max(4, Math.min(tileMap.getWidthPx() - 18,
                    player.getCenterX() + (player.isFacingLeft() ? 14 : -26)));
                double backY = Math.max(18, Math.min(tileMap.getHeightPx() - 28, player.getY()));
                prev.teleportNear(backX, backY);
            }
            next.teleportNear(player.getCenterX() - next.getWidth() * 0.5, player.getY() + player.getHeight() - next.getHeight() + 2);
            player.mount(next);
            preferredAlly = next;

            ctx.sound().playMount();
            Particle.spawnSparkles(particles, rng, player.getCenterX(), player.getY() + player.getHeight(), Palette.TAME_PINK, 10);
            Particle.spawnSparkles(particles, rng, player.getCenterX(), player.getY() + player.getHeight(), Palette.SPARKLE_GOLD, 8);
            showBanner(
                "Switched Mount -> " + next.getVariant().displayName() + "!",
                "Ability: " + next.getVariant().mountTag() + " · Press [W] to cycle!",
                1.9
            );
            return;
        }

        // On foot: if standing beside an unsolved Pressure Plate, park a tamed ally right onto it!
        PuzzleSwitch nearbyPlate = findNearbyUnsolvedPlate();
        if (nearbyPlate != null) {
            Critter worker = null;
            for (Critter a : allies) {
                if (!a.isParkedOnPlate()) {
                    worker = a;
                    break;
                }
            }
            if (worker == null) {
                worker = allies.get(0);
            }
            worker.parkOnPlate(nearbyPlate.getCenterX(), nearbyPlate.getY());
            preferredAlly = worker;
            ctx.sound().playMount();
            Particle.spawnSparkles(particles, rng, nearbyPlate.getCenterX(), nearbyPlate.getY(), Palette.TAME_PINK, 12);
            Particle.spawnSparkles(particles, rng, nearbyPlate.getCenterX(), nearbyPlate.getY(), Palette.TEXT_GOLD, 8);
            showBanner(
                worker.getVariant().displayName() + " Holding Weight Plate!",
                "Now step on the other plate (or press [W] to recall)!",
                2.2
            );
            return;
        }

        // On foot: cycle preferred lead ally and call it neatly beside the hero!
        int curIdx = allies.indexOf(preferredAlly);
        Critter next = allies.get((curIdx + 1) % allies.size());
        preferredAlly = next;

        double callX = Math.max(4, Math.min(tileMap.getWidthPx() - 18,
            player.getCenterX() + (player.isFacingLeft() ? 14 : -26)));
        double callY = Math.max(18, Math.min(tileMap.getHeightPx() - 28,
            next.getVariant() == Critter.Variant.FLYER ? player.getY() - 10 : player.getY()));
        next.teleportNear(callX, callY);

        ctx.sound().playAcorn();
        Particle.spawnSparkles(particles, rng, next.getCenterX(), next.getCenterY(), Palette.TAME_PINK, 10);
        Particle.spawnSparkles(particles, rng, next.getCenterX(), next.getCenterY(), Palette.SPARKLE_GOLD, 6);
        showBanner(
            "Active Ally: " + next.getVariant().displayName() + " (" + next.getVariant().mountTag() + ")",
            allies.size() > 1 ? "Press [S] to Ride · [W] to switch · [E] to release!" : "Called to your side — [S] Ride · [E] Release!",
            1.9
        );
    }

    /**
     * Releases the currently mounted (or active/lead) tamed ally back into the map as a wild foe
     * with [E], immediately freeing its Ally Slot while letting you re-tame or battle it!
     */
    private void handleReleaseAlly() {
        List<Critter> allies = getActiveAllies();
        if (allies.isEmpty()) {
            ctx.sound().playResist();
            showBanner("No Tamed Allies to Release!", "Hit wild bots 3x with [D as Fox] to tame!", 1.8);
            return;
        }

        Critter target;
        boolean wasMounted = player.isMounted();
        if (wasMounted) {
            target = player.dismount(true);
        } else if (preferredAlly != null && preferredAlly.isActive() && preferredAlly.isTamed()) {
            target = preferredAlly;
        } else {
            target = allies.get(0);
        }

        if (target == null) {
            return;
        }
        boolean hopRight = wasMounted
            ? !player.isFacingLeft()
            : (target.getCenterX() >= player.getCenterX());
        target.releaseToWild(hopRight);

        double tx = target.getCenterX();
        double ty = target.getCenterY();
        List<Critter> remaining = getActiveAllies();
        preferredAlly = remaining.isEmpty() ? null : remaining.get(0);

        ctx.sound().playAcorn();
        Particle.spawnSparkles(particles, rng, tx, ty, Palette.TAME_PINK, 10);
        Particle.spawnLeaves(particles, rng, tx, ty, 8);
        showBanner(
            "Released " + target.getVariant().displayName() + " to Wild!",
            "Slot freed (" + remaining.size() + "/" + ctx.maxAllySlots() + ") — tame back [D] or defeat it!",
            2.2
        );
    }

    private PuzzleSwitch findNearbyUnsolvedPlate() {
        PuzzleSwitch best = null;
        double bestDist = 28.0;
        for (PuzzleSwitch sw : puzzleSwitches) {
            if (sw.getKind() != PuzzleSwitch.Kind.PRESSURE_PLATE || sw.isLockedSolved()) {
                continue;
            }
            double dist = Math.hypot(sw.getCenterX() - player.getCenterX(), sw.getCenterY() - player.getCenterY());
            if (dist <= bestDist) {
                bestDist = dist;
                best = sw;
            }
        }
        return best;
    }

    /**
     * AND-Gate evaluator: for every Iron-Bar Vault that has linked PuzzleSwitches,
     * opens the entire vault the moment ALL linked switches are active simultaneously!
     */
    private void evaluateSwitchVaults() {
        if (puzzleSwitches.isEmpty() || puzzleGates.isEmpty()) {
            return;
        }
        for (PuzzleGate gate : puzzleGates) {
            if (gate.isOpen()) {
                continue;
            }
            int group = gate.getVaultGroupId();
            int total = 0;
            int activeCount = 0;
            for (PuzzleSwitch sw : puzzleSwitches) {
                if (sw.getVaultGroupId() == group) {
                    total++;
                    if (sw.isActivated()) {
                        activeCount++;
                    }
                }
            }
            if (total > 0 && activeCount == total) {
                for (PuzzleGate linked : puzzleGates) {
                    if (linked.getVaultGroupId() == group) {
                        linked.slideOpen();
                        Particle.spawnSparkles(particles, rng, linked.getCenterX(), linked.getCenterY(), Palette.TEXT_GOLD, 16);
                    }
                }
                for (PuzzleSwitch sw : puzzleSwitches) {
                    if (sw.getVaultGroupId() == group) {
                        sw.lockSolved();
                        Particle.spawnSparkles(particles, rng, sw.getCenterX(), sw.getCenterY(), Palette.SPARKLE_GOLD, 12);
                    }
                }
                for (Critter ally : critters) {
                    if (ally.isParkedOnPlate()) {
                        ally.unpark();
                    }
                }
                ctx.sound().playSeesawCreak();
                ctx.sound().playPuzzleSolved();
                camera.triggerShake(2.2, 0.18);
                showBanner("All Mechanisms Active — Vault Open!", "Douse the uncovered Light Pole with Frog [F]!", 2.4);
            }
        }
    }

    /** Counts [active, total] switches sharing a vault group ID. */
    private int[] countGroupSwitches(int groupId) {
        int active = 0;
        int total = 0;
        for (PuzzleSwitch sw : puzzleSwitches) {
            if (sw.getVaultGroupId() == groupId) {
                total++;
                if (sw.isActivated()) {
                    active++;
                }
            }
        }
        return new int[]{active, total};
    }

    /**
     * Relocates any buried Vapor/Steam Machine linked to {@code groupId} to a random walkable spot
     * a little BEFORE or AHEAD of the chamber, then raises it out of the ground hidden in bushes!
     */
    private boolean emergeLinkedSteamBoilers(int groupId) {
        boolean anyEmerged = false;
        for (PuzzleSwitch sw : puzzleSwitches) {
            if (sw.getVaultGroupId() == groupId
                    && sw.getKind() == PuzzleSwitch.Kind.STEAM_BOILER
                    && sw.isSubmergedUnderground()) {
                int[] spot = pickRandomVaporSpawnLocation(groupId, sw);
                sw.relocateTo(spot[0], spot[1]);
                if (!sw.emergeFromGround()) {
                    continue;
                }
                anyEmerged = true;
                camera.triggerShake(2.2, 0.18);
                ctx.sound().playSlam();
                Particle.spawnDust(particles, rng, sw.getCenterX(), sw.getY() + sw.getHeight(), 12);
                Particle.spawnLeaves(particles, rng, sw.getCenterX(), sw.getCenterY(), 12);

                List<int[]> sprouted = tileMap.spawnBushesAround(sw.getTileCol(), sw.getTileRow());
                for (int[] cell : sprouted) {
                    double bx = cell[0] * TileMap.TILE_SIZE + 8.0;
                    double by = cell[1] * TileMap.TILE_SIZE + 8.0;
                    Particle.spawnLeaves(particles, rng, bx, by, 6);
                    Particle.spawnSparkles(particles, rng, bx, by, Palette.LEAF_EMERALD, 6);
                    java.awt.geom.Rectangle2D.Double tileRect = new java.awt.geom.Rectangle2D.Double(
                        cell[0] * TileMap.TILE_SIZE,
                        cell[1] * TileMap.TILE_SIZE,
                        TileMap.TILE_SIZE,
                        TileMap.TILE_SIZE
                    );
                    if (player.getBounds().intersects(tileRect)) {
                        player.liftOntoTopOfTile(cell[1] * TileMap.TILE_SIZE);
                    }
                }
            }
        }
        return anyEmerged;
    }

    /**
     * Picks a random reachable platform tile across a broad reach (up to 34 tiles BEFORE or AHEAD
     * of the chamber, across all elevations including mountain peaks and neighboring islands!).
     * Strongly prioritizes spawning on a DIFFERENT platform from the chamber's own floor so players
     * explore nearby islands, mountain ridges, or elevated ledges to find it!
     */
    private int[] pickRandomVaporSpawnLocation(int groupId, PuzzleSwitch boiler) {
        int vaultMinCol = boiler.getTileCol() + 1;
        int vaultMaxCol = vaultMinCol + 5;
        boolean foundGate = false;
        for (PuzzleGate gate : puzzleGates) {
            if (gate.getVaultGroupId() == groupId) {
                if (!foundGate) {
                    vaultMinCol = gate.getGateCol();
                    vaultMaxCol = gate.getGateCol();
                    foundGate = true;
                } else {
                    vaultMinCol = Math.min(vaultMinCol, gate.getGateCol());
                    vaultMaxCol = Math.max(vaultMaxCol, gate.getGateCol());
                }
            }
        }

        int baseRow = boiler.getTileRow();
        int minRow = 2;
        int maxRow = tileMap.getRows() - 2;

        List<int[]> otherBefore = new ArrayList<>();
        List<int[]> otherAhead = new ArrayList<>();
        List<int[]> sameBefore = new ArrayList<>();
        List<int[]> sameAhead = new ArrayList<>();

        collectVaporCandidates(otherBefore, sameBefore, vaultMinCol - 34, vaultMinCol - 4, minRow, maxRow, vaultMinCol, vaultMaxCol, baseRow, boiler);
        collectVaporCandidates(otherAhead, sameAhead, vaultMaxCol + 2, vaultMaxCol + 34, minRow, maxRow, vaultMinCol, vaultMaxCol, baseRow, boiler);

        // Prefer spawning on a DIFFERENT platform (another island, mountain peak, or elevated ledge), balanced 50/50 before vs ahead!
        if (!otherBefore.isEmpty() && !otherAhead.isEmpty()) {
            List<int[]> pool = rng.nextBoolean() ? otherBefore : otherAhead;
            return pool.get(rng.nextInt(pool.size()));
        }
        if (!otherBefore.isEmpty()) {
            return otherBefore.get(rng.nextInt(otherBefore.size()));
        }
        if (!otherAhead.isEmpty()) {
            return otherAhead.get(rng.nextInt(otherAhead.size()));
        }
        // Fallback: far spots on the chamber's own platform if no separate platform exists in range
        if (!sameBefore.isEmpty() && !sameAhead.isEmpty()) {
            List<int[]> pool = rng.nextBoolean() ? sameBefore : sameAhead;
            return pool.get(rng.nextInt(pool.size()));
        }
        if (!sameBefore.isEmpty()) {
            return sameBefore.get(rng.nextInt(sameBefore.size()));
        }
        if (!sameAhead.isEmpty()) {
            return sameAhead.get(rng.nextInt(sameAhead.size()));
        }
        return new int[]{boiler.getTileCol(), boiler.getTileRow()};
    }

    private void collectVaporCandidates(
        List<int[]> otherPlatformOut,
        List<int[]> samePlatformOut,
        int minCol,
        int maxCol,
        int minRow,
        int maxRow,
        int vaultMinCol,
        int vaultMaxCol,
        int baseRow,
        PuzzleSwitch self
    ) {
        int cStart = Math.max(1, minCol);
        int cEnd = Math.min(tileMap.getCols() - 2, maxCol);
        for (int c = cStart; c <= cEnd; c++) {
            for (int r = minRow; r <= maxRow; r++) {
                if (!isValidVaporSpawnCell(c, r, self)) {
                    continue;
                }
                if (isOnSamePlatformAsChamber(c, r, vaultMinCol, vaultMaxCol, baseRow)) {
                    samePlatformOut.add(new int[]{c, r});
                } else {
                    otherPlatformOut.add(new int[]{c, r});
                }
            }
        }
    }

    /**
     * Returns true iff tile (col, row) sits on the same uninterrupted flat ground platform as the chamber.
     * Any tile at a different elevation (mountain peak, elevated ledge, upper/lower tier) OR separated
     * by a water/void gap is considered a DIFFERENT platform!
     */
    private boolean isOnSamePlatformAsChamber(int col, int row, int vaultMinCol, int vaultMaxCol, int baseRow) {
        if (row != baseRow) {
            return false;
        }
        int floorRow = baseRow + 1;
        int start = (col < vaultMinCol) ? col : (vaultMaxCol + 1);
        int end = (col < vaultMinCol) ? (vaultMinCol - 1) : col;
        for (int c = start; c <= end; c++) {
            com.acornhop.world.TileType t = tileMap.getTile(c, floorRow);
            if (!t.isSolid()) {
                return false;
            }
        }
        return true;
    }

    private boolean isValidVaporSpawnCell(int col, int row, PuzzleSwitch self) {
        if (tileMap.getTile(col, row) != com.acornhop.world.TileType.AIR || tileMap.isSolidAt(col, row)) {
            return false;
        }
        if (tileMap.getTile(col, row - 1) != com.acornhop.world.TileType.AIR || tileMap.isSolidAt(col, row - 1)) {
            return false;
        }
        com.acornhop.world.TileType under = tileMap.getTile(col, row + 1);
        boolean solidGround = (under == com.acornhop.world.TileType.GRASS
            || under == com.acornhop.world.TileType.DIRT
            || under == com.acornhop.world.TileType.STONE
            || under == com.acornhop.world.TileType.OBSIDIAN);
        boolean wideMossyPlatform = (under == com.acornhop.world.TileType.MOSSY_LOG
            && tileMap.getTile(col - 1, row + 1) == com.acornhop.world.TileType.MOSSY_LOG
            && tileMap.getTile(col + 1, row + 1) == com.acornhop.world.TileType.MOSSY_LOG);
        if (!solidGround && !wideMossyPlatform) {
            return false;
        }
        // Avoid sealed shafts (iron walls/grates on both left and right)
        com.acornhop.world.TileType leftTile = tileMap.getTile(col - 1, row);
        com.acornhop.world.TileType rightTile = tileMap.getTile(col + 1, row);
        boolean leftIron = (leftTile == com.acornhop.world.TileType.IRON
            || leftTile == com.acornhop.world.TileType.VINED_IRON
            || leftTile == com.acornhop.world.TileType.IRON_GRATE);
        boolean rightIron = (rightTile == com.acornhop.world.TileType.IRON
            || rightTile == com.acornhop.world.TileType.VINED_IRON
            || rightTile == com.acornhop.world.TileType.IRON_GRATE);
        if (leftIron && rightIron) {
            return false;
        }
        // Never spawn inside or directly on the roof/doors of ANY Iron-Bar Vault
        if (isInsideAnyVault(col, row)) {
            return false;
        }
        // Keep clear of Goal Cabin (with 1-tile margin)
        java.awt.geom.Rectangle2D.Double goal = tileMap.getGoalBounds();
        java.awt.geom.Rectangle2D.Double cellArea = new java.awt.geom.Rectangle2D.Double(
            (col - 1) * TileMap.TILE_SIZE,
            (row - 1) * TileMap.TILE_SIZE,
            TileMap.TILE_SIZE * 3,
            TileMap.TILE_SIZE * 3
        );
        if (cellArea.intersects(goal)) {
            return false;
        }
        // Keep clear of spawn point
        int spawnCol = (int) Math.floor(respawnPoint.x / TileMap.TILE_SIZE);
        int spawnRow = (int) Math.floor(respawnPoint.y / TileMap.TILE_SIZE);
        if (Math.abs(col - spawnCol) <= 1 && Math.abs(row - spawnRow) <= 1) {
            return false;
        }
        // Keep clear of Light Poles, other PuzzleSwitches, Seesaws, and Rolling Boulders
        for (LightPole pole : lightPoles) {
            int pc = (int) Math.floor(pole.getCenterX() / TileMap.TILE_SIZE);
            int pr = (int) Math.floor(pole.getCenterY() / TileMap.TILE_SIZE);
            if (Math.abs(col - pc) <= 1 && Math.abs(row - pr) <= 1) {
                return false;
            }
        }
        for (PuzzleSwitch other : puzzleSwitches) {
            if (other == self) {
                continue;
            }
            if (Math.abs(col - other.getTileCol()) <= 1 && Math.abs(row - other.getTileRow()) <= 1) {
                return false;
            }
        }
        for (SeesawPlatform sp : seesaws) {
            int sc = (int) Math.floor(sp.getPivotX() / TileMap.TILE_SIZE);
            int sr = sp.getSupportRow();
            if (Math.abs(col - sc) <= 2 && Math.abs(row - sr) <= 2) {
                return false;
            }
        }
        for (RollingBoulder boulder : boulders) {
            int bc = (int) Math.floor(boulder.getCenterX() / TileMap.TILE_SIZE);
            int br = (int) Math.floor(boulder.getCenterY() / TileMap.TILE_SIZE);
            if (Math.abs(col - bc) <= 1 && Math.abs(row - br) <= 1) {
                return false;
            }
        }
        return true;
    }

    private boolean isInsideAnyVault(int col, int row) {
        if (puzzleGates.isEmpty()) {
            return false;
        }
        java.util.Set<Integer> groups = new java.util.HashSet<>();
        for (PuzzleGate g : puzzleGates) {
            groups.add(g.getVaultGroupId());
        }
        for (int gid : groups) {
            int minC = Integer.MAX_VALUE;
            int maxC = Integer.MIN_VALUE;
            int minR = Integer.MAX_VALUE;
            int maxR = Integer.MIN_VALUE;
            for (PuzzleGate g : puzzleGates) {
                if (g.getVaultGroupId() == gid) {
                    minC = Math.min(minC, g.getGateCol());
                    maxC = Math.max(maxC, g.getGateCol());
                    int topR = (int) Math.floor(g.getY() / TileMap.TILE_SIZE);
                    int botR = (int) Math.floor((g.getY() + g.getHeight() - 1) / TileMap.TILE_SIZE);
                    minR = Math.min(minR, topR - 2);
                    maxR = Math.max(maxR, botR + 1);
                }
            }
            if (col >= minC && col <= maxC && row >= minR && row <= maxR) {
                return true;
            }
        }
        return false;
    }

    /**
     * Freezes & floats any submerged Water Token ('$') located at or adjacent to a freshly
     * frozen water tile (forgiving targeting when shooting Frog Water toward a water pool!).
     */
    private void triggerSubmergedWaterTokensNear(int frozenCol, int frozenRow) {
        for (PuzzleSwitch sw : puzzleSwitches) {
            if (sw.getKind() != PuzzleSwitch.Kind.CRYO_CRYSTAL
                    || !sw.isSubmergedInWater()
                    || sw.isActivated()
                    || sw.isLockedSolved()) {
                continue;
            }
            if (Math.abs(sw.getTileCol() - frozenCol) <= 1 && Math.abs(sw.getTileRow() - frozenRow) <= 1) {
                tileMap.freezeWaterAt(sw.getTileCol(), sw.getTileRow());
                if (sw.floatUpOnIce()) {
                    double wx = sw.getTileCol() * TileMap.TILE_SIZE + 8.0;
                    double wy = (sw.getTileRow() - 1) * TileMap.TILE_SIZE + 8.0;
                    Particle.spawnSparkles(particles, rng, wx, wy, Palette.ICE_FROST, 16);
                    Particle.spawnSparkles(particles, rng, wx, wy, Palette.WATER_MINT, 12);
                    int[] counts = countGroupSwitches(sw.getVaultGroupId());
                    if (counts[0] < counts[1]) {
                        showBanner(
                            "Water Token Floated Up! (" + counts[0] + "/" + counts[1] + ")",
                            "Icy wind spun it — finish the other mechanisms!",
                            2.2
                        );
                    }
                    evaluateSwitchVaults();
                }
            }
        }
    }

    private void handleMountToggle() {
        if (player.isMounted()) {
            Critter released = player.dismount(true);
            if (released != null && released.getVariant() == Critter.Variant.HOPPER) {
                ctx.sound().playDoubleJump();
                Particle.spawnSparkles(particles, rng, released.getCenterX(), released.getCenterY(), Palette.TAME_PINK, 8);
                Particle.spawnSparkles(particles, rng, released.getCenterX(), released.getCenterY(), Palette.SPARKLE_GOLD, 6);
            } else {
                ctx.sound().playJump();
                if (released != null) {
                    Particle.spawnSparkles(particles, rng, released.getCenterX(), released.getCenterY(), Palette.TAME_PINK, 8);
                }
            }
            return;
        }
        Critter ally = findNearestMountableAlly();
        if (ally != null) {
            player.mount(ally);
            ctx.sound().playMount();
            Particle.spawnSparkles(particles, rng, ally.getCenterX(), ally.getCenterY(), Palette.TAME_PINK, 10);
            String abilityTip = switch (ally.getVariant()) {
                case HOPPER -> "Jump + DOWN: Ground Slam (any jump) · SPACE in air: 2x Jump!";
                case FLYER -> "Hold UP or SPACE to Fly · Passive: Glows in dark caves!";
                case WATER_STRIDER -> "Glide & skate safely right across the water!";
            };
            showBanner("Riding " + ally.getVariant().displayName() + "!", abilityTip, 2.0);
        }
    }

    private void resolveAllyBattles() {
        for (Critter ally : critters) {
            if (!ally.isActive() || !ally.isTamed() || ally.isMounted()) {
                continue;
            }

            // 1. Active ally attacks a wild foe — defeats the foe cleanly WITHOUT taking recoil damage!
            if (ally.canAttackWild()) {
                boolean fought = false;
                for (Critter foe : critters) {
                    if (foe == ally || !foe.isActive() || foe.isTamed() || foe.getTameProgress() > 0) {
                        continue;
                    }
                    if (ally.intersects(foe)) {
                        double foeCx = foe.getCenterX();
                        foe.setActive(false);
                        ally.onBattleVictory();
                        ctx.sound().playStomp();
                        camera.triggerShake(1.3, 0.10);
                        Particle.spawnSparkles(particles, rng, foeCx, foe.getCenterY(), Palette.TAME_PINK, 10);
                        Particle.spawnSparkles(particles, rng, foeCx, foe.getCenterY(), Palette.TEXT_GOLD, 6);
                        Particle.spawnLeaves(particles, rng, foeCx, foe.getCenterY(), 6);
                        maybeDropFromDefeatedFoe(foe.getX(), foe.getY());
                        fought = true;
                        break;
                    }
                }
                if (fought || !ally.isActive()) {
                    continue;
                }
            }

            // 2. Wild foe attacks an unmounted tamed ally (allies only take combat damage when a foe attacks us!)
            if (!ally.isDamageInvulnerable()) {
                for (Critter foe : critters) {
                    if (foe == ally || !foe.isActive() || foe.isTamed() || foe.isVineWrapped() || foe.isInReleaseGrace()) {
                        continue;
                    }
                    if (ally.intersects(foe)) {
                        Critter.AllyDamageResult dmg = ally.takeAllyCombatDamage(foe.getElement(), foe.getCenterX());
                        handleAllyDamageFeedback(ally, dmg, foe.getElement());
                        break;
                    }
                }
            }
        }
    }

    private void handleAllyDamageFeedback(Critter ally, Critter.AllyDamageResult dmg, ElementType attackElem) {
        if (!dmg.tookDamage()) {
            return;
        }
        Color spark = (attackElem != null) ? attackElem.particleColor() : Palette.TEXT_CORAL;
        Particle.spawnSparkles(particles, rng, ally.getCenterX(), ally.getCenterY(), spark, dmg.typeAdvantage() ? 12 : 7);
        if (dmg.defeated()) {
            ctx.sound().playHurt();
            camera.triggerShake(2.2, 0.16);
            Particle.spawnLeaves(particles, rng, ally.getCenterX(), ally.getCenterY(), 12);
            showBanner(
                ally.getVariant().displayName() + " Defeated in Battle!",
                "Feed damaged allies Acorns [Fox D] to heal +1 HP!",
                2.2
            );
        } else if (dmg.typeAdvantage()) {
            ctx.sound().playHurt();
            camera.triggerShake(1.6, 0.12);
            Particle.spawnSparkles(particles, rng, ally.getCenterX(), ally.getCenterY(), Palette.TEXT_CORAL, 8);
            showBanner(
                ally.getVariant().displayName() + " Type Weakness! (-1 HP)",
                "Ally HP: " + ally.formatAllyHp() + "/" + Critter.MAX_ALLY_HP + " · Feed Acorn [Fox D]!",
                1.9
            );
        }
    }

    private void updateBoss(double dt) {
        ClockworkQueen.TickEvents bev = boss.update(dt, tileMap, player, particles, rng);
        if (bev.roared()) {
            ctx.sound().playBossRoar();
            camera.triggerShake(1.9, 0.14);
        }
        if (bev.firedVolley()) {
            ctx.sound().playBossLaser();
        }
        if (bev.slammedFloor()) {
            ctx.sound().playSlam();
            camera.triggerShake(3.1, 0.22);
        }
        if (bev.shiftedPhase()) {
            ctx.sound().playBossRoar();
            camera.triggerShake(2.4, 0.18);
            Particle.spawnSparkles(particles, rng, boss.getCenterX(), boss.getCenterY(), boss.getShieldElement().particleColor(), 18);
            showBanner(
                "Shield Shifted -> " + boss.getShieldElement().displayName().toUpperCase() + "!",
                boss.getCounterHint(),
                2.8
            );
        }
        if (bev.summonedMinion() != null && countActiveWildCritters() < 2) {
            Critter minion = bev.summonedMinion();
            critters.add(minion);
            Particle.spawnSparkles(particles, rng, minion.getCenterX(), minion.getCenterY(), Palette.TAME_VIOLET, 10);
        }
        if (bev.defeatedNow()) {
            onBossDefeated();
        }

        if (boss.isDefeated()) {
            return;
        }

        // 1. Boss plasma bolts & floor shockwaves vs Player & unmounted tamed allies
        for (ClockworkQueen.BossBolt bolt : boss.getBolts()) {
            if (!bolt.isActive()) {
                continue;
            }
            if (!player.isInvulnerable() && player.intersects(bolt)) {
                bolt.setActive(false);
                if (player.takeCozyBump(bolt.getCenterX())) {
                    ctx.sound().playHurt();
                    camera.triggerShake(2.4, 0.16);
                    Particle.spawnSparkles(particles, rng, player.getCenterX(), player.getCenterY(), bolt.getElement().particleColor(), 10);
                    if (player.getHearts() <= 0) {
                        handleHeroLastHeartDefeat();
                    }
                }
                continue;
            }
            for (Critter ally : critters) {
                if (ally.isActive() && ally.isTamed() && !ally.isMounted() && !ally.isDamageInvulnerable() && ally.intersects(bolt)) {
                    bolt.setActive(false);
                    Critter.AllyDamageResult dmg = ally.takeAllyCombatDamage(bolt.getElement(), bolt.getCenterX());
                    handleAllyDamageFeedback(ally, dmg, bolt.getElement());
                    break;
                }
            }
        }

        // 2. Player vs Clockwork Queen body (Stomp / Ground Slam when stunned, or contact bump!)
        if (player.getBounds().intersects(boss.getHurtbox())) {
            boolean isFallingOntoBoss = player.getVy() > 15.0
                && (player.getY() + player.getHeight() - player.getVy() * dt) <= (boss.getY() + boss.getHeight() * 0.55);
            if (isFallingOntoBoss) {
                boolean wasSlam = player.isGroundSlamming();
                ClockworkQueen.HitResult res = boss.takeHeroStomp(wasSlam);
                player.bounceOffCritter();
                handleBossHitResult(res, wasSlam ? Palette.TEXT_GOLD : Palette.SPARKLE_GOLD);
            } else if (boss.canHurtPlayer() && !player.isInvulnerable()) {
                if (player.takeCozyBump(boss.getCenterX())) {
                    ctx.sound().playHurt();
                    camera.triggerShake(2.6, 0.18);
                    Particle.spawnSparkles(particles, rng, player.getCenterX(), player.getCenterY(), boss.getShieldElement().particleColor(), 10);
                    if (player.getHearts() <= 0) {
                        handleHeroLastHeartDefeat();
                    }
                }
            }
        }

        // 3. Unmounted tamed allies chip in when the Clockwork Queen is STUNNED!
        if (boss.isStunned() && allyBossCooldown <= 0) {
            for (Critter ally : critters) {
                if (ally.isActive() && ally.isTamed() && !ally.isMounted() && ally.getBounds().intersects(boss.getHurtbox())) {
                    allyBossCooldown = 1.25;
                    ClockworkQueen.HitResult res = boss.takeElementalHit(ally.getElement());
                    Particle.spawnSparkles(particles, rng, boss.getCenterX(), boss.getCenterY(), Palette.TAME_PINK, 10);
                    handleBossHitResult(res, Palette.TAME_PINK);
                    break;
                }
            }
        }
    }

    private void handleBossHitResult(ClockworkQueen.HitResult res, Color hitColor) {
        switch (res.outcome()) {
            case SHIELD_RESISTED -> {
                ctx.sound().playResist();
                Particle.spawnSparkles(particles, rng, boss.getCenterX(), boss.getCenterY(), Palette.STEAM, 10);
                if (bossHintCooldown <= 0) {
                    bossHintCooldown = 2.6;
                    showBanner(
                        res.shieldElement().displayName() + " Shield Resisted!",
                        boss.getCounterHint(),
                        2.3
                    );
                }
            }
            case SHIELD_DAMAGED -> {
                ctx.sound().playSuperEffective();
                camera.triggerShake(2.0, 0.14);
                Particle.spawnSparkles(particles, rng, boss.getCenterX(), boss.getCenterY(), hitColor, 14);
                Particle.spawnSparkles(particles, rng, boss.getCenterX(), boss.getCenterY(), Palette.SPARKLE_GOLD, 8);
            }
            case SHIELD_SHATTERED -> {
                ctx.sound().playBossShieldBreak();
                camera.triggerShake(3.0, 0.22);
                Particle.spawnSparkles(particles, rng, boss.getCenterX(), boss.getCenterY(), res.shieldElement().particleColor(), 20);
                Particle.spawnSparkles(particles, rng, boss.getCenterX(), boss.getCenterY(), Palette.TEXT_GOLD, 16);
                showBanner(
                    res.shieldElement().displayName() + " Shield Shattered!",
                    "Queen Stunned! Blast her, Stomp, or Beetle-Bot Slam!",
                    2.2
                );
            }
            case DIRECT_HIT -> {
                ctx.sound().playSuperEffective();
                camera.triggerShake(2.2, 0.14);
                Particle.spawnSparkles(particles, rng, boss.getCenterX(), boss.getCenterY(), hitColor, 14);
                Particle.spawnSparkles(particles, rng, boss.getCenterX(), boss.getCenterY(), Palette.TEXT_GOLD, 8);
            }
            case PHASE_SHIFT_TRIGGERED -> {
                ctx.sound().playShatter();
                camera.triggerShake(3.2, 0.22);
                Particle.spawnSparkles(particles, rng, boss.getCenterX(), boss.getCenterY(), Palette.TEXT_GOLD, 18);
                Particle.spawnSparkles(particles, rng, boss.getCenterX(), boss.getCenterY(), boss.getShieldElement().particleColor(), 16);
                showBanner(
                    "Queen Adapts! New " + boss.getShieldElement().displayName().toUpperCase() + " Shield!",
                    boss.getCounterHint(),
                    2.6
                );
            }
            case DEFEATED -> {
                onBossDefeated();
            }
            case IGNORED -> {}
        }
    }

    private void onBossDefeated() {
        if (bossDefeatHandled) {
            return;
        }
        bossDefeatHandled = true;
        ctx.sound().playBossDefeat();
        camera.triggerShake(4.2, 0.36);
        Particle.spawnSparkles(particles, rng, boss.getCenterX(), boss.getCenterY(), Palette.TEXT_GOLD, 28);
        Particle.spawnSparkles(particles, rng, boss.getCenterX(), boss.getCenterY(), Palette.TAME_PINK, 20);
        Particle.spawnSparkles(particles, rng, boss.getCenterX(), boss.getCenterY(), Palette.LEAF_EMERALD, 16);
        Particle.spawnSparkles(particles, rng, boss.getCenterX(), boss.getCenterY(), Palette.WATER_SPLASH, 16);

        // Clear any remaining wild minions and slam open the Victory Iron-Bar Gate!
        for (Critter c : critters) {
            if (c.isActive() && !c.isTamed()) {
                c.setActive(false);
                Particle.spawnLeaves(particles, rng, c.getCenterX(), c.getCenterY(), 6);
            }
        }
        for (PuzzleGate gate : puzzleGates) {
            if (gate.slideOpen()) {
                ctx.sound().playSeesawCreak();
                Particle.spawnSparkles(particles, rng, gate.getCenterX(), gate.getCenterY(), Palette.TEXT_GOLD, 18);
            }
        }
        showBanner(
            "Clockwork Queen Defeated!",
            "Iron Gate slid open — enter the Cozy Cabin!",
            3.2
        );
    }

    /**
     * When any wild foe is defeated:
     *   - 2% chance to drop a half-size Shimmery Silver-Orb (+1 Life)
     *   - 8% chance to drop a Red Healing Heart (+1 Health)
     *   (10% total drop chance; Silver-Orbs ONLY appear as rare foe drops!)
     */
    private void maybeDropFromDefeatedFoe(double x, double y) {
        double roll = rng.nextDouble();
        if (roll >= 0.10) {
            return;
        }
        double dropX = Math.max(4, Math.min(tileMap.getWidthPx() - 18, x));
        double dropY = Math.max(18, Math.min(tileMap.getHeightPx() - 28, y));
        if (roll < 0.02) {
            collectibles.add(new Collectible(dropX + 3, dropY + 2, Collectible.Type.EXTRA_LIFE));
            Particle.spawnSparkles(particles, rng, dropX + 7, dropY + 6, new Color(0xE4F1F8), 10);
        } else {
            collectibles.add(new Collectible(dropX, dropY - 2, Collectible.Type.HEART_HEAL));
            Particle.spawnSparkles(particles, rng, dropX + 7, dropY + 5, Palette.TEXT_CORAL, 8);
        }
    }

    private void clearAttackCharges() {
        chargingPrimary = false;
        primaryHoldTimer = 0;
        primaryFiredStraight = false;
        chargingVine = false;
        vineHoldTimer = 0;
        vineFiredStraight = false;
        activeStriderTrail = null;
        striderHoldTimer = 0;
    }

    private void handleHeroSpecialAttacks(double dt, InputState input) {
        boolean facingLeft = player.isFacingLeft();
        int aimY = input.isUpHeld() ? -1 : (input.isDownHeld() ? 1 : 0);
        lastAimY = aimY;
        double spawnX;
        double spawnY;
        if (aimY < 0) {
            spawnX = player.getCenterX() - 4;
            spawnY = player.getY() - (player.isMounted() ? 14 : 8);
        } else if (aimY > 0) {
            spawnX = player.getCenterX() - 4;
            spawnY = player.getY() + player.getHeight() + 1;
        } else {
            spawnX = facingLeft ? player.getX() - 7 : player.getX() + player.getWidth() + 1;
            spawnY = player.getCenterY() - (player.isMounted() ? 8 : 4);
        }
        boolean isFox = ctx.heroKind() == SpriteBank.HeroKind.FOX;

        // 0. Strider-Bot Elemental Surface Trail:
        //    Hold [F] (Fox Fire / Frog Water) or [D] (Frog Grass) while moving on a Strider-Bot
        //    to continuously terraform the surfaces you skate over!
        boolean ridingStrider = player.getMountVariant() == Critter.Variant.WATER_STRIDER;
        boolean movingOnSurface = Math.abs(player.getVx()) > 10.0 && (player.isOnGround() || player.isOnWaterSurface());
        ElementType heldStriderElem = null;
        if (ridingStrider && movingOnSurface) {
            if (input.isFireHeld()) {
                heldStriderElem = isFox ? ElementType.FIRE : ElementType.WATER;
            } else if (!isFox && input.isTameHeld()) {
                heldStriderElem = ElementType.GRASS;
            }
        }
        if (heldStriderElem != null) {
            striderHoldTimer += dt;
            if (striderHoldTimer >= STRIDER_TRAIL_HOLD_THRESHOLD) {
                activeStriderTrail = heldStriderElem;
                chargingPrimary = false;
                primaryFiredStraight = true;
                chargingVine = false;
                vineFiredStraight = true;
                updateStriderElementalTrail(dt, heldStriderElem);
                return;
            }
        } else {
            if (activeStriderTrail != null) {
                // Released trail cleanly — cancel any stray release-arc shot
                clearAttackCharges();
                return;
            }
            striderHoldTimer = 0;
        }

        // 1. Primary elemental slot ([F] / [J]): Fox Fireball OR Frog Water Shot
        //    Hold Up = Up, Hold Down = Down, Horizontal Tap = Short Arc, Hold = Straight!
        if (input.isFireJustPressed() && fireCooldown <= 0) {
            chargingPrimary = true;
            primaryHoldTimer = 0;
            primaryFiredStraight = false;
        }
        if (chargingPrimary) {
            if (input.isFireHeld()) {
                primaryHoldTimer += dt;
                if (primaryHoldTimer >= HOLD_STRAIGHT_THRESHOLD && !primaryFiredStraight) {
                    firePrimaryElemental(isFox, spawnX, spawnY, facingLeft, aimY, true);
                    primaryFiredStraight = true;
                    chargingPrimary = false;
                }
            } else {
                if (!primaryFiredStraight && fireCooldown <= 0) {
                    firePrimaryElemental(isFox, spawnX, spawnY, facingLeft, aimY, false);
                }
                chargingPrimary = false;
                primaryHoldTimer = 0;
            }
        }

        // 2. Secondary slot ([D] / [K]):
        //    Fox  = Feed an Acorn to a nearby damaged/exhausted ally (Pip-only ability!), otherwise Taming Orb!
        //    Frog = Always Grass Vine Shot (Up/Down/Arc/Straight)!
        if (isFox) {
            chargingVine = false;
            vineHoldTimer = 0;
            if (input.isTameJustPressed() && tameCooldown <= 0) {
                if (!player.isMounted() && aimY == 0 && totalAcorns > 0) {
                    Critter feedTarget = findNearestFeedableAlly();
                    if (feedTarget != null) {
                        totalAcorns--;
                        acornTreats.add(new AcornTreat(player.getCenterX() - 3.5, player.getCenterY() - 5.0, feedTarget));
                        tameCooldown = 0.34;
                        player.triggerCastJuice();
                        ctx.sound().playAcornToss();
                        Particle.spawnSparkles(particles, rng, player.getCenterX(), player.getCenterY() - 2, Palette.SPARKLE_GOLD, 6);
                        return;
                    }
                }
                projectiles.add(Projectile.createTamingOrb(spawnX, spawnY, facingLeft, aimY));
                tameCooldown = TAME_COOLDOWN;
                player.triggerCastJuice();
                ctx.sound().playTameShot();
                Particle.spawnSparkles(particles, rng, spawnX + 4, spawnY + 4, Palette.TAME_VIOLET, 8);
            }
        } else {
            if (input.isTameJustPressed() && tameCooldown <= 0) {
                chargingVine = true;
                vineHoldTimer = 0;
                vineFiredStraight = false;
            }
            if (chargingVine) {
                if (input.isTameHeld()) {
                    vineHoldTimer += dt;
                    if (vineHoldTimer >= HOLD_STRAIGHT_THRESHOLD && !vineFiredStraight) {
                        fireVineShot(spawnX, spawnY, facingLeft, aimY, true);
                        vineFiredStraight = true;
                        chargingVine = false;
                    }
                } else {
                    if (!vineFiredStraight && tameCooldown <= 0) {
                        fireVineShot(spawnX, spawnY, facingLeft, aimY, false);
                    }
                    chargingVine = false;
                    vineHoldTimer = 0;
                }
            }
        }
    }

    private void firePrimaryElemental(boolean isFox, double spawnX, double spawnY, boolean facingLeft, int aimY, boolean straight) {
        if (isFox) {
            projectiles.add(Projectile.createFireball(spawnX, spawnY, facingLeft, aimY, straight));
            ctx.sound().playFireball();
            Particle.spawnSparkles(particles, rng, spawnX + 4, spawnY + 4, Palette.FIRE_ORANGE, straight ? 10 : 6);
        } else {
            projectiles.add(Projectile.createWaterShot(spawnX, spawnY, facingLeft, aimY, straight));
            ctx.sound().playWaterShot();
            Particle.spawnSparkles(particles, rng, spawnX + 4, spawnY + 4, Palette.WATER_SPLASH, straight ? 10 : 6);
        }
        fireCooldown = FIRE_COOLDOWN;
        player.triggerCastJuice();
    }

    private void fireVineShot(double spawnX, double spawnY, boolean facingLeft, int aimY, boolean straight) {
        projectiles.add(Projectile.createVineShot(spawnX, spawnY, facingLeft, aimY, straight));
        tameCooldown = TAME_COOLDOWN;
        player.triggerCastJuice();
        ctx.sound().playVineShot();
        Particle.spawnSparkles(particles, rng, spawnX + 4, spawnY + 4, Palette.LEAF_EMERALD, straight ? 10 : 6);
    }

    private void updateStriderElementalTrail(double dt, ElementType element) {
        striderTrailSparkTimer += dt;
        if (striderTrailSparkTimer >= 0.045) {
            striderTrailSparkTimer = 0;
            Color sparkColor = element.particleColor();
            particles.add(new Particle(
                player.getCenterX() + (rng.nextDouble() - 0.5) * 10,
                player.getY() + player.getHeight() - 1,
                -player.getVx() * 0.25 + (rng.nextDouble() - 0.5) * 20,
                -22 - rng.nextDouble() * 18,
                65,
                0.26,
                2,
                rng.nextBoolean() ? sparkColor : Palette.SPARKLE_GOLD
            ));
        }

        int moveDir = player.getVx() >= 0 ? 1 : -1;
        int footCol = (int) Math.floor(player.getCenterX() / TileMap.TILE_SIZE);
        int surfaceRow = (int) Math.floor((player.getY() + player.getHeight() + 2) / TileMap.TILE_SIZE);

        if (element == ElementType.FIRE) {
            // Melt Ice directly under & behind the Strider-Bot (Strider Fire Trail always melts Ice -> Water!)
            // and burn Bushes / shatter Vined blocks 1 tile behind so you never drop into a pit!
            int behindCol = footCol - moveDir;
            if (tileMap.getTile(footCol, surfaceRow) == com.acornhop.world.TileType.ICE) {
                triggerStriderCell(footCol, surfaceRow, element);
            }
            triggerStriderCell(behindCol, surfaceRow, element);
            triggerStriderCell(behindCol, surfaceRow - 1, element);
        } else if (element == ElementType.WATER) {
            // Freeze Water -> Ice and solidify Magma -> Obsidian directly under & 1 tile AHEAD!
            if (triggerStriderCell(footCol, surfaceRow, element)) {
                player.snapFeetToSurface(surfaceRow * TileMap.TILE_SIZE);
            }
            triggerStriderCell(footCol + moveDir, surfaceRow, element);
        } else if (element == ElementType.GRASS) {
            // Wrap Stone / Obsidian blocks in Vines beneath & ahead of the Strider-Bot!
            triggerStriderCell(footCol, surfaceRow, element);
            triggerStriderCell(footCol + moveDir, surfaceRow, element);
            triggerStriderCell(footCol, surfaceRow - 1, element);
            triggerStriderCell(footCol + moveDir, surfaceRow - 1, element);
        }
    }

    private boolean triggerStriderCell(int col, int row, ElementType element) {
        TileMap.ReactionOutcome out = tileMap.applyStriderTrail(col, row, element);
        if (out.reaction() == TileMap.Reaction.NONE) {
            return false;
        }
        double wx = out.col() * TileMap.TILE_SIZE + 8.0;
        double wy = out.row() * TileMap.TILE_SIZE + 8.0;
        handleSceneryReaction(new Projectile.TileReaction(out.reaction(), wx, wy));
        return true;
    }

    private void updateProjectiles(double dt) {
        Iterator<Projectile> it = projectiles.iterator();
        while (it.hasNext()) {
            Projectile proj = it.next();
            Projectile.TileReaction tileReaction = proj.update(dt, tileMap, particles, rng);

            if (tileReaction.reaction() != TileMap.Reaction.NONE) {
                handleSceneryReaction(tileReaction);
            }

            // Elemental interaction with uncovered Light Poles: Water turns OFF (+ saves checkpoint!), Fire turns ON!
            // Hidden poles MUST have their covering Bush, Ice Block, or Stone Brick destroyed first!
            if (proj.isActive() && (proj.getKind() == Projectile.Kind.WATER_SHOT || proj.getKind() == Projectile.Kind.FIREBALL)) {
                for (LightPole pole : lightPoles) {
                    if (pole.isHiddenBehindBlock(tileMap) || !proj.intersects(pole)) {
                        continue;
                    }
                    if (proj.getKind() == Projectile.Kind.WATER_SHOT && pole.turnOff()) {
                        proj.consumeHit();
                        saveRespawnAtPole(pole);
                        int remaining = countLitPoles();
                        Particle.spawnSparkles(particles, rng, pole.getCenterX(), pole.getY() + 4, Palette.STEAM, 14);
                        Particle.spawnSparkles(particles, rng, pole.getCenterX(), pole.getY() + 4, Palette.WATER_SPLASH, 8);
                        if (remaining == 0) {
                            ctx.sound().playCheckpoint();
                            showBanner("All Light Poles Out!", "Checkpoint saved — head to the Cozy Cabin!", 2.8);
                        } else {
                            ctx.sound().playSteam();
                            showBanner("Light Pole Out! (" + remaining + " left)", "Checkpoint saved & fewer bugs will spawn!", 1.8);
                        }
                        break;
                    } else if (proj.getKind() == Projectile.Kind.FIREBALL && pole.turnOn()) {
                        proj.consumeHit();
                        ctx.sound().playFireball();
                        Particle.spawnSparkles(particles, rng, pole.getCenterX(), pole.getY() + 4, Palette.FIRE_ORANGE, 12);
                        Particle.spawnSparkles(particles, rng, pole.getCenterX(), pole.getY() + 4, Palette.TEXT_GOLD, 8);
                        showBanner(
                            "Light Pole Re-Lit!",
                            "A wild " + pole.getSpawnVariant().displayName() + " will spawn soon!",
                            2.0
                        );
                        break;
                    }
                }
            }

            // Elemental mechanisms (Sunflower '^' on Gate corner, bush-hidden Vapor Machine '@', Water Token '$')
            if (proj.isActive() && proj.getElement() != null && !puzzleSwitches.isEmpty()) {
                for (PuzzleSwitch sw : puzzleSwitches) {
                    if (sw.getKind() == PuzzleSwitch.Kind.PRESSURE_PLATE
                            || sw.isSubmergedUnderground()
                            || sw.isHiddenBehindBush(tileMap)
                            || !proj.intersects(sw)) {
                        continue;
                    }
                    proj.consumeHit();
                    if (sw.isLockedSolved() || (sw.isActivated() && sw.getKind() != PuzzleSwitch.Kind.STEAM_BOILER)) {
                        break;
                    }
                    boolean newly = sw.tryActivateByElement(proj.getElement());
                    if (sw.getKind() == PuzzleSwitch.Kind.STEAM_BOILER && sw.isWaterFilled()) {
                        ctx.sound().playWaterSplash();
                        Particle.spawnSparkles(particles, rng, sw.getCenterX(), sw.getCenterY(), Palette.WATER_SPLASH, 14);
                        if (newly) {
                            showBanner("Vapor Tank Filled!", "Now boil it with Fox Fire [F] to make Vapor!", 2.2);
                        }
                    } else if (sw.isActivated() && proj.getElement() == sw.getKind().requiredElement()) {
                        if (sw.getKind() == PuzzleSwitch.Kind.SPROUT_PEDESTAL) {
                            ctx.sound().playVineWrap();
                            Particle.spawnSparkles(particles, rng, sw.getCenterX(), sw.getCenterY(), Palette.TEXT_GOLD, 16);
                            Particle.spawnLeaves(particles, rng, sw.getCenterX(), sw.getCenterY(), 12);
                            if (newly) {
                                int[] counts = countGroupSwitches(sw.getVaultGroupId());
                                if (counts[0] < counts[1]) {
                                    showBanner(
                                        "Sunflower Bloomed! (" + counts[0] + "/" + counts[1] + ")",
                                        "Vines spreading across the chamber roof!",
                                        2.2
                                    );
                                }
                                evaluateSwitchVaults();
                            }
                        } else if (sw.getKind() == PuzzleSwitch.Kind.STEAM_BOILER) {
                            ctx.sound().playSteam();
                            ctx.sound().playFireball();
                            Particle.spawnSparkles(particles, rng, sw.getCenterX(), sw.getCenterY(), Palette.STEAM, 18);
                            Particle.spawnSparkles(particles, rng, sw.getCenterX(), sw.getCenterY(), Palette.FIRE_GOLD, 12);
                            if (newly) {
                                int[] counts = countGroupSwitches(sw.getVaultGroupId());
                                if (counts[0] < counts[1]) {
                                    showBanner(
                                        "Vapor Machine Boiling! (" + counts[0] + "/" + counts[1] + ")",
                                        "Complete the other mechanisms to open the gate!",
                                        2.2
                                    );
                                }
                                evaluateSwitchVaults();
                            }
                        } else if (sw.getKind() == PuzzleSwitch.Kind.CRYO_CRYSTAL) {
                            if (sw.isSubmergedInWater()) {
                                tileMap.freezeWaterAt(sw.getTileCol(), sw.getTileRow());
                            }
                            ctx.sound().playFreeze();
                            Particle.spawnSparkles(particles, rng, sw.getCenterX(), sw.getCenterY(), Palette.ICE_FROST, 16);
                            Particle.spawnSparkles(particles, rng, sw.getCenterX(), sw.getCenterY(), Palette.WATER_MINT, 12);
                            if (newly) {
                                int[] counts = countGroupSwitches(sw.getVaultGroupId());
                                if (counts[0] < counts[1]) {
                                    showBanner(
                                        "Water Token Floated Up! (" + counts[0] + "/" + counts[1] + ")",
                                        "Icy wind spun it — finish the other mechanisms!",
                                        2.2
                                    );
                                }
                                evaluateSwitchVaults();
                            }
                        } else {
                            ctx.sound().playFireball();
                            Particle.spawnSparkles(particles, rng, sw.getCenterX(), sw.getCenterY(), proj.getElement().particleColor(), 14);
                            if (newly) {
                                evaluateSwitchVaults();
                            }
                        }
                    } else {
                        ctx.sound().playResist();
                        Particle.spawnSparkles(particles, rng, sw.getCenterX(), sw.getCenterY(), Palette.STEAM, 8);
                        showBanner(sw.getKind().displayName(), sw.getKind().hint(), 1.9);
                    }
                    break;
                }
            }

            if (proj.isActive() && boss != null && !boss.isDefeated()) {
                // Elemental counter-clash: strong Hero projectile destroys matching Boss bolts!
                if (proj.getElement() != null) {
                    for (ClockworkQueen.BossBolt bolt : boss.getBolts()) {
                        if (bolt.isActive() && proj.intersects(bolt) && proj.getElement().isStrongAgainst(bolt.getElement())) {
                            bolt.setActive(false);
                            proj.consumeHit();
                            ctx.sound().playSuperEffective();
                            Particle.spawnSparkles(particles, rng, bolt.getCenterX(), bolt.getCenterY(), proj.getElement().particleColor(), 10);
                            Particle.spawnSparkles(particles, rng, bolt.getCenterX(), bolt.getCenterY(), Palette.SPARKLE_GOLD, 6);
                            break;
                        }
                    }
                }
                // Direct Hero projectile vs Clockwork Queen
                if (proj.isActive() && proj.getBounds().intersects(boss.getHurtbox())) {
                    proj.consumeHit();
                    if (proj.getKind() == Projectile.Kind.TAMING_ORB) {
                        ctx.sound().playResist();
                        Particle.spawnSparkles(particles, rng, boss.getCenterX(), boss.getCenterY(), Palette.TAME_VIOLET, 10);
                        if (bossHintCooldown <= 0) {
                            bossHintCooldown = 2.4;
                            showBanner("Too Royal to Tame!", boss.getCounterHint(), 2.0);
                        }
                    } else {
                        ClockworkQueen.HitResult res = boss.takeElementalHit(proj.getElement());
                        handleBossHitResult(res, proj.getElement().particleColor());
                    }
                }
            }

            if (proj.isActive()) {
                for (Critter beetle : critters) {
                    if (!beetle.isActive() || beetle.isTamed()) {
                        continue;
                    }
                    if (proj.intersects(beetle)) {
                        proj.consumeHit();
                        switch (proj.getKind()) {
                            case FIREBALL, WATER_SHOT -> {
                                Critter.HitOutcome outcome = beetle.takeElementalHit(proj.getElement());
                                Color mainColor = proj.getElement().particleColor();
                                switch (outcome) {
                                    case SUPER_EFFECTIVE_KO -> {
                                        ctx.sound().playSuperEffective();
                                        camera.triggerShake(2.0, 0.14);
                                        Particle.spawnSparkles(particles, rng, beetle.getCenterX(), beetle.getCenterY(), mainColor, 16);
                                        Particle.spawnSparkles(particles, rng, beetle.getCenterX(), beetle.getCenterY(), Palette.SPARKLE_GOLD, 10);
                                        Particle.spawnLeaves(particles, rng, beetle.getCenterX(), beetle.getCenterY(), 6);
                                        maybeDropFromDefeatedFoe(beetle.getX(), beetle.getY());
                                    }
                                    case DEFEATED -> {
                                        if (proj.getKind() == Projectile.Kind.WATER_SHOT) ctx.sound().playWaterSplash();
                                        else ctx.sound().playStomp();
                                        camera.triggerShake(1.4, 0.10);
                                        Particle.spawnSparkles(particles, rng, beetle.getCenterX(), beetle.getCenterY(), mainColor, 12);
                                        Particle.spawnLeaves(particles, rng, beetle.getCenterX(), beetle.getCenterY(), 5);
                                        maybeDropFromDefeatedFoe(beetle.getX(), beetle.getY());
                                    }
                                    case DAMAGED -> {
                                        ctx.sound().playStomp();
                                        Particle.spawnSparkles(particles, rng, beetle.getCenterX(), beetle.getCenterY(), mainColor, 8);
                                    }
                                    case RESISTED -> {
                                        ctx.sound().playResist();
                                        Particle.spawnSparkles(particles, rng, beetle.getCenterX(), beetle.getCenterY(), Palette.STEAM, 8);
                                    }
                                }
                            }
                            case VINE_SHOT -> {
                                boolean defeated = beetle.applyElementalVineWrap();
                                if (defeated) {
                                    ctx.sound().playSuperEffective();
                                    camera.triggerShake(1.7, 0.12);
                                    Particle.spawnSparkles(particles, rng, beetle.getCenterX(), beetle.getCenterY(), Palette.LEAF_EMERALD, 16);
                                    Particle.spawnSparkles(particles, rng, beetle.getCenterX(), beetle.getCenterY(), Palette.SPARKLE_GOLD, 8);
                                    maybeDropFromDefeatedFoe(beetle.getX(), beetle.getY());
                                } else {
                                    ctx.sound().playVineWrap();
                                    Particle.spawnSparkles(particles, rng, beetle.getCenterX(), beetle.getCenterY(), Palette.LEAF_EMERALD, 12);
                                    Particle.spawnLeaves(particles, rng, beetle.getCenterX(), beetle.getCenterY(), 6);
                                }
                            }
                            case TAMING_ORB -> {
                                int maxSlots = ctx.maxAllySlots();
                                int activeAllies = getActiveAllies().size();
                                boolean hasSlot = activeAllies < maxSlots;
                                boolean nowTamed = beetle.applyTamePulse(proj.getPower(), hasSlot);

                                if (nowTamed) {
                                    tamedFriends++;
                                    ctx.sound().playTamed();
                                    Particle.spawnSparkles(particles, rng, beetle.getCenterX(), beetle.getCenterY(), Palette.TAME_PINK, 14);
                                    Particle.spawnSparkles(particles, rng, beetle.getCenterX(), beetle.getCenterY(), Palette.TAME_VIOLET, 8);
                                    showBanner(
                                        beetle.getVariant().displayName() + " Joined You!",
                                        "Press [S] to Ride (" + beetle.getVariant().mountTag() + ")! Slots: " + (activeAllies + 1) + "/" + maxSlots,
                                        2.4
                                    );
                                } else if (!hasSlot) {
                                    ctx.sound().playCrystal();
                                    Particle.spawnSparkles(particles, rng, beetle.getCenterX(), beetle.getCenterY(), Palette.TAME_VIOLET, 8);
                                    String sub = maxSlots < GameContext.MAX_ALLY_SLOTS_CAP
                                        ? "Press [E] to release ally or [U] for 2nd slot!"
                                        : "Max " + GameContext.MAX_ALLY_SLOTS_CAP + " allies! Press [E] to release one!";
                                    showBanner("Ally Slots Full (" + activeAllies + "/" + maxSlots + ")", sub, 1.9);
                                } else {
                                    ctx.sound().playCrystal();
                                    Particle.spawnSparkles(particles, rng, beetle.getCenterX(), beetle.getCenterY(), Palette.TAME_VIOLET, 8);
                                }
                            }
                        }
                        break;
                    }
                }
            }

            if (!proj.isActive()) {
                if (proj.didHitWall()) {
                    Color puff = switch (proj.getKind()) {
                        case FIREBALL -> Palette.FIRE_ORANGE;
                        case TAMING_ORB -> Palette.TAME_VIOLET;
                        case WATER_SHOT -> Palette.WATER_SPLASH;
                        case VINE_SHOT -> Palette.LEAF_EMERALD;
                    };
                    Particle.spawnSparkles(particles, rng, proj.getCenterX(), proj.getCenterY(), puff, 6);
                }
                it.remove();
            }
        }
    }

    private void handleSceneryReaction(Projectile.TileReaction tr) {
        double x = tr.worldX();
        double y = tr.worldY();
        switch (tr.reaction()) {
            case BUSH_IGNITED -> {
                ctx.sound().playFireball();
                Particle.spawnSparkles(particles, rng, x, y, Palette.FIRE_ORANGE, 12);
                Particle.spawnSparkles(particles, rng, x, y, Palette.FIRE_GOLD, 6);
            }
            case BUSH_GROWN -> {
                ctx.sound().playVineWrap();
                Particle.spawnSparkles(particles, rng, x, y, Palette.LEAF_EMERALD, 14);
                Particle.spawnLeaves(particles, rng, x, y, 8);
                // If hero was standing right on top of the bush, lift them cleanly onto the newly grown top!
                java.awt.geom.Rectangle2D.Double tileRect = new java.awt.geom.Rectangle2D.Double(x - 8, y - 8, TileMap.TILE_SIZE, TileMap.TILE_SIZE);
                if (player.getBounds().intersects(tileRect)) {
                    player.liftOntoTopOfTile(y - 8);
                }
            }
            case FIRE_EXTINGUISHED -> {
                ctx.sound().playSteam();
                Particle.spawnSparkles(particles, rng, x, y, Palette.STEAM, 14);
                Particle.spawnSparkles(particles, rng, x, y, Palette.WATER_SPLASH, 6);
            }
            case MAGMA_SOLIDIFIED -> {
                ctx.sound().playSteam();
                camera.triggerShake(1.4, 0.10);
                Particle.spawnSparkles(particles, rng, x, y, Palette.STEAM, 12);
                Particle.spawnSparkles(particles, rng, x, y, Palette.OBSIDIAN_SPARK, 10);
            }
            case WATER_FROZEN -> {
                ctx.sound().playFreeze();
                Particle.spawnSparkles(particles, rng, x, y, Palette.ICE_FROST, 14);
                Particle.spawnSparkles(particles, rng, x, y, Palette.WATER_SPLASH, 6);
                int frozenCol = (int) Math.floor(x / TileMap.TILE_SIZE);
                int frozenRow = (int) Math.floor(y / TileMap.TILE_SIZE);
                triggerSubmergedWaterTokensNear(frozenCol, frozenRow);
            }
            case ICE_MELTED -> {
                ctx.sound().playWaterSplash();
                Particle.spawnSparkles(particles, rng, x, y, Palette.WATER_SPLASH, 10);
                Particle.spawnSparkles(particles, rng, x, y, Palette.STEAM, 8);
            }
            case ICE_EVAPORATED -> {
                ctx.sound().playSteam();
                Particle.spawnSparkles(particles, rng, x, y, Palette.STEAM, 14);
                Particle.spawnSparkles(particles, rng, x, y, Palette.ICE_FROST, 6);
            }
            case BLOCK_VINED -> {
                ctx.sound().playVineWrap();
                Particle.spawnSparkles(particles, rng, x, y, Palette.LEAF_EMERALD, 12);
                Particle.spawnLeaves(particles, rng, x, y, 6);
            }
            case VINED_BLOCK_DESTROYED -> {
                ctx.sound().playShatter();
                camera.triggerShake(2.2, 0.14);
                Particle.spawnSparkles(particles, rng, x, y, Palette.FIRE_ORANGE, 14);
                Particle.spawnSparkles(particles, rng, x, y, Palette.FIRE_GOLD, 8);
                Particle.spawnSparkles(particles, rng, x, y, Palette.OBSIDIAN_SPARK, 8);
            }
            case NONE -> {}
        }
    }

    private void respawnAtCheckpoint(boolean playHurtSound) {
        if (playHurtSound) {
            ctx.sound().playHurt();
        }
        player.respawnAt(respawnPoint.x, respawnPoint.y);
        Particle.spawnLeaves(particles, rng, respawnPoint.x + 5, respawnPoint.y + 6, 10);
    }

    private void updateParticles(double dt) {
        Iterator<Particle> it = particles.iterator();
        while (it.hasNext()) {
            if (!it.next().update(dt)) {
                it.remove();
            }
        }
    }

    @Override
    public void render(Graphics2D g) {
        int w = GameContext.LOGICAL_WIDTH;
        int h = GameContext.LOGICAL_HEIGHT;
        int camX = camera.getRenderX();
        int camY = camera.getRenderY();

        // 1. Parallax forest / lagoon / stratosphere backdrop (altitude-reactive for tall climbs!)
        double maxCamY = Math.max(1.0, tileMap.getHeightPx() - h);
        double altitudeRatio = (tileMap.getHeightPx() > h) ? (1.0 - camera.getY() / maxCamY) : 0.0;
        bg.render(g, camera.getX(), altitudeRatio, tileMap.getLevelData().theme());

        // 1.5 Soft hint glow behind Bushes / Ice / Stone Bricks hiding a lit Light Pole or Vapor Machine
        for (LightPole pole : lightPoles) {
            if (pole.isHiddenBehindBlock(tileMap)) {
                pole.renderHiddenHintGlow(g, camX, camY);
            }
        }
        for (PuzzleSwitch sw : puzzleSwitches) {
            if (sw.isHiddenBehindBush(tileMap)) {
                sw.renderHiddenBushHint(g, camX, camY);
            }
        }

        // 2. World tiles (including covering Bushes, Ice & Stone Bricks) & cozy cabin
        tileMap.render(g, ctx.sprites(), camX, camY, w, h);

        // 2.5 Sideways-moving sky platforms, tilting seesaws, brass gates & rolling boulders
        for (MovingPlatform mp : movingPlatforms) {
            mp.render(g, ctx.sprites(), camX, camY);
        }
        for (SeesawPlatform sp : seesaws) {
            sp.render(g, camX, camY);
        }
        for (PuzzleGate gate : puzzleGates) {
            gate.render(g, camX, camY, puzzleSwitches);
        }
        for (PuzzleSwitch sw : puzzleSwitches) {
            sw.render(g, camX, camY, tileMap);
        }
        for (RollingBoulder boulder : boulders) {
            boulder.render(g, ctx.sprites(), camX, camY);
        }

        // 3. Uncovered Light Poles, collectibles, unmounted critters, projectiles, hero (+ mount), particles
        for (LightPole pole : lightPoles) {
            if (!pole.isHiddenBehindBlock(tileMap)) {
                pole.render(g, ctx.sprites(), camX, camY);
            }
        }
        for (Collectible item : collectibles) {
            item.render(g, ctx.sprites(), camX, camY);
        }
        for (Critter beetle : critters) {
            if (!beetle.isMounted()) {
                beetle.render(g, ctx.sprites(), camX, camY);
            }
        }
        if (boss != null) {
            boss.render(g, camX, camY);
        }
        for (Projectile proj : projectiles) {
            proj.render(g, ctx.sprites(), camX, camY);
        }
        for (AcornTreat treat : acornTreats) {
            treat.render(g, ctx.sprites(), camX, camY);
        }

        // 3.5 In Stage 1-1, Bramble the Frog waits happily outside the Cozy Cabin to greet Pip!
        if (tileMap.getLevelData().foxTutorialOnly()) {
            renderFrogWaitingAtCabin(g, camX, camY);
        }

        // Glowing elemental skating aura beneath Strider-Bot legs during Elemental Trail Mode!
        if (activeStriderTrail != null) {
            Color tc = activeStriderTrail.particleColor();
            int ax = (int) Math.round(player.getCenterX()) - camX;
            int ay = (int) Math.round(player.getY() + player.getHeight()) - camY;
            g.setColor(new Color(tc.getRed(), tc.getGreen(), tc.getBlue(), 135));
            g.fillOval(ax - 11, ay - 6, 22, 10);
            g.setColor(new Color(255, 255, 255, 160));
            g.drawOval(ax - 9, ay - 5, 18, 7);
        }

        player.render(g, ctx.sprites(), ctx.sprites().hero(ctx.heroKind()), camX, camY);

        // Foreground hidden-cave visibility mask (4-tile radius with tamed Wing-Bot, entrance-only otherwise) + waterfall curtains!
        tileMap.renderForeground(
            g, ctx.sprites(), camX, camY, w, h,
            player.getCenterX(), player.getCenterY(),
            hasTamedFlyer()
        );

        // Subtle glowing charge glint in aimed direction (Left/Right/Up/Down) while holding
        if (chargingPrimary || chargingVine) {
            boolean left = player.isFacingLeft();
            int gx;
            int gy;
            if (lastAimY < 0) {
                gx = (int) Math.round(player.getCenterX()) - camX;
                gy = (int) Math.round(player.getY() - (player.isMounted() ? 10 : 4)) - camY;
            } else if (lastAimY > 0) {
                gx = (int) Math.round(player.getCenterX()) - camX;
                gy = (int) Math.round(player.getY() + player.getHeight() + 4) - camY;
            } else {
                gx = (int) Math.round(left ? player.getX() - 4 : player.getX() + player.getWidth() + 4) - camX;
                gy = (int) Math.round(player.getCenterY() - (player.isMounted() ? 7 : 2)) - camY;
            }
            double ratio = Math.min(1.0, (chargingPrimary ? primaryHoldTimer : vineHoldTimer) / HOLD_STRAIGHT_THRESHOLD);
            int r = 2 + (int) Math.round(ratio * 4);
            Color glow = chargingVine
                ? Palette.LEAF_EMERALD
                : (ctx.heroKind() == SpriteBank.HeroKind.FOX ? Palette.FIRE_GOLD : Palette.WATER_SPLASH);
            g.setColor(new Color(glow.getRed(), glow.getGreen(), glow.getBlue(), 185));
            g.fillOval(gx - r, gy - r, r * 2, r * 2);
        }

        for (Particle particle : particles) {
            particle.render(g, camX, camY);
        }
    }

    @Override
    public void renderHudHd(Graphics2D g) {
        int w = GameContext.LOGICAL_WIDTH;
        int h = GameContext.LOGICAL_HEIGHT;

        // 4. Cozy pixel HUD bar + Boss Health Bar (Stage 1-10) in crisp 3x HD text!
        renderHud(g, w);
        if (boss != null) {
            boss.renderHealthBar(g, w, h);
        }

        // 5. Stage intro / upgrade / mount / revive / clear banner
        if (bannerTimer > 0) {
            renderBanner(g, w, h);
        }

        // 6. Pause & Firefly Upgrade overlays
        if (paused) {
            renderPauseOverlay(g, w, h);
        }
        if (upgradeOverlay.isOpen()) {
            upgradeOverlay.render(g, ctx, w, h);
        }
    }

    private void renderHud(Graphics2D g, int w) {
        g.setColor(new Color(32, 20, 38, 165));
        g.fillRect(0, 0, w, 17);
        g.setColor(new Color(255, 224, 130, 120));
        g.drawLine(0, 17, w, 17);

        // Hearts (5 full-size in 1 row; 6..10 in a crisp 2-row stack so it never crowds the HUD!)
        int maxH = player.getMaxHearts();
        if (maxH <= 5) {
            for (int i = 0; i < maxH; i++) {
                var heart = i < player.getHearts() ? ctx.sprites().heartFull : ctx.sprites().heartEmpty;
                g.drawImage(heart.image(), 4 + i * 10, 4, null);
            }
        } else {
            for (int i = 0; i < maxH; i++) {
                var heart = i < player.getHearts() ? ctx.sprites().heartFull : ctx.sprites().heartEmpty;
                int hx = 4 + (i % 5) * 9;
                int hy = (i < 5) ? 2 : 9;
                g.drawImage(heart.image(), hx, hy, 8, 6, null);
            }
        }

        // Lives counter (shimmery Silver-Orb icon + xLives)
        g.setFont(HUD_FONT);
        g.drawImage(ctx.sprites().miniExtraLife.image(), 60, 5, null);
        Color lifeColor = ctx.lives() <= 1 ? Palette.TEXT_CORAL : new Color(0xE4F1F8);
        drawShadowText(g, "x" + ctx.lives(), 69, 12, lifeColor);

        // Light Poles remaining (MAIN GOAL!) — or Fox Quest (1-1) / Boss Arena (1-10)!
        if (tileMap.getLevelData().foxTutorialOnly()) {
            g.drawImage(ctx.sprites().miniHeart.image(), 90, 6, null);
            drawShadowText(g, "Frog", 99, 12, Palette.TEXT_MINT);
        } else if (tileMap.getLevelData().bossStage()) {
            boolean done = (boss == null || boss.isDefeated());
            g.drawImage(done ? ctx.sprites().miniLightPoleOff.image() : ctx.sprites().miniFirefly.image(), 90, 6, null);
            drawShadowText(g, done ? "WIN!" : "BOSS", 99, 12, done ? Palette.TEXT_MINT : Palette.TEXT_CORAL);
        } else {
            int litCount = countLitPoles();
            int totalPoles = lightPoles.size();
            var poleIcon = litCount > 0 ? ctx.sprites().miniLightPoleOn : ctx.sprites().miniLightPoleOff;
            g.drawImage(poleIcon.image(), 90, 5, null);
            drawShadowText(g, litCount + "/" + totalPoles, 99, 12, litCount == 0 ? Palette.TEXT_MINT : Palette.TEXT_GOLD);
        }

        g.drawImage(ctx.sprites().miniAcorn.image(), 128, 5, null);
        drawShadowText(g, String.valueOf(totalAcorns), 138, 12, Palette.TEXT_CREAM);

        // Spendable Firefly Jars (pulses gold when >= 10 Jars ready to claim an upgrade via [U]!)
        boolean upgradeReady = ctx.canAffordAnyUpgrade();
        g.drawImage(ctx.sprites().miniFirefly.image(), 156, 6, null);
        Color jarColor = upgradeReady
            ? ((((int) (frogAnimTime * 6.0) % 2) == 0) ? Palette.TEXT_GOLD : Color.WHITE)
            : Palette.FIREFLY_CORE;
        drawShadowText(g, String.valueOf(ctx.fireflyJars()), 166, 12, jarColor);

        // Ally Taming Slots (starts at 1, upgradable to max 2 via [U]) + Crystal counter
        int maxSlots = ctx.maxAllySlots();
        List<Critter> activeAllyList = getActiveAllies();
        int activeAllies = activeAllyList.size();
        Critter highlightedAlly = player.isMounted() ? player.getMountedAlly() : preferredAlly;
        int slotStartX = 188;
        for (int i = 0; i < GameContext.MAX_ALLY_SLOTS_CAP; i++) {
            int sx = slotStartX + i * 8;
            if (i < activeAllies) {
                boolean selectedSlot = activeAllyList.get(i) == highlightedAlly;
                g.setColor(selectedSlot ? Palette.TEXT_GOLD : Palette.OUTLINE);
                g.fillRect(sx - 1, 5, 7, 7);
                g.drawImage(ctx.sprites().miniHeart.image(), sx, 6, null);
            } else if (i < maxSlots) {
                g.setColor(Palette.OUTLINE);
                g.fillRect(sx - 1, 5, 7, 7);
                g.setColor(Palette.TEXT_VIOLET);
                g.drawRect(sx, 6, 4, 4);
            } else {
                g.setColor(new Color(140, 115, 160, 115));
                g.fillRect(sx + 1, 7, 3, 3);
            }
        }

        g.drawImage(ctx.sprites().miniCrystal.image(), 210, 5, null);
        drawShadowText(g, String.valueOf(tamingCrystals), 219, 12, Palette.TEXT_VIOLET);

        // Mount ability / Fox power / ride / upgrade prompt (right)
        g.setFont(SMALL_FONT);
        String rightInfo;
        Color rightColor = Palette.TEXT_CREAM;
        if (player.isMounted()) {
            Critter mount = player.getMountedAlly();
            if (activeStriderTrail != null) {
                rightInfo = activeStriderTrail.displayName() + " Trail! HP:" + mount.formatAllyHp() + "/" + Critter.MAX_ALLY_HP;
                rightColor = activeStriderTrail.particleColor();
            } else {
                rightInfo = "[S]" + mount.getVariant().mountTag() + " HP:" + mount.formatAllyHp() + "/" + Critter.MAX_ALLY_HP;
                rightColor = mount.getStaminaRatio() <= 0.25 ? Palette.TEXT_CORAL : Palette.TAME_PINK;
            }
        } else if (ctx.heroKind() == SpriteBank.HeroKind.FOX && findNearestFeedableAlly() != null) {
            if (totalAcorns > 0) {
                rightInfo = "[D]Feed Acorn! [S]Ride";
                rightColor = Palette.TEXT_GOLD;
            } else {
                rightInfo = "[S]Ride! (0 Acorns)";
                rightColor = Palette.TEXT_MINT;
            }
        } else if (upgradeReady) {
            if (ctx.canAffordHeartUpgrade() && ctx.canAffordAllySlotUpgrade()) {
                rightInfo = "[U]Upgrade! (Heart/Ally)";
            } else if (ctx.canAffordAllySlotUpgrade()) {
                rightInfo = "[U]Upgrade! (+1 Ally)";
            } else {
                rightInfo = "[U]Upgrade! (+1 Heart)";
            }
            rightColor = Palette.TEXT_GOLD;
        } else if (findNearestMountableAlly() != null) {
            rightInfo = (ctx.heroKind() == SpriteBank.HeroKind.FOX)
                ? "[S]Ride! [F]Fire [D]Tame"
                : "[S]Ride! [F]Water [D]Vine";
            rightColor = Palette.TEXT_MINT;
        } else if (ctx.heroKind() == SpriteBank.HeroKind.FOX) {
            rightInfo = tileMap.getLevelData().foxTutorialOnly()
                ? "[F]Fire [D]Tame [S]Ride"
                : "[F]Fire [D]Tame [A]Hero";
        } else {
            rightInfo = "[F]Water [D]Vine [A]Hero";
            rightColor = Palette.WATER_SPLASH;
        }
        FontMetrics fm = g.getFontMetrics();
        drawShadowText(g, rightInfo, w - fm.stringWidth(rightInfo) - 5, 11, rightColor);
    }

    private void renderFrogWaitingAtCabin(Graphics2D g, int camX, int camY) {
        double frogWorldX = tileMap.getGoalBounds().x - 22;
        double frogWorldY = tileMap.getGoalBounds().y + tileMap.getGoalBounds().height - 16;
        boolean excited = Math.abs(player.getCenterX() - frogWorldX) < 88 || stageClearTimer > 0;
        int hop = excited
            ? (int) Math.abs(Math.sin(frogAnimTime * 9.0) * 6.0)
            : (int) Math.abs(Math.sin(frogAnimTime * 3.0) * 2.0);

        var frogSprite = hop > 2
            ? ctx.sprites().frog.jump()
            : (((int) (frogAnimTime * 3.0) % 2 == 0) ? ctx.sprites().frog.idle0() : ctx.sprites().frog.idle1());

        int fx = (int) Math.round(frogWorldX) - camX;
        int fy = (int) Math.round(frogWorldY) - camY - hop;

        // Warm welcoming emerald-gold aura around Bramble
        g.setColor(new Color(140, 242, 121, excited ? 90 : 50));
        g.fillOval(fx - 3, fy - 2, 22, 20);
        g.drawImage(frogSprite.image(true), fx, fy, null);

        // Cute floating heart / wave indicator above Bramble
        int iconBob = (int) Math.round(Math.sin(frogAnimTime * 5.0) * 1.8);
        g.drawImage(ctx.sprites().miniHeart.image(), fx + 6, fy - 7 + iconBob, null);
    }

    private void renderBanner(Graphics2D g, int w, int h) {
        float alpha = (float) Math.min(1.0, bannerTimer * 1.4);
        int bgAlpha = (int) (190 * alpha);
        int boxW = 266;
        int boxH = 38;
        int x = (w - boxW) / 2;
        int y = (h - boxH) / 2 - 22;

        g.setColor(new Color(36, 24, 42, bgAlpha));
        g.fillRoundRect(x, y, boxW, boxH, 8, 8);
        g.setColor(new Color(255, 224, 130, (int) (230 * alpha)));
        g.drawRoundRect(x, y, boxW, boxH, 8, 8);

        g.setFont(BANNER_FONT);
        drawCenteredText(g, bannerTitle, w / 2, y + 17, Palette.TEXT_GOLD);
        g.setFont(SMALL_FONT);
        drawCenteredText(g, bannerSubtitle, w / 2, y + 30, Palette.TEXT_CREAM);
    }

    private void renderPauseOverlay(Graphics2D g, int w, int h) {
        g.setColor(new Color(18, 12, 26, 180));
        g.fillRect(0, 0, w, h);

        int boxW = 374;
        int boxH = 200;
        int x = (w - boxW) / 2;
        int y = (h - boxH) / 2;

        g.setColor(new Color(34, 22, 46, 238));
        g.fillRoundRect(x, y, boxW, boxH, 9, 9);
        g.setColor(Palette.UI_BORDER);
        g.drawRoundRect(x, y, boxW, boxH, 9, 9);

        // Header
        g.setFont(BANNER_FONT);
        drawCenteredText(g, "PAUSED", w / 2, y + 15, Palette.TEXT_GOLD);
        g.setColor(new Color(255, 224, 130, 95));
        g.drawLine(x + 10, y + 20, x + boxW - 10, y + 20);

        // Section 1: Controls (Movement, Attacks F/D, Hero & Ally keys A/S/W/E)
        int lx = x + 12;
        int ty = y + 30;
        int lineStep = 10;
        Color brightGreen = new Color(0x8CF279);

        g.setFont(PAUSE_LABEL_FONT);
        drawShadowText(g, "CONTROLS", lx, ty, Palette.TEXT_GOLD);
        ty += 10;

        g.setFont(PAUSE_BODY_FONT);
        drawShadowText(g, "Arrows : Move & Aim (Up/Down)      SPACE : Jump", lx, ty, Palette.SPARKLE_GOLD);
        ty += lineStep;
        drawShadowText(g, "F : Fox Fireball / Frog Water Shot (Tap: arc, Hold: straight)", lx, ty, Palette.FIRE_GOLD);
        ty += lineStep;
        drawShadowText(g, "D : Fox Tame Orb (3x) or Feed Acorn / Frog Grass Vine Shot", lx, ty, brightGreen);
        ty += lineStep + 2;
        drawShadowText(g, "A : Switch Hero (Pip the Fox <-> Bramble the Frog)", lx, ty, Palette.TEXT_CREAM);
        ty += lineStep;
        drawShadowText(g, "S : Ride / Dismount your active Ally to use its ability", lx, ty, Palette.TAME_PINK);
        ty += lineStep;
        drawShadowText(g, "W : Cycle between Allies (or park Ally onto a Weight Plate)", lx, ty, Palette.TEXT_VIOLET);
        ty += lineStep;
        drawShadowText(g, "E : Release active Ally back into the wild (frees Ally slot)", lx, ty, Palette.TEXT_MINT);

        // Section 2: Tamed Allies & Abilities panel (with live pixel-art sprites!)
        int allyPanelY = ty + 6;
        int allyPanelH = 65;
        g.setColor(new Color(48, 32, 64, 210));
        g.fillRoundRect(x + 9, allyPanelY, boxW - 18, allyPanelH, 6, 6);
        g.setColor(new Color(255, 224, 130, 85));
        g.drawRoundRect(x + 9, allyPanelY, boxW - 18, allyPanelH, 6, 6);

        g.setFont(PAUSE_LABEL_FONT);
        drawShadowText(g, "ALLIES & ABILITIES  (Tame with [D] as Fox, Ride with [S])", lx + 2, allyPanelY + 10, Palette.TEXT_GOLD);

        boolean alt = ((int) (frogAnimTime * 5.0) % 2) == 1;
        var beetleSpr = alt ? ctx.sprites().beetleTamed1 : ctx.sprites().beetleTamed0;
        var flyerSpr = alt ? ctx.sprites().flyBeetleTamed1 : ctx.sprites().flyBeetleTamed0;
        var striderSpr = alt ? ctx.sprites().waterSpiderTamed1 : ctx.sprites().waterSpiderTamed0;

        int row1Y = allyPanelY + 14;
        int rowStep = 17;
        int spriteX = x + 14;
        int nameX = x + 34;
        int descX = x + 90;

        // Beetle-Bot
        g.drawImage(beetleSpr.image(false), spriteX, row1Y, 15, 13, null);
        g.setFont(PAUSE_LABEL_FONT);
        drawShadowText(g, "Beetle-Bot", nameX, row1Y + 9, brightGreen);
        g.setFont(PAUSE_BODY_FONT);
        drawShadowText(g, "Jump + DOWN: Slam Brick/Ice · SPACE in air: 2x Jump", descX, row1Y + 9, Palette.TEXT_CREAM);

        // Wing-Bot
        int row2Y = row1Y + rowStep;
        g.drawImage(flyerSpr.image(false), spriteX, row2Y, 15, 13, null);
        g.setFont(PAUSE_LABEL_FONT);
        drawShadowText(g, "Wing-Bot", nameX, row2Y + 9, Palette.TEXT_VIOLET);
        g.setFont(PAUSE_BODY_FONT);
        drawShadowText(g, "Hold UP/SPACE: Fly (hovers) · Passive: Glows in dark caves", descX, row2Y + 9, Palette.TEXT_CREAM);

        // Strider-Bot
        int row3Y = row2Y + rowStep;
        g.drawImage(striderSpr.image(false), spriteX, row3Y, 15, 13, null);
        g.setFont(PAUSE_LABEL_FONT);
        drawShadowText(g, "Strider-Bot", nameX, row3Y + 9, Palette.WATER_SPLASH);
        g.setFont(PAUSE_BODY_FONT);
        drawShadowText(g, "Walk/Skate on Water · Hold F/D moving: Element Trail", descX, row3Y + 9, Palette.TEXT_CREAM);

        // Section 3: Menu & Pause Shortcuts footer
        int footY = allyPanelY + allyPanelH + 11;
        g.setFont(PAUSE_BODY_FONT);
        drawCenteredText(g, "E (while Paused) : Back to World Map    U : Open Upgrades Menu", w / 2, footY, Palette.TEXT_GOLD);
        drawCenteredText(g, "Q / ESC : Resume Game     R : Respawn at Pole     M : Mute Sound", w / 2, footY + 10, Palette.TEXT_CORAL);
    }

    private boolean hasTamedFlyer() {
        for (Critter c : critters) {
            if (c.isActive() && c.isTamed() && c.getVariant() == Critter.Variant.FLYER) {
                return true;
            }
        }
        return false;
    }

    private static void drawShadowText(Graphics2D g, String text, int x, int y, Color color) {
        g.setColor(Palette.OUTLINE);
        g.drawString(text, x + 1, y + 1);
        g.setColor(color);
        g.drawString(text, x, y);
    }

    private static void drawCenteredText(Graphics2D g, String text, int cx, int y, Color color) {
        FontMetrics fm = g.getFontMetrics();
        drawShadowText(g, text, cx - fm.stringWidth(text) / 2, y, color);
    }
}
