package com.acornhop.state;

import com.acornhop.core.InputState;
import com.acornhop.gfx.Palette;
import com.acornhop.gfx.PixelSprite;
import com.acornhop.world.LevelData;
import com.acornhop.world.LevelLibrary;
import com.acornhop.world.TileMap;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.util.List;
import java.util.Random;

/**
 * Cozy Mario-style interactive Overworld Map shown at the beginning of the game.
 * Climb visually from the Sunlit Glade & Lilypad Lagoon up through floating Sky Islands
 * to the Starlit Summit, pick any stage directly, switch between Fox and Frog, and jump right in!
 */
public final class WorldMapState implements GameState {

    private record MapNode(int x, int y, String shortTag, Color badgeColor) {}
    private record Star(int x, int y, double phase) {}

    private static final Font HEADER_FONT = new Font(Font.MONOSPACED, Font.BOLD, 10);
    private static final Font STAGE_FONT = new Font(Font.MONOSPACED, Font.BOLD, 10);
    private static final Font SMALL_FONT = new Font(Font.MONOSPACED, Font.PLAIN, 8);
    private static final Font BADGE_FONT = new Font(Font.MONOSPACED, Font.BOLD, 8);

    // 10 biome nodes climbing from forest -> 4 water stages -> 3 sky stages -> 1-10 Boss Citadel (400x224 widescreen!)
    private static final MapNode[] NODES = {
        new MapNode(34,  158, "1-1",  new Color(0x46C956)), // Sunlit Glade
        new MapNode(98,  142, "1-2",  new Color(0x5282C8)), // Firefly Canopy
        new MapNode(166, 158, "1-3",  new Color(0x2EC4E6)), // Lilypad Lagoon
        new MapNode(236, 160, "1-4",  new Color(0x38D9E8)), // Driftwood Rapids
        new MapNode(308, 158, "1-5",  new Color(0x1E96FF)), // Open Atoll
        new MapNode(362, 130, "1-6",  new Color(0x4EE2EC)), // Skyward Shoals
        new MapNode(282, 100, "1-7",  new Color(0x63C5F2)), // Sky Islands
        new MapNode(148,  76, "1-8",  new Color(0x70D6FF)), // Windward Isles
        new MapNode(236,  56, "1-9",  new Color(0xB36BFF)), // Starlit Summit
        new MapNode(332,  48, "1-10", new Color(0xFF4769))  // Clockwork Queen Boss!
    };

    private final GameContext ctx;
    private final List<LevelData> levels = LevelLibrary.allLevels();
    private final int[] poleCounts;
    private final Star[] stars;
    private final FireflyUpgradeOverlay upgradeOverlay = new FireflyUpgradeOverlay();

    private int selectedIndex;
    private double heroX;
    private double heroY;
    private boolean heroFacingLeft;
    private double time;

    public WorldMapState(GameContext ctx) {
        this.ctx = ctx;
        this.selectedIndex = Math.max(0, Math.min(levels.size() - 1, ctx.selectedLevelIndex()));

        // Precompute Light Pole counts for each stage so the map card shows accurate stage info
        this.poleCounts = new int[levels.size()];
        for (int i = 0; i < levels.size(); i++) {
            poleCounts[i] = new TileMap(levels.get(i)).createLightPoles().size();
        }

        // Fixed seed for crisp twinkling stars in the upper stratosphere band
        Random rng = new Random(77L);
        this.stars = new Star[36];
        for (int i = 0; i < stars.length; i++) {
            stars[i] = new Star(8 + rng.nextInt(GameContext.LOGICAL_WIDTH - 16), 20 + rng.nextInt(58), rng.nextDouble() * Math.PI * 2);
        }

        MapNode start = nodeFor(selectedIndex);
        this.heroX = start.x();
        this.heroY = start.y();
    }

    private MapNode nodeFor(int index) {
        return NODES[Math.max(0, Math.min(NODES.length - 1, index))];
    }

    public int getSelectedIndex() {
        return selectedIndex;
    }

    @Override
    public void update(double dt, InputState input) {
        time += dt;

        if (upgradeOverlay.isOpen()) {
            upgradeOverlay.update(dt, input, ctx);
            return;
        }
        if (input.isUpgradeMenuJustPressed()) {
            upgradeOverlay.open();
            ctx.sound().playAcorn();
            return;
        }

        int next = selectedIndex;
        if (input.isJustPressed(KeyEvent.VK_RIGHT) || input.isJustPressed(KeyEvent.VK_UP)) {
            next = Math.min(levels.size() - 1, selectedIndex + 1);
        } else if (input.isJustPressed(KeyEvent.VK_LEFT) || input.isJustPressed(KeyEvent.VK_DOWN)) {
            next = Math.max(0, selectedIndex - 1);
        }

        // Direct number key shortcuts (1..9, plus 0 for Stage 1-10 Boss!) for instant stage selection
        for (int i = 0; i < Math.min(levels.size(), 9); i++) {
            if (input.isJustPressed(KeyEvent.VK_1 + i)) {
                next = i;
                break;
            }
        }
        if (levels.size() >= 10 && input.isJustPressed(KeyEvent.VK_0)) {
            next = 9;
        }

        if (next != selectedIndex) {
            MapNode cur = nodeFor(selectedIndex);
            MapNode dst = nodeFor(next);
            if (dst.x() != cur.x()) {
                heroFacingLeft = dst.x() < cur.x();
            }
            selectedIndex = next;
            ctx.setSelectedLevelIndex(selectedIndex);
            ctx.sound().playAcorn();
        }

        if (input.isSwitchHeroJustPressed()) {
            ctx.toggleHeroKind();
            ctx.sound().playAcorn();
        }

        if (input.isMuteJustPressed()) {
            ctx.sound().toggleMute();
        }

        // Smoothly walk/hop hero avatar toward the selected stage node
        MapNode target = nodeFor(selectedIndex);
        double dx = target.x() - heroX;
        double dy = target.y() - heroY;
        double dist = Math.hypot(dx, dy);
        double walkSpeed = 190.0;
        if (dist <= walkSpeed * dt) {
            heroX = target.x();
            heroY = target.y();
        } else {
            heroX += (dx / dist) * walkSpeed * dt;
            heroY += (dy / dist) * walkSpeed * dt;
        }

        if (input.isJustPressed(KeyEvent.VK_SPACE) || input.isJustPressed(KeyEvent.VK_ENTER)) {
            ctx.setSelectedLevelIndex(selectedIndex);
            ctx.sound().playCheckpoint();
            ctx.states().setState(new PlayingState(ctx, selectedIndex));
        }
    }

    @Override
    public void render(Graphics2D g) {
        int w = GameContext.LOGICAL_WIDTH;
        int h = GameContext.LOGICAL_HEIGHT;

        renderOverworldLandscape(g, w, h);
        renderTrailPaths(g);
        renderStageNodeMedallions(g);
        renderHeroOnMap(g);
    }

    @Override
    public void renderHudHd(Graphics2D g) {
        int w = GameContext.LOGICAL_WIDTH;
        int h = GameContext.LOGICAL_HEIGHT;

        renderStageNodeLabels(g);
        renderTopHeader(g, w);
        renderBottomStageCard(g, w, h);
        if (upgradeOverlay.isOpen()) {
            upgradeOverlay.render(g, ctx, w, h);
        }
    }

    private void renderOverworldLandscape(Graphics2D g, int w, int h) {
        // 1. Continuous sky-to-stratosphere gradient (deep starry indigo -> azure -> sunlit sky)
        g.setPaint(new GradientPaint(0, 16, new Color(0x0E1844), 0, 82, new Color(0x2B63C2)));
        g.fillRect(0, 16, w, 68);
        g.setPaint(new GradientPaint(0, 82, new Color(0x2B63C2), 0, 146, new Color(0x88DCFF)));
        g.fillRect(0, 82, w, 66);
        g.setPaint(new GradientPaint(0, 146, new Color(0x88DCFF), 0, h, new Color(0xFFEFC6)));
        g.fillRect(0, 146, w, h - 146);

        // 2. Stratosphere stars, pastel aurora & crescent moon at the top
        for (Star s : stars) {
            double twinkle = 0.5 + 0.5 * Math.sin(time * 2.6 + s.phase());
            int alpha = Math.max(35, Math.min(240, (int) (220 * twinkle)));
            g.setColor(new Color(255, 250, 215, alpha));
            g.fillRect(s.x(), s.y(), 1, 1);
        }
        for (int x = 0; x < w; x += 2) {
            int ay = (int) (40 + Math.sin(x * 0.022 + time * 0.7) * 6.0);
            g.setColor(new Color(120, 245, 210, 32));
            g.fillRect(x, ay, 2, 7);
            g.setColor(new Color(175, 130, 255, 24));
            g.fillRect(x, ay + 5, 2, 6);
        }
        int mx = 52;
        int my = 40;
        g.setColor(new Color(255, 248, 200, 38));
        g.fillOval(mx - 18, my - 18, 36, 36);
        Area crescent = new Area(new Ellipse2D.Double(mx - 9, my - 9, 18, 18));
        crescent.subtract(new Area(new Ellipse2D.Double(mx - 3, my - 11, 15, 15)));
        g.setColor(new Color(255, 246, 185));
        g.fill(crescent);

        // 3. Soft cloud band separating ground biomes from floating sky islands
        g.setColor(new Color(255, 253, 245, 180));
        int cloudDrift = (int) ((time * 4.5) % 72);
        for (int x = -72 + cloudDrift; x < w + 72; x += 64) {
            g.fillOval(x, 114, 48, 18);
            g.fillOval(x + 22, 108, 38, 17);
        }

        // 4. Lower ground world: Forest (1-1, 1-2) flowing into wide Lagoon Sea (1-3, 1-4, 1-5, 1-6)
        g.setColor(new Color(0x27685B));
        g.fillOval(54, 120, 96, 56);
        g.setColor(new Color(0x3D8B74));
        g.fillOval(-28, 134, 122, 66);

        // Wide sparkling Lagoon Sea spanning the lower center-right
        g.setColor(new Color(0x1E96FF));
        g.fillRect(122, 146, w - 122, 54);
        g.setColor(new Color(0x2EC4E6));
        g.fillOval(134, 142, 260, 42);

        // Main sunlit meadow & twilight ridge peninsula curving smoothly into the lagoon shore
        g.setColor(new Color(0x46C956));
        g.fillOval(-32, 146, 172, 60);
        g.setColor(new Color(0x2F9E57));
        g.fillOval(58, 130, 86, 46);

        // Animated water shimmer ripples across all 4 water biomes
        g.setColor(new Color(190, 248, 255, 165));
        int shimmer = (int) (Math.sin(time * 3.5) * 4);
        g.fillRect(154 + shimmer, 172, 16, 1);
        g.fillRect(208 - shimmer, 150, 18, 1);
        g.fillRect(272 + shimmer, 170, 16, 1);
        g.fillRect(340 - shimmer, 160, 18, 1);

        // Cute lilypads at 1-3, miniature gliding raft at 1-4, grassy sea-atoll at 1-5, & floating sea-islet at 1-6!
        g.setColor(new Color(0x46C956));
        g.fillOval(146, 164, 12, 6);
        g.fillOval(184, 168, 13, 6);
        int raftDrift = (int) Math.round(Math.sin(time * 2.3) * 11.0);
        int rfx = 202 + raftDrift;
        int rfy = 146;
        g.setColor(Palette.OUTLINE);
        g.fillRect(rfx - 1, rfy - 1, 14, 5);
        g.setColor(new Color(0x46C956));
        g.fillRect(rfx, rfy, 12, 2);
        g.setColor(new Color(0x9E603B));
        g.fillRect(rfx, rfy + 2, 12, 1);
        // Tiny grassy sea atoll mound around 1-5
        g.setColor(new Color(0x9E603B));
        g.fillOval(290, 156, 36, 11);
        g.setColor(new Color(0x46C956));
        g.fillOval(290, 153, 36, 8);
        // Floating islet hovering right above the sea for 1-6 Skyward Shoals!
        drawFloatingIslandBase(g, 362, 134, 34, new Color(0x46C956), new Color(0x9E603B));

        // Mini pine silhouettes around 1-1 / 1-2 + twinkling forest fireflies
        drawMiniPine(g, 74, 132, new Color(0x1B5946));
        drawMiniPine(g, 118, 128, new Color(0x1B5946));
        drawMiniPine(g, 16, 146, new Color(0x248A4B));
        for (int i = 0; i < 5; i++) {
            int fx = 76 + i * 14 + (int) (Math.sin(time * 2.2 + i) * 3);
            int fy = 128 + (i % 2) * 9 + (int) (Math.cos(time * 2.7 + i) * 2);
            g.setColor(Palette.FIREFLY_CORE);
            g.fillRect(fx, fy, 2, 2);
        }

        // 5. Floating Sky Island silhouettes for Stages 1-7, 1-8, 1-9, and 1-10!
        drawFloatingIslandBase(g, 282, 104, 50, new Color(0x46C956), new Color(0x9E603B));
        g.setColor(new Color(0x8FA3AD));
        g.fillRect(298, 90, 7, 10);
        g.setColor(new Color(0xC2D4DB));
        g.fillRect(299, 91, 2, 2);

        // Stage 1-8 Windward Isles + tiny live gliding sky platform!
        drawFloatingIslandBase(g, 148, 80, 38, new Color(0x46C956), new Color(0x9E603B));
        int platDrift = (int) Math.round(Math.sin(time * 2.0) * 18.0);
        int mpx = 208 + platDrift;
        int mpy = 88;
        g.setColor(new Color(255, 253, 245, 95));
        for (int rx = 188; rx <= 240; rx += 6) g.fillRect(rx, mpy + 2, 2, 1);
        g.setColor(Palette.OUTLINE);
        g.fillRect(mpx - 1, mpy - 1, 16, 6);
        g.setColor(new Color(0x46C956));
        g.fillRect(mpx, mpy, 14, 2);
        g.setColor(new Color(0x9E603B));
        g.fillRect(mpx, mpy + 2, 14, 2);
        g.setColor(new Color(0x70D6FF));
        g.fillRect(mpx + 2, mpy + 4, 2, 1);
        g.fillRect(mpx + 10, mpy + 4, 2, 1);

        // Stage 1-9 Starlit Summit island (upper center)
        drawFloatingIslandBase(g, 236, 60, 44, new Color(0x46C956), new Color(0x9E603B));

        // Stage 1-10 Clockwork Citadel Boss Fortress (top right peak) with iron ramparts & golden crown!
        drawFloatingIslandBase(g, 332, 52, 58, new Color(0x748996), new Color(0x42525E));
        g.setColor(Palette.OUTLINE);
        g.fillRect(346, 35, 18, 16);
        g.setColor(new Color(0x5B6E78));
        g.fillRect(347, 36, 16, 14);
        g.setColor(new Color(0x9EB2BC));
        g.fillRect(347, 36, 16, 2);
        // Battlements + glowing crimson boss window + tiny golden crown
        g.setColor(Palette.OUTLINE);
        g.fillRect(347, 32, 4, 4);
        g.fillRect(353, 32, 4, 4);
        g.fillRect(359, 32, 4, 4);
        g.setColor(new Color(0x748996));
        g.fillRect(348, 33, 2, 3);
        g.fillRect(354, 33, 2, 3);
        g.fillRect(360, 33, 2, 3);
        g.setColor(new Color(0xFF4769));
        g.fillRect(353, 40, 4, 6);
        g.setColor(Palette.TEXT_GOLD);
        g.fillPolygon(
            new int[]{351, 353, 355, 357, 359, 359, 351},
            new int[]{32, 27, 30, 27, 32, 33, 33},
            7
        );
    }

    private static void drawMiniPine(Graphics2D g, int cx, int baseY, Color color) {
        g.setColor(new Color(0x6E3D26));
        g.fillRect(cx - 1, baseY, 3, 5);
        g.setColor(color);
        g.fillPolygon(new int[]{cx - 6, cx + 6, cx}, new int[]{baseY + 1, baseY + 1, baseY - 11}, 3);
        g.fillPolygon(new int[]{cx - 5, cx + 5, cx}, new int[]{baseY - 4, baseY - 4, baseY - 14}, 3);
    }

    private static void drawFloatingIslandBase(Graphics2D g, int cx, int topY, int width, Color grass, Color dirt) {
        int left = cx - width / 2;
        g.setColor(Palette.OUTLINE);
        g.fillRoundRect(left - 1, topY - 1, width + 2, 8, 4, 4);
        g.fillPolygon(new int[]{left + 4, left + width - 4, cx}, new int[]{topY + 6, topY + 6, topY + 15}, 3);
        g.setColor(dirt);
        g.fillPolygon(new int[]{left + 5, left + width - 5, cx}, new int[]{topY + 5, topY + 5, topY + 13}, 3);
        g.fillRect(left + 1, topY + 3, width - 2, 3);
        g.setColor(grass);
        g.fillRoundRect(left, topY, width, 4, 3, 3);
    }

    private void renderTrailPaths(Graphics2D g) {
        for (int i = 0; i < NODES.length - 1; i++) {
            MapNode a = NODES[i];
            MapNode b = NODES[i + 1];
            boolean skyPath = i >= 4;
            int steps = (i == 6 || i == 7) ? 11 : 7;
            for (int s = 1; s < steps; s++) {
                double t = (double) s / steps;
                // Gentle arc curve between nodes (clears moving platform icons cleanly!)
                double arc = Math.sin(t * Math.PI) * (i == 6 ? -9.0 : (i % 2 == 0 ? -5.0 : 5.0));
                int px = (int) Math.round(a.x() + (b.x() - a.x()) * t);
                int py = (int) Math.round(a.y() + (b.y() - a.y()) * t + arc);
                g.setColor(Palette.OUTLINE);
                g.fillOval(px - 2, py - 2, 5, 5);
                g.setColor(skyPath ? new Color(0xFFFDF5) : Palette.TEXT_GOLD);
                g.fillOval(px - 1, py - 1, 3, 3);
            }
        }
    }

    private void renderStageNodeMedallions(Graphics2D g) {
        for (int i = 0; i < Math.min(levels.size(), NODES.length); i++) {
            MapNode node = NODES[i];
            boolean selected = (i == selectedIndex);
            boolean cleared = ctx.isLevelCleared(i);

            // Pulsing golden selection halo
            if (selected) {
                int pulse = (int) Math.round(Math.sin(time * 6.5) * 1.5);
                g.setColor(new Color(255, 224, 102, 105));
                g.fillOval(node.x() - 12 - pulse, node.y() - 7 - pulse, 24 + pulse * 2, 14 + pulse * 2);
            }

            // Stage stepping pad medallion
            g.setColor(Palette.OUTLINE);
            g.fillOval(node.x() - 9, node.y() - 5, 18, 10);
            g.setColor(selected ? Palette.TEXT_GOLD : (cleared ? Palette.LEAF_EMERALD : node.badgeColor()));
            g.fillOval(node.x() - 7, node.y() - 4, 14, 8);
            g.setColor(new Color(255, 255, 255, 110));
            g.fillOval(node.x() - 5, node.y() - 3, 6, 3);
        }
    }

    private void renderStageNodeLabels(Graphics2D g) {
        g.setFont(BADGE_FONT);
        for (int i = 0; i < Math.min(levels.size(), NODES.length); i++) {
            MapNode node = NODES[i];
            boolean selected = (i == selectedIndex);
            boolean cleared = ctx.isLevelCleared(i);
            String tag = cleared ? (node.shortTag() + "*") : node.shortTag();
            drawCenteredShadow(g, tag, node.x(), node.y() + 13, selected ? Palette.TEXT_GOLD : Palette.TEXT_CREAM);
        }
    }

    private void renderHeroOnMap(Graphics2D g) {
        MapNode target = nodeFor(selectedIndex);
        boolean walking = Math.hypot(target.x() - heroX, target.y() - heroY) > 1.5;
        var heroSprites = ctx.sprites().hero(ctx.heroKind());
        PixelSprite sprite = walking
            ? (((int) (time * 12) % 2 == 0) ? heroSprites.run0() : heroSprites.run1())
            : (((int) (time * 3.2) % 2 == 0) ? heroSprites.idle0() : heroSprites.idle1());

        int hop = walking
            ? (int) Math.abs(Math.sin(time * 16.0) * 4.0)
            : (int) Math.abs(Math.sin(time * 5.0) * 3.0);

        int drawX = (int) Math.round(heroX) - 8;
        int drawY = (int) Math.round(heroY) - 16 - hop;

        // Soft drop shadow on the node pad
        g.setColor(new Color(20, 14, 28, 95));
        g.fillOval((int) Math.round(heroX) - 5, (int) Math.round(heroY) - 2, 10, 4);

        g.drawImage(sprite.image(heroFacingLeft), drawX, drawY, null);

        // Little bouncing golden pointer above the hero
        int arrowY = drawY - 6 + (int) Math.round(Math.sin(time * 7.0) * 1.5);
        int cx = (int) Math.round(heroX);
        g.setColor(Palette.OUTLINE);
        g.fillPolygon(new int[]{cx - 4, cx + 4, cx}, new int[]{arrowY - 1, arrowY - 1, arrowY + 4}, 3);
        g.setColor(Palette.TEXT_GOLD);
        g.fillPolygon(new int[]{cx - 3, cx + 3, cx}, new int[]{arrowY, arrowY, arrowY + 3}, 3);
    }

    private void renderTopHeader(Graphics2D g, int w) {
        g.setColor(Palette.UI_BG);
        g.fillRect(0, 0, w, 16);
        g.setColor(Palette.UI_BORDER);
        g.fillRect(0, 16, w, 1);

        g.setFont(HEADER_FONT);
        drawShadow(g, "ACORN HOP", 6, 11, Palette.TEXT_GOLD);
        g.setFont(SMALL_FONT);
        drawShadow(g, "WORLD MAP", 68, 11, Palette.TEXT_MINT);

        // Show current Lives (Silver-Orb) + Firefly Jars ([U] Upgrades!) cleanly spaced in 400px header
        g.drawImage(ctx.sprites().miniExtraLife.image(), 156, 4, null);
        drawShadow(g, "x" + ctx.lives(), 166, 11, ctx.lives() <= 1 ? Palette.TEXT_CORAL : new Color(0xE4F1F8));

        g.drawImage(ctx.sprites().miniFirefly.image(), 196, 5, null);
        boolean upReady = ctx.canAffordHeartUpgrade();
        String jarLabel = upReady ? (ctx.fireflyJars() + " [U] Upgrade!") : (ctx.fireflyJars() + " Jars");
        Color jarColor = upReady
            ? ((((int) (time * 6.0) % 2) == 0) ? Palette.TEXT_GOLD : Color.WHITE)
            : Palette.FIREFLY_CORE;
        drawShadow(g, jarLabel, 206, 11, jarColor);

        String heroBadge = "[A] " + ctx.heroKind().displayName();
        FontMetrics fm = g.getFontMetrics();
        Color heroColor = ctx.heroKind() == com.acornhop.gfx.SpriteBank.HeroKind.FOX
            ? Palette.FIRE_GOLD
            : Palette.TEXT_MINT;
        drawShadow(g, heroBadge, w - fm.stringWidth(heroBadge) - 6, 11, heroColor);
    }

    private void renderBottomStageCard(Graphics2D g, int w, int h) {
        int cardX = 4;
        int cardY = h - 34;
        int cardW = w - 8;
        int cardH = 31;

        g.setColor(Palette.UI_BG);
        g.fillRoundRect(cardX, cardY, cardW, cardH, 7, 7);
        g.setColor(Palette.UI_BORDER);
        g.drawRoundRect(cardX, cardY, cardW, cardH, 7, 7);

        LevelData level = levels.get(selectedIndex);
        boolean cleared = ctx.isLevelCleared(selectedIndex);

        // Top line of card: Stage name + pole count + cleared badge
        g.setFont(STAGE_FONT);
        drawShadow(g, level.name(), cardX + 8, cardY + 11, Palette.TEXT_GOLD);

        g.setFont(SMALL_FONT);
        String goalLabel = level.foxTutorialOnly()
            ? "Fox Quest"
            : (level.bossStage() ? "BOSS FIGHT" : (poleCounts[selectedIndex] + " Poles"));
        String rightMeta = goalLabel + (cleared ? "  CLEARED!" : "");
        FontMetrics fm = g.getFontMetrics();
        int metaX = cardX + cardW - fm.stringWidth(rightMeta) - 8;
        var badgeIcon = level.foxTutorialOnly()
            ? ctx.sprites().miniHeart
            : (level.bossStage() ? ctx.sprites().miniFirefly : ctx.sprites().miniLightPoleOn);
        g.drawImage(badgeIcon.image(), metaX - 10, cardY + 5, null);
        Color metaColor = cleared ? Palette.LEAF_EMERALD : (level.bossStage() ? Palette.TEXT_CORAL : Palette.TEXT_CREAM);
        drawShadow(g, rightMeta, metaX, cardY + 11, metaColor);

        // Middle line: concise stage subtitle
        drawShadow(g, level.subtitle(), cardX + 8, cardY + 20, Palette.TEXT_CREAM);

        // Bottom line: crisp interactive controls hint
        String prompt = "Arrows/1-9,0: Stage  U: Upgrades  SPACE: Play  M: Sound";
        drawCenteredShadow(g, prompt, w / 2, cardY + 28, Palette.TEXT_MINT);
    }

    private static void drawShadow(Graphics2D g, String text, int x, int y, Color color) {
        g.setColor(Palette.OUTLINE);
        g.drawString(text, x + 1, y + 1);
        g.setColor(color);
        g.drawString(text, x, y);
    }

    private static void drawCenteredShadow(Graphics2D g, String text, int cx, int y, Color color) {
        FontMetrics fm = g.getFontMetrics();
        drawShadow(g, text, cx - fm.stringWidth(text) / 2, y, color);
    }
}
