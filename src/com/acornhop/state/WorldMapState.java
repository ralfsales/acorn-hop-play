package com.acornhop.state;

import com.acornhop.core.InputState;
import com.acornhop.gfx.Palette;
import com.acornhop.gfx.PixelSprite;
import com.acornhop.gfx.SpriteBank;
import com.acornhop.world.LevelData;
import com.acornhop.world.LevelLibrary;
import com.acornhop.world.TileMap;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Random;

/**
 * Clean, uncluttered pixel-art Overworld Map matching the cozy flat-shaded
 * storybook aesthetic of Acorn Hop gameplay. Progresses smoothly left-to-right
 * from Sunlit Forest -> Sparkling Lagoon -> Floating Sky Islands -> Starlit Citadel
 * along one unbroken, biome-adapted continuous pixel-art pathway.
 */
public final class WorldMapState implements GameState {

    private record MapNode(int x, int y, String shortTag, Color badgeColor, Color badgeLight, Color badgeDark) {}
    private record Star(int x, int y, double phase, boolean cross) {}

    private static final Font HEADER_FONT = new Font(Font.MONOSPACED, Font.BOLD, 10);
    private static final Font STAGE_FONT = new Font(Font.MONOSPACED, Font.BOLD, 10);
    private static final Font SMALL_FONT = new Font(Font.MONOSPACED, Font.PLAIN, 8);
    private static final Font BADGE_FONT = new Font(Font.MONOSPACED, Font.BOLD, 8);

    // Clean gameplay palette colors (exact SpriteBank / Palette tones, flat-shaded — zero static noise!)
    private static final Color C_OUTLINE     = new Color(0x2B1B2E);
    private static final Color C_GRASS_HI    = new Color(0x8CF279);
    private static final Color C_GRASS       = new Color(0x46C956);
    private static final Color C_GRASS_MID   = new Color(0x36B04B);
    private static final Color C_GRASS_SHADE = new Color(0x248A4B);
    private static final Color C_GRASS_DEEP  = new Color(0x195E3B);
    private static final Color C_DIRT_HI     = new Color(0xC98856);
    private static final Color C_DIRT        = new Color(0x9E603B);
    private static final Color C_DIRT_SHADE  = new Color(0x6E3D26);
    private static final Color C_DIRT_DEEP   = new Color(0x4E2A1B);
    private static final Color C_WATER_FOAM  = new Color(0x9EF5FF);
    private static final Color C_WATER_SHAL  = new Color(0x36CBEB);
    private static final Color C_WATER_MID   = new Color(0x1F9BD4);
    private static final Color C_WATER_DEEP  = new Color(0x157CB8);
    private static final Color C_STONE_HI    = new Color(0xD4E4EA);
    private static final Color C_STONE       = new Color(0x94AAB5);
    private static final Color C_STONE_SHADE = new Color(0x5E727D);
    private static final Color C_STONE_DARK  = new Color(0x3E4E59);
    private static final Color C_OBSIDIAN_HI = new Color(0x6D5A8A);
    private static final Color C_OBSIDIAN    = new Color(0x45365E);
    private static final Color C_OBSIDIAN_DK = new Color(0x2B2040);
    private static final Color C_FLOWER_PINK = new Color(0xFF6B9D);
    private static final Color C_GOLD        = new Color(0xFFD53D);
    private static final Color C_GOLD_LIGHT  = new Color(0xFFF799);
    private static final Color C_GOLD_SHADE  = new Color(0xD48A18);
    private static final Color C_CREAM       = new Color(0xFFFDF5);
    private static final Color C_PATH_LIGHT  = new Color(0xFFF0CF);
    private static final Color C_PATH_MID    = new Color(0xE2B57E);
    private static final Color C_PATH_SHADE  = new Color(0xB57B4C);
    private static final Color C_ROOF_RED    = new Color(0xFF4757);
    private static final Color C_ROOF_SHADE  = new Color(0xC02942);
    private static final Color C_CRYSTAL_HI  = new Color(0xE8C2FF);
    private static final Color C_CRYSTAL     = new Color(0xB36BFF);
    private static final Color C_CRYSTAL_DK  = new Color(0x6D28D9);

    // Strictly left-to-right panoramic 10-stage journey climbing gently from Forest -> Lagoon -> Sky -> Citadel!
    private static final MapNode[] NODES = {
        new MapNode(24,  156, "1-1",  new Color(0x46C956), new Color(0x8CF279), new Color(0x248A4B)), // Sunlit Glade
        new MapNode(58,  128, "1-2",  new Color(0x4E86D6), new Color(0x8AC0FF), new Color(0x2B4F8F)), // Firefly Canopy
        new MapNode(96,  152, "1-3",  new Color(0x2EC4E6), new Color(0x88F0FF), new Color(0x1482B8)), // Lilypad Lagoon
        new MapNode(142, 158, "1-4",  new Color(0x38D9E8), new Color(0xA6F7FF), new Color(0x188FA6)), // Driftwood Rapids
        new MapNode(186, 150, "1-5",  new Color(0x2498F2), new Color(0x7EC8FF), new Color(0x145BA6)), // Open Atoll
        new MapNode(224, 126, "1-6",  new Color(0x4EE2EC), new Color(0xB4FAFF), new Color(0x1B93A8)), // Skyward Shoals
        new MapNode(260, 108, "1-7",  new Color(0x63C5F2), new Color(0xB5E8FF), new Color(0x2B7CB0)), // Sky Islands
        new MapNode(296,  92, "1-8",  new Color(0x70D6FF), new Color(0xC4EEFF), new Color(0x2E84B8)), // Windward Isles
        new MapNode(328,  72, "1-9",  new Color(0xB36BFF), new Color(0xE8C2FF), new Color(0x6D28D9)), // Starlit Summit
        new MapNode(362,  52, "1-10", new Color(0xFF4769), new Color(0xFF99AC), new Color(0xA81D3A))  // Clockwork Queen Boss!
    };

    // Smooth, gentle quadratic Bezier arches (zero sharp zigzags or sawtooth drops!)
    private static final int[][] PATH_CTRL = {
        {36,  132}, // 0: 1-1 -> 1-2 (gentle curving woodland footpath)
        {82,  132}, // 1: 1-2 -> 1-3 (gentle curving woodland footpath to lagoon cove)
        {119, 158}, // 2: 1-3 -> 1-4 (wooden plank boardwalk)
        {165, 158}, // 3: 1-4 -> 1-5 (wooden plank boardwalk to Open Atoll)
        {206, 142}, // 4: 1-5 -> 1-6 (gentle ascending ramp to Skyward Shoals)
        {242, 113}, // 5: 1-6 -> 1-7 (graceful sky-stone arch bridge)
        {278,  96}, // 6: 1-7 -> 1-8 (graceful sky-stone arch bridge)
        {312,  78}, // 7: 1-8 -> 1-9 (graceful sky-stone arch bridge)
        {345,  58}  // 8: 1-9 -> 1-10 (iron & gold citadel causeway)
    };

    private final GameContext ctx;
    private final List<LevelData> levels = LevelLibrary.allLevels();
    private final int[] poleCounts;
    private final Star[] stars;
    private final FireflyUpgradeOverlay upgradeOverlay = new FireflyUpgradeOverlay();
    private final BufferedImage skyBackdrop;
    private final BufferedImage worldLayer;

    private int selectedIndex;
    private int walkFromIndex;
    private int walkToIndex;
    private double walkProgress = 1.0;
    private double heroX;
    private double heroY;
    private boolean heroFacingLeft;
    private double time;

    public WorldMapState(GameContext ctx) {
        this.ctx = ctx;
        this.selectedIndex = Math.max(0, Math.min(levels.size() - 1, ctx.selectedLevelIndex()));
        this.walkFromIndex = this.selectedIndex;
        this.walkToIndex = this.selectedIndex;

        this.poleCounts = new int[levels.size()];
        for (int i = 0; i < levels.size(); i++) {
            poleCounts[i] = new TileMap(levels.get(i)).createLightPoles().size();
        }

        // Crisp twinkling stars concentrated in the upper-right starlit sky biome (x = 185..394)
        Random rng = new Random(91L);
        this.stars = new Star[24];
        for (int i = 0; i < stars.length; i++) {
            stars[i] = new Star(
                185 + rng.nextInt(GameContext.LOGICAL_WIDTH - 193),
                20 + rng.nextInt(54),
                rng.nextDouble() * Math.PI * 2,
                (i % 5 == 0)
            );
        }

        int w = GameContext.LOGICAL_WIDTH;
        int h = GameContext.LOGICAL_HEIGHT;
        this.skyBackdrop = bakeSkyBackdrop(w, h);
        this.worldLayer = bakeWorldLayer(w, h);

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
            if (Math.abs(next - selectedIndex) == 1 && walkProgress >= 0.99) {
                walkFromIndex = selectedIndex;
                walkToIndex = next;
                walkProgress = 0.0;
            } else {
                walkFromIndex = next;
                walkToIndex = next;
                walkProgress = 1.0;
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

        // Hero walks directly along the continuous pixel-art pathway when moving between adjacent stages
        if (walkProgress < 1.0 && Math.abs(walkToIndex - walkFromIndex) == 1) {
            int seg = Math.min(walkFromIndex, walkToIndex);
            boolean forward = walkToIndex > walkFromIndex;
            walkProgress = Math.min(1.0, walkProgress + dt * 3.0);
            double t = forward ? walkProgress : (1.0 - walkProgress);
            double[] pt = evalPathSegment(seg, t);
            heroX = pt[0];
            heroY = pt[1];
        } else {
            MapNode target = nodeFor(selectedIndex);
            double dx = target.x() - heroX;
            double dy = target.y() - heroY;
            double dist = Math.hypot(dx, dy);
            double walkSpeed = 220.0;
            if (dist <= walkSpeed * dt) {
                heroX = target.x();
                heroY = target.y();
            } else {
                heroX += (dx / dist) * walkSpeed * dt;
                heroY += (dy / dist) * walkSpeed * dt;
            }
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

        // 1. Calm morning-to-twilight pixel-art sky, sun, crescent moon & distant hills
        g.drawImage(skyBackdrop, 0, 0, null);

        // 2. Subtle animated stars & calm stepped pixel clouds drifting behind the islands
        renderAnimatedSky(g, w);

        // 3. Clean flat-shaded biomes, sculpted islands, landmarks & continuous pixel-art pathway
        g.drawImage(worldLayer, 0, 0, null);

        // 4. Gentle living details (waves, waterfall, gliding raft, sky platform, fireflies)
        renderAnimatedWorldDetails(g);

        // 5. Crisp beveled pixel stage pedestals & hero avatar
        renderStageNodePedestals(g);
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

    // =========================================================================
    //  1. CALM PIXEL-ART SKY BACKDROP (Sunlit Morning Left -> Starlit Right)
    // =========================================================================

    private static BufferedImage bakeSkyBackdrop(int w, int h) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);

        // Clean 2D storybook sky: sunlit sky on the left smoothly deepening to starlit twilight on the upper-right
        Color sunTop = new Color(0x45B6FE);
        Color sunMid = new Color(0x8BE4FF);
        Color sunBot = new Color(0xFFF1C2);

        Color nightTop = new Color(0x162459);
        Color nightMid = new Color(0x3665B8);
        Color nightBot = new Color(0xB8E6F5);

        for (int y = 16; y < h; y++) {
            double vy = (y - 16.0) / (h - 16.0);
            Color dayCol = (vy < 0.58)
                ? lerpColor(sunTop, sunMid, vy / 0.58)
                : lerpColor(sunMid, sunBot, (vy - 0.58) / 0.42);
            Color twiCol = (vy < 0.58)
                ? lerpColor(nightTop, nightMid, vy / 0.58)
                : lerpColor(nightMid, nightBot, (vy - 0.58) / 0.42);

            for (int x = 0; x < w; x++) {
                double vx = Math.max(0.0, Math.min(1.0, (x - 125.0 - (y - 16.0) * 0.40) / 235.0));
                // Smoothstep curve for silky twilight transition with zero diagonal banding!
                double s = vx * vx * (3.0 - 2.0 * vx);
                img.setRGB(x, y, lerpColor(dayCol, twiCol, s).getRGB());
            }
        }

        // Cozy pixel-art morning Sun over the sunlit forest (upper-left)
        drawPixelSun(img, 42, 42);

        // Crisp pixel-art Crescent Moon over the Starlit Summit (upper-right)
        drawPixelMoon(img, 292, 34);

        // Clean distant rolling mountain silhouette along the horizon (smoothly fading out over the sea)
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        for (int x = 0; x < 235; x++) {
            double fade = (x < 130) ? 0.0 : (x - 130) / 105.0;
            double hill = Math.sin(x * 0.025) * 9.0 + Math.cos(x * 0.052 + 0.6) * 4.0;
            int topY = (int) Math.round(112.0 + hill * (1.0 - fade * 0.7) + fade * fade * 34.0);
            topY = (topY / 2) * 2;
            if (topY < 148) {
                g.setColor(new Color(0x64BF9B));
                g.fillRect(x, topY, 1, 150 - topY);
            }
        }
        // Soft mid-distance treeline hills behind the woodland peninsula
        for (int x = 0; x < 175; x++) {
            double fade = (x < 95) ? 0.0 : (x - 95) / 80.0;
            double hill = Math.sin(x * 0.036 + 1.2) * 6.0;
            int topY = (int) Math.round(124.0 + hill * (1.0 - fade * 0.6) + fade * fade * 26.0);
            topY = (topY / 2) * 2;
            if (topY < 150) {
                g.setColor(new Color(0x46A47E));
                g.fillRect(x, topY, 1, 152 - topY);
            }
        }
        g.dispose();
        return img;
    }

    private static void drawPixelSun(BufferedImage img, int cx, int cy) {
        for (int dy = -16; dy <= 16; dy++) {
            for (int dx = -16; dx <= 16; dx++) {
                int x = cx + dx, y = cy + dy;
                if (x < 0 || x >= img.getWidth() || y < 17 || y >= img.getHeight()) continue;
                int d2 = dx * dx + dy * dy;
                if (d2 <= 64) {
                    img.setRGB(x, y, Palette.SUN_CORE.getRGB());
                } else if (d2 <= 144) {
                    blendPixel(img, x, y, new Color(255, 248, 195, 70));
                } else if (d2 <= 256 && ((x + y) & 1) == 0) {
                    blendPixel(img, x, y, new Color(255, 248, 195, 34));
                }
            }
        }
    }

    private static void drawPixelMoon(BufferedImage img, int cx, int cy) {
        for (int dy = -12; dy <= 12; dy++) {
            for (int dx = -12; dx <= 12; dx++) {
                int x = cx + dx, y = cy + dy;
                if (x < 0 || x >= img.getWidth() || y < 17 || y >= img.getHeight()) continue;
                int d2 = dx * dx + dy * dy;
                if (d2 <= 144 && d2 > 64 && ((x + y) & 1) == 0) {
                    blendPixel(img, x, y, new Color(255, 248, 200, 32));
                }
                int ox = dx - 3, oy = dy + 1;
                if (d2 <= 49 && (ox * ox + oy * oy) > 36) {
                    img.setRGB(x, y, (dx < -1 ? C_CREAM : C_GOLD_LIGHT).getRGB());
                }
            }
        }
    }

    // =========================================================================
    //  2. CLEAN FLAT-SHADED PIXEL-ART WORLD LAYER (ZERO NOISY STATIC!)
    // =========================================================================

    private static BufferedImage bakeWorldLayer(int w, int h) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);

        // 1. Calm Lagoon Sea (clean flat bands, sunlit horizon, shallow turquoise rings — zero pixel static!)
        drawCleanLagoonSea(img, w, h);

        // 2. Clean 3/4 Top-Down Lush Emerald Forest Peninsula (1-1, 1-2, 1-3) with crisp thin southern cliff rim!
        drawCleanForestPeninsula(img);

        // 3. Clean Sea Atoll (1-5) & sturdy Timber Pier (1-4)
        drawCleanSeaAtoll(img, 186, 146, 36, 16);
        drawLagoonPierDock(g, 142, 158);

        // 4. Clean, well-spaced Woodland & Lagoon Landmarks (plenty of breathing room!)
        drawMiniCabin(g, 10, 126);
        drawPixelOakTree(g, 38, 118);
        drawPixelPineTree(g, 74, 118);
        drawPixelPineTree(g, 87, 126);
        drawMiniBush(g, 42, 154);
        drawMiniBush(g, 66, 144);
        drawPixelLilypad(g, 92, 174, true);
        drawPixelLilypad(g, 118, 178, false);
        drawMiniLightPole(g, 172, 134);

        // 5. Five Clean Sculpted Floating Sky Islands climbing in a graceful, calm skyward arc!
        drawCleanFloatingIsland(img, 224, 124, 38, 16, false); // 1-6 Skyward Shoals
        drawCleanFloatingIsland(img, 260, 106, 40, 17, false); // 1-7 Sky Islands
        drawCleanFloatingIsland(img, 296,  90, 38, 16, false); // 1-8 Windward Isles
        drawCleanFloatingIsland(img, 328,  70, 38, 16, false); // 1-9 Starlit Summit
        drawCleanFloatingIsland(img, 368,  50, 52, 18, true);  // 1-10 Clockwork Citadel

        // One iconic, uncluttered landmark on the open left-crest of each sky island (completely clear of the rising sky-bridge!)
        drawMiniStoneRuin(g, 242, 92);          // 1-7 Sky Islands stone ruin
        drawPixelPineTree(g, 282, 91);          // 1-8 Windward pine
        drawMiniCrystalCluster(g, 313, 58);     // 1-9 Starlit amethyst crystals
        drawPixelClockworkCitadel(g, 372, 26);  // 1-10 Clockwork Iron Citadel!

        // 6. One Unbroken, Short-Span, Biome-Adapted Continuous Pixel-Art Pathway!
        drawContinuousPixelPathways(img);

        g.dispose();
        return img;
    }

    /** Clean, calm 2-tone turquoise lagoon — zero noisy dots! */
    private static void drawCleanLagoonSea(BufferedImage img, int w, int h) {
        int seaTop = 144;
        for (int y = seaTop; y < h; y++) {
            for (int x = 76; x < w; x++) {
                // Soft shallow turquoise halo near horizon, coastline, atoll & waterfall
                boolean shallow = (y < seaTop + 10)
                    || (x < 126 && y < 182)
                    || Math.hypot((x - 186) * 0.85, (y - 155) * 1.8) < 28
                    || Math.hypot((x - 236) * 0.90, (y - 148) * 1.9) < 18;
                Color c = shallow ? C_WATER_SHAL : ((y > 176) ? C_WATER_DEEP : C_WATER_MID);
                img.setRGB(x, y, c.getRGB());
            }
        }
        // Crisp sunlit horizon shimmer edge
        for (int x = 86; x < w; x++) {
            img.setRGB(x, seaTop, C_WATER_FOAM.getRGB());
            if ((x % 14) < 5) {
                img.setRGB(x, seaTop, C_CREAM.getRGB());
            }
        }
    }

    /**
     * Clean 3/4 top-down Forest Peninsula (1-1, 1-2, 1-3):
     * Lush flat-shaded green meadow surface with gentle hill contour bands and a crisp
     * thin brown cliff lip ONLY along the southern shoreline (NOT a huge speckled dirt wall!).
     */
    private static void drawCleanForestPeninsula(BufferedImage img) {
        int h = img.getHeight();

        // Peninsula spans x = 0..114 cleanly
        int[] topEdge = new int[116];
        int[] cliffTop = new int[116];
        int[] shoreBot = new int[116];

        for (int x = 0; x < 116; x++) {
            // Upper treeline edge: rises over 1-2 Firefly Hill (x~58), slopes down to 1-3 cove (x~96)
            double hill = Math.exp(-Math.pow((x - 60.0) / 30.0, 2)) * 28.0;
            double capeDrop = (x > 80) ? Math.pow((x - 80.0) / 36.0, 2) * 16.0 : 0.0;
            topEdge[x] = (int) Math.round(134.0 - hill + capeDrop);

            // Southern shoreline edge: sweeps smoothly below the bottom of the screen with zero vertical seam!
            if (x < 34) {
                shoreBot[x] = h - 1;
                cliffTop[x] = h - 1;
            } else {
                double t = (x - 34.0) / 82.0;
                int shore = (int) Math.round(223.0 - t * 60.0 + Math.sin(t * Math.PI) * 6.0);
                shoreBot[x] = Math.min(h - 1, Math.max(topEdge[x] + 10, shore));
                cliffTop[x] = Math.max(topEdge[x] + 5, shoreBot[x] - 6);
            }
        }

        // Shoreline foam collar in the water right under the peninsula coast
        for (int x = 34; x < 116; x++) {
            int y = shoreBot[x];
            if (y + 1 < h) img.setRGB(x, y + 1, C_WATER_FOAM.getRGB());
            if (y + 2 < h && ((x / 4) % 2 == 0)) img.setRGB(x, y + 2, C_CREAM.getRGB());
        }

        // Paint lush clean green meadow + subtle hill terrace contour + thin brown coastal cliff rim
        for (int x = 0; x < 116; x++) {
            int top = topEdge[x];
            int cTop = cliffTop[x];
            int bot = shoreBot[x];

            for (int y = top; y <= bot; y++) {
                if (y == top || (x == 115) || (x >= 34 && y == bot)) {
                    img.setRGB(x, y, C_OUTLINE.getRGB());
                } else if (y == top + 1) {
                    img.setRGB(x, y, C_GRASS_HI.getRGB());
                } else if (y < cTop) {
                    // Clean emerald meadow with a single gentle hill-contour band around 1-2!
                    int contourY = (int) Math.round(140.0 - Math.exp(-Math.pow((x - 58.0) / 28.0, 2)) * 11.0);
                    Color c;
                    if (y < contourY) {
                        c = (y == contourY - 1) ? C_GRASS_HI : C_GRASS;
                    } else if (y == contourY) {
                        c = C_GRASS_SHADE;
                    } else {
                        c = (y < contourY + 14) ? C_GRASS_MID : C_GRASS;
                    }
                    // Tiny occasional meadow flowers (sparse & charming, never noisy!)
                    if ((x == 16 && y == 148) || (x == 50 && y == 168) || (x == 76 && y == 156)) {
                        c = C_FLOWER_PINK;
                    } else if ((x == 34 && y == 172) || (x == 84 && y == 146)) {
                        c = C_GOLD;
                    }
                    img.setRGB(x, y, c.getRGB());
                } else if (y == cTop) {
                    img.setRGB(x, y, C_GRASS_SHADE.getRGB());
                } else {
                    // Clean 5px flat-shaded earth cliff rim along the coast
                    int d = y - cTop;
                    boolean seam = ((x + 3) % 10 == 0);
                    Color c = (d <= 2) ? (seam ? C_DIRT_SHADE : C_DIRT_HI)
                        : (d <= 4 ? C_DIRT : C_DIRT_SHADE);
                    img.setRGB(x, y, c.getRGB());
                }
            }
        }
    }

    /** Clean flat-shaded grassy Sea Atoll for Stage 1-5 with white shoreline foam collar. */
    private static void drawCleanSeaAtoll(BufferedImage img, int cx, int topY, int width, int height) {
        int halfW = width / 2;
        int left = cx - halfW;
        boolean[][] mask = new boolean[height + 4][width + 4];
        int[] colTop = new int[width];

        for (int lx = 0; lx < width; lx++) {
            double nx = (lx - halfW) / (double) halfW;
            int tOff = (int) Math.round(nx * nx * 3.0);
            int bOff = height - (int) Math.round(nx * nx * 4.0);
            colTop[lx] = tOff;
            for (int ly = tOff; ly <= bOff; ly++) {
                mask[ly + 1][lx + 1] = true;
            }
        }

        // Crisp water foam ring
        for (int ly = 0; ly <= height; ly++) {
            for (int lx = 0; lx < width; lx++) {
                if (!mask[ly + 1][lx + 1]) continue;
                if (!mask[ly + 2][lx + 1]) {
                    setPx(img, left + lx, topY + ly + 1, C_WATER_FOAM);
                    if (((left + lx) / 3) % 2 == 0) setPx(img, left + lx, topY + ly + 2, C_CREAM);
                }
            }
        }

        for (int ly = 0; ly <= height; ly++) {
            for (int lx = 0; lx < width; lx++) {
                if (!mask[ly + 1][lx + 1]) continue;
                boolean edge = !mask[ly][lx + 1] || !mask[ly + 2][lx + 1]
                    || !mask[ly + 1][lx] || !mask[ly + 1][lx + 2];
                int x = left + lx, y = topY + ly;
                if (edge) {
                    setPx(img, x, y, C_OUTLINE);
                } else {
                    int dTop = ly - colTop[lx];
                    if (dTop == 1) setPx(img, x, y, C_GRASS_HI);
                    else if (dTop <= 6) setPx(img, x, y, C_GRASS);
                    else if (dTop == 7) setPx(img, x, y, C_GRASS_SHADE);
                    else if (dTop <= 10) setPx(img, x, y, C_DIRT);
                    else setPx(img, x, y, C_DIRT_SHADE);
                }
            }
        }
    }

    /**
     * Clean, bold, sculpted pixel-art Floating Island (flat-shaded facets, zero messy static!).
     * Smooth grass plateau on top + clean 2-tone sculpted earth/obsidian underside!
     */
    private static void drawCleanFloatingIsland(BufferedImage img, int cx, int topY, int width, int depth, boolean citadel) {
        int left = cx - width / 2;
        int pad = 2;
        boolean[][] mask = new boolean[depth + pad * 2][width + pad * 2];
        int[] colTop = new int[width];
        int[] colBot = new int[width];

        for (int lx = 0; lx < width; lx++) {
            double nx = (lx - width * 0.5) / (width * 0.5); // -1..1
            double ax = Math.abs(nx);
            int tOff = (ax > 0.90) ? 2 : (ax > 0.78 ? 1 : 0);
            // Smooth sculpted 3-lobe underside (clean stepped chunks, never chaotic noise!)
            double curve = Math.max(0.0, 1.0 - nx * nx);
            double lobe = Math.exp(-Math.pow((nx - 0.05) * 2.8, 2)) * 4.5
                + Math.exp(-Math.pow((nx + 0.50) * 4.2, 2)) * 2.5
                + Math.exp(-Math.pow((nx - 0.52) * 4.2, 2)) * 2.0;
            int bot = (int) Math.round(5.0 + curve * (depth - 9.0) + lobe);
            bot = Math.max(tOff + 4, Math.min(depth - 1, (bot / 2) * 2));
            colTop[lx] = tOff;
            colBot[lx] = bot;
            for (int ly = tOff; ly <= bot; ly++) {
                mask[ly + pad][lx + pad] = true;
            }
        }

        for (int ly = 0; ly < depth; ly++) {
            for (int lx = 0; lx < width; lx++) {
                if (!mask[ly + pad][lx + pad]) continue;
                int x = left + lx, y = topY + ly;
                boolean edge = !mask[ly + pad - 1][lx + pad] || !mask[ly + pad + 1][lx + pad]
                    || !mask[ly + pad][lx + pad - 1] || !mask[ly + pad][lx + pad + 1];
                if (edge) {
                    setPx(img, x, y, C_OUTLINE);
                    continue;
                }
                int dTop = ly - colTop[lx];
                int dBot = colBot[lx] - ly;
                boolean rightSideShade = lx > (width * 3) / 5;
                if (citadel) {
                    if (dTop == 1) setPx(img, x, y, C_STONE_HI);
                    else if (dTop <= 3) setPx(img, x, y, (lx % 6 == 0) ? C_STONE_SHADE : C_STONE);
                    else if (dTop == 4) setPx(img, x, y, C_STONE_DARK);
                    else if (dBot <= 2 || rightSideShade) setPx(img, x, y, C_OBSIDIAN_DK);
                    else setPx(img, x, y, (dTop <= 7 && lx < width / 3) ? C_OBSIDIAN_HI : C_OBSIDIAN);
                } else {
                    int turfH = 5 + ((lx / 4) % 2);
                    if (dTop == 1) setPx(img, x, y, C_GRASS_HI);
                    else if (dTop < turfH) setPx(img, x, y, C_GRASS);
                    else if (dTop == turfH) setPx(img, x, y, C_GRASS_SHADE);
                    else if (dTop == turfH + 1) setPx(img, x, y, C_DIRT_SHADE);
                    else if (dBot <= 2) setPx(img, x, y, C_DIRT_DEEP);
                    else if (rightSideShade) setPx(img, x, y, C_DIRT_SHADE);
                    else setPx(img, x, y, (lx < width / 3 && dTop <= turfH + 4) ? C_DIRT_HI : C_DIRT);
                }
            }
        }
    }

    // =========================================================================
    //  3. CRISP, ICONIC GAMEPLAY LANDMARKS (Clean, Uncluttered, 1:1 Pixel Scale)
    // =========================================================================

    private static void drawLagoonPierDock(Graphics2D g, int cx, int cy) {
        g.setColor(C_OUTLINE);
        g.fillRect(cx - 9, cy + 1, 4, 10);
        g.fillRect(cx + 5, cy + 1, 4, 10);
        g.setColor(C_DIRT_SHADE);
        g.fillRect(cx - 8, cy + 2, 2, 8);
        g.fillRect(cx + 6, cy + 2, 2, 8);
        g.setColor(C_DIRT_HI);
        g.fillRect(cx - 8, cy + 2, 1, 7);
        g.fillRect(cx + 6, cy + 2, 1, 7);

        g.setColor(C_OUTLINE);
        g.fillRect(cx - 11, cy - 2, 22, 8);
        g.setColor(C_DIRT_SHADE);
        g.fillRect(cx - 10, cy + 3, 20, 2);
        g.setColor(C_DIRT);
        g.fillRect(cx - 10, cy - 1, 20, 4);
        g.setColor(C_DIRT_HI);
        for (int px = cx - 9; px <= cx + 7; px += 4) {
            g.fillRect(px, cy - 1, 2, 3);
        }

        g.setColor(C_WATER_FOAM);
        g.fillRect(cx - 11, cy + 11, 7, 1);
        g.fillRect(cx + 4,  cy + 11, 7, 1);
    }

    private static void drawMiniCabin(Graphics2D g, int x, int y) {
        g.setColor(C_OUTLINE);
        g.fillRect(x + 11, y - 3, 4, 6);
        g.fillRect(x + 2, y, 12, 2);
        g.fillRect(x + 1, y + 2, 14, 2);
        g.fillRect(x, y + 4, 16, 3);
        g.fillRect(x + 1, y + 7, 14, 9);

        g.setColor(C_STONE);
        g.fillRect(x + 12, y - 2, 2, 4);
        g.setColor(C_ROOF_RED);
        g.fillRect(x + 3, y + 1, 10, 2);
        g.fillRect(x + 2, y + 3, 12, 2);
        g.setColor(C_ROOF_SHADE);
        g.fillRect(x + 1, y + 5, 14, 1);
        g.setColor(C_DIRT_HI);
        g.fillRect(x + 2, y + 7, 12, 8);
        g.setColor(C_DIRT);
        g.fillRect(x + 2, y + 10, 12, 1);
        g.setColor(C_OUTLINE);
        g.fillRect(x + 3, y + 9, 4, 4);
        g.fillRect(x + 9, y + 9, 4, 6);
        g.setColor(C_GOLD_LIGHT);
        g.fillRect(x + 4, y + 10, 2, 2);
        g.setColor(C_DIRT_SHADE);
        g.fillRect(x + 10, y + 10, 2, 5);
    }

    private static void drawPixelOakTree(Graphics2D g, int cx, int baseY) {
        g.setColor(C_OUTLINE);
        g.fillRect(cx - 2, baseY - 5, 5, 7);
        g.setColor(C_DIRT_SHADE);
        g.fillRect(cx - 1, baseY - 4, 3, 5);
        g.setColor(C_DIRT_HI);
        g.fillRect(cx - 1, baseY - 4, 1, 4);

        int cy = baseY - 10;
        g.setColor(C_OUTLINE);
        g.fillRect(cx - 6, cy - 5, 13, 11);
        g.fillRect(cx - 7, cy - 3, 15, 7);
        g.setColor(C_GRASS_DEEP);
        g.fillRect(cx - 6, cy - 2, 13, 6);
        g.setColor(C_GRASS_SHADE);
        g.fillRect(cx - 6, cy - 3, 13, 6);
        g.setColor(C_GRASS);
        g.fillRect(cx - 5, cy - 4, 11, 5);
        g.setColor(C_GRASS_HI);
        g.fillRect(cx - 4, cy - 4, 5, 2);
    }

    private static void drawPixelPineTree(Graphics2D g, int cx, int baseY) {
        g.setColor(C_OUTLINE);
        g.fillRect(cx - 2, baseY - 2, 4, 4);
        g.setColor(C_DIRT_SHADE);
        g.fillRect(cx - 1, baseY - 2, 2, 3);

        int[][] tiers = {
            {-5, -5, 11, 4},
            {-4, -9,  9, 4},
            {-2, -13, 5, 4},
            {-1, -15, 3, 2}
        };
        g.setColor(C_OUTLINE);
        for (int[] t : tiers) g.fillRect(cx + t[0] - 1, baseY + t[1] - 1, t[2] + 2, t[3] + 2);
        g.setColor(C_GRASS_DEEP);
        for (int[] t : tiers) g.fillRect(cx + t[0], baseY + t[1], t[2], t[3]);
        g.setColor(C_GRASS_SHADE);
        for (int[] t : tiers) g.fillRect(cx + t[0], baseY + t[1], Math.max(1, t[2] - 2), Math.max(1, t[3] - 1));
        g.setColor(C_GRASS);
        g.fillRect(cx - 4, baseY - 5, 4, 2);
        g.fillRect(cx - 3, baseY - 9, 3, 2);
        g.fillRect(cx - 1, baseY - 13, 2, 2);
    }

    private static void drawMiniBush(Graphics2D g, int x, int y) {
        g.setColor(C_OUTLINE);
        g.fillRect(x + 1, y, 7, 6);
        g.fillRect(x, y + 1, 9, 4);
        g.setColor(C_GRASS_SHADE);
        g.fillRect(x + 1, y + 2, 7, 3);
        g.setColor(C_GRASS);
        g.fillRect(x + 1, y + 1, 7, 2);
        g.setColor(C_GRASS_HI);
        g.fillRect(x + 2, y + 1, 2, 1);
        g.setColor(C_FLOWER_PINK);
        g.fillRect(x + 5, y + 2, 1, 1);
    }

    private static void drawPixelLilypad(Graphics2D g, int x, int y, boolean flower) {
        g.setColor(C_OUTLINE);
        g.fillRect(x + 1, y, 9, 5);
        g.fillRect(x, y + 1, 11, 3);
        g.setColor(C_GRASS_SHADE);
        g.fillRect(x + 1, y + 2, 9, 2);
        g.setColor(C_GRASS);
        g.fillRect(x + 1, y + 1, 9, 2);
        g.setColor(C_GRASS_HI);
        g.fillRect(x + 2, y + 1, 3, 1);
        g.setColor(C_WATER_MID);
        g.fillRect(x + 8, y + 2, 3, 1);
        if (flower) {
            g.setColor(C_OUTLINE);
            g.fillRect(x + 3, y - 2, 4, 3);
            g.setColor(C_FLOWER_PINK);
            g.fillRect(x + 4, y - 1, 2, 2);
            g.setColor(C_GOLD_LIGHT);
            g.fillRect(x + 4, y - 1, 1, 1);
        }
    }

    private static void drawMiniLightPole(Graphics2D g, int x, int y) {
        g.setColor(C_OUTLINE);
        g.fillRect(x + 1, y + 4, 3, 10);
        g.fillRect(x, y, 5, 5);
        g.setColor(C_STONE_SHADE);
        g.fillRect(x + 2, y + 5, 1, 8);
        g.setColor(C_GOLD);
        g.fillRect(x + 1, y + 1, 3, 3);
        g.setColor(C_CREAM);
        g.fillRect(x + 2, y + 2, 1, 1);
    }

    private static void drawMiniStoneRuin(Graphics2D g, int x, int y) {
        g.setColor(C_OUTLINE);
        g.fillRect(x, y, 10, 15);
        g.fillRect(x - 1, y, 12, 4);
        g.setColor(C_STONE);
        g.fillRect(x + 1, y + 1, 8, 13);
        g.setColor(C_STONE_HI);
        g.fillRect(x, y + 1, 10, 2);
        g.setColor(C_STONE_SHADE);
        g.fillRect(x + 1, y + 5, 8, 1);
        g.fillRect(x + 1, y + 10, 8, 1);
        g.setColor(C_GRASS);
        g.fillRect(x + 1, y + 1, 3, 4);
        g.setColor(C_GRASS_HI);
        g.fillRect(x + 1, y + 1, 2, 1);
    }

    private static void drawMiniCrystalCluster(Graphics2D g, int x, int y) {
        g.setColor(C_OUTLINE);
        g.fillRect(x + 2, y, 5, 13);
        g.fillRect(x, y + 4, 4, 9);
        g.fillRect(x + 6, y + 5, 4, 8);
        g.setColor(C_CRYSTAL);
        g.fillRect(x + 3, y + 1, 3, 11);
        g.setColor(C_CRYSTAL_HI);
        g.fillRect(x + 3, y + 2, 1, 6);
        g.setColor(C_CRYSTAL_DK);
        g.fillRect(x + 1, y + 5, 2, 7);
        g.fillRect(x + 7, y + 6, 2, 6);
    }

    private static void drawPixelClockworkCitadel(Graphics2D g, int x, int y) {
        // Clean iconic iron citadel fortress with twin turrets, crimson Boss core & golden crown!
        g.setColor(C_OUTLINE);
        g.fillRect(x, y + 4, 21, 21);
        g.fillRect(x - 2, y + 1, 6, 24);
        g.fillRect(x + 17, y + 1, 6, 24);
        g.fillRect(x + 6, y + 2, 3, 4);
        g.fillRect(x + 12, y + 2, 3, 4);

        g.setColor(C_STONE_SHADE);
        g.fillRect(x + 1, y + 5, 19, 19);
        g.setColor(C_STONE);
        g.fillRect(x - 1, y + 2, 4, 22);
        g.fillRect(x + 18, y + 2, 4, 22);
        g.fillRect(x + 4, y + 5, 13, 19);
        g.setColor(C_STONE_HI);
        g.fillRect(x - 1, y + 2, 4, 2);
        g.fillRect(x + 18, y + 2, 4, 2);
        g.fillRect(x + 7, y + 3, 1, 2);
        g.fillRect(x + 13, y + 3, 1, 2);

        // Glowing crimson Boss core window
        g.setColor(C_OUTLINE);
        g.fillRect(x + 8, y + 8, 5, 5);
        g.setColor(C_ROOF_RED);
        g.fillRect(x + 9, y + 9, 3, 3);
        g.setColor(C_GOLD_LIGHT);
        g.fillRect(x + 10, y + 10, 1, 1);

        // Iron-grate gate
        g.setColor(C_OUTLINE);
        g.fillRect(x + 7, y + 16, 7, 8);
        g.setColor(C_OBSIDIAN_DK);
        g.fillRect(x + 8, y + 17, 5, 7);
        g.setColor(C_STONE_HI);
        g.fillRect(x + 9, y + 17, 1, 7);
        g.fillRect(x + 11, y + 17, 1, 7);

        // Golden royal crown
        int cx = x + 6;
        int cy = y - 3;
        g.setColor(C_OUTLINE);
        g.fillRect(cx, cy + 2, 9, 4);
        g.fillRect(cx, cy, 2, 3);
        g.fillRect(cx + 3, cy - 1, 3, 4);
        g.fillRect(cx + 7, cy, 2, 3);
        g.setColor(C_GOLD);
        g.fillRect(cx + 1, cy + 3, 7, 2);
        g.fillRect(cx + 1, cy + 1, 1, 2);
        g.fillRect(cx + 4, cy, 1, 3);
        g.fillRect(cx + 7, cy + 1, 1, 2);
    }

    // =========================================================================
    //  4. CLEAN CONTINUOUS PIXEL-ART PATHWAY (Short Natural Spans, ZERO Dots!)
    // =========================================================================

    private static double[] evalPathSegment(int seg, double t) {
        MapNode a = NODES[seg];
        MapNode b = NODES[seg + 1];
        double cx = PATH_CTRL[seg][0];
        double cy = PATH_CTRL[seg][1];
        double omt = 1.0 - t;
        return new double[]{
            omt * omt * a.x() + 2.0 * omt * t * cx + t * t * b.x(),
            omt * omt * a.y() + 2.0 * omt * t * cy + t * t * b.y()
        };
    }

    private static void drawContinuousPixelPathways(BufferedImage img) {
        // Pass A: Clean wooden boardwalk support pilings in Lagoon (seg 2..3 only)
        for (int seg = 2; seg <= 3; seg++) {
            MapNode a = NODES[seg];
            MapNode b = NODES[seg + 1];
            int samples = Math.max(40, (int) (Math.hypot(b.x() - a.x(), b.y() - a.y()) * 3.0));
            int lastX = -999, lastY = -999, stepLen = 0;
            for (int s = 0; s <= samples; s++) {
                double[] pt = evalPathSegment(seg, (double) s / samples);
                int px = (int) Math.round(pt[0]);
                int py = (int) Math.round(pt[1]);
                if (px == lastX && py == lastY) continue;
                lastX = px;
                lastY = py;
                stepLen++;
                if (stepLen > 7 && stepLen % 14 == 0) {
                    for (int dy = 2; dy <= 7; dy++) {
                        setPx(img, px - 1, py + dy, C_OUTLINE);
                        setPx(img, px,     py + dy, C_DIRT_SHADE);
                        setPx(img, px + 1, py + dy, C_DIRT_HI);
                        setPx(img, px + 2, py + dy, C_OUTLINE);
                    }
                    setPx(img, px - 2, py + 8, C_WATER_FOAM);
                    setPx(img, px - 1, py + 8, C_CREAM);
                    setPx(img, px,     py + 8, C_WATER_FOAM);
                    setPx(img, px + 1, py + 8, C_CREAM);
                    setPx(img, px + 2, py + 8, C_WATER_FOAM);
                }
            }
        }

        // Pass B: Crisp unbroken #2B1B2E dark plum 5px outer pathway ribbon
        for (int seg = 0; seg < NODES.length - 1; seg++) {
            MapNode a = NODES[seg];
            MapNode b = NODES[seg + 1];
            int samples = Math.max(40, (int) (Math.hypot(b.x() - a.x(), b.y() - a.y()) * 3.0));
            for (int s = 0; s <= samples; s++) {
                double[] pt = evalPathSegment(seg, (double) s / samples);
                int px = (int) Math.round(pt[0]);
                int py = (int) Math.round(pt[1]);
                for (int dy = -2; dy <= 2; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        if (Math.abs(dx) == 1 && Math.abs(dy) == 2) continue;
                        setPx(img, px + dx, py + dy, C_OUTLINE);
                    }
                }
            }
        }

        // Pass C: Clean 3px inner biome road / boardwalk / sky-stone / citadel deck
        for (int seg = 0; seg < NODES.length - 1; seg++) {
            MapNode a = NODES[seg];
            MapNode b = NODES[seg + 1];
            int samples = Math.max(40, (int) (Math.hypot(b.x() - a.x(), b.y() - a.y()) * 3.0));
            int lastX = -999, lastY = -999, stepLen = 0;
            for (int s = 0; s <= samples; s++) {
                double[] pt = evalPathSegment(seg, (double) s / samples);
                int px = (int) Math.round(pt[0]);
                int py = (int) Math.round(pt[1]);
                if (px == lastX && py == lastY) continue;
                lastX = px;
                lastY = py;
                stepLen++;

                Color topC, midC, botC;
                if (seg <= 1) {
                    // Clean sunlit woodland footpath
                    boolean cobble = (stepLen % 5 == 0);
                    topC = cobble ? C_PATH_MID : C_PATH_LIGHT;
                    midC = cobble ? C_PATH_SHADE : C_PATH_MID;
                    botC = C_PATH_SHADE;
                } else if (seg <= 3) {
                    // Lagoon timber plank boardwalk
                    boolean gap = (stepLen % 4 == 0);
                    topC = gap ? C_DIRT_SHADE : C_DIRT_HI;
                    midC = gap ? C_DIRT_DEEP : C_DIRT;
                    botC = C_DIRT_SHADE;
                } else if (seg <= 7) {
                    // Clean carved pale sky-stone bridge
                    boolean joint = (stepLen % 5 == 0);
                    topC = joint ? C_STONE : C_CREAM;
                    midC = joint ? C_STONE_SHADE : C_STONE_HI;
                    botC = C_STONE_SHADE;
                } else {
                    // Riveted iron & gold Citadel bridge
                    boolean rivet = (stepLen % 5 == 0);
                    topC = rivet ? C_GOLD : C_STONE_HI;
                    midC = C_STONE;
                    botC = C_OBSIDIAN;
                }
                setPx(img, px, py - 1, topC);
                setPx(img, px, py,     midC);
                setPx(img, px, py + 1, botC);
            }
        }
    }

    // =========================================================================
    //  5. SUBTLE ANIMATED ATMOSPHERE (Calm, Uncluttered Living Details)
    // =========================================================================

    private void renderAnimatedSky(Graphics2D g, int w) {
        // Twinkling stars in the upper-right starlit sky
        for (Star s : stars) {
            double twinkle = 0.45 + 0.55 * Math.sin(time * 2.5 + s.phase());
            int alpha = Math.max(40, Math.min(240, (int) (230 * twinkle)));
            g.setColor(new Color(255, 250, 215, alpha));
            g.fillRect(s.x(), s.y(), 1, 1);
            if (s.cross() && twinkle > 0.75) {
                g.setColor(new Color(195, 238, 255, alpha / 2));
                g.fillRect(s.x() - 1, s.y(), 3, 1);
                g.fillRect(s.x(), s.y() - 1, 1, 3);
            }
        }

        // Just 4 calm, clean stepped pixel clouds drifting smoothly behind the islands!
        int drift = (int) ((time * 3.0) % 120);
        drawPixelCloud(g, ((26 + drift) % (w + 60)) - 40, 62, 34);
        drawPixelCloud(g, ((152 + drift) % (w + 60)) - 40, 88, 38);
        drawPixelCloud(g, ((278 + drift) % (w + 60)) - 40, 50, 28);
        drawPixelCloud(g, ((364 + drift) % (w + 60)) - 40, 100, 30);
    }

    private static void drawPixelCloud(Graphics2D g, int x, int y, int width) {
        g.setColor(Palette.CLOUD_SHADE);
        g.fillRect(x + 2, y + 5, width - 2, 4);
        g.setColor(Palette.CLOUD_LIGHT);
        g.fillRect(x, y + 3, width, 4);
        g.fillRect(x + 5, y, Math.max(8, width / 2 - 2), 4);
        g.fillRect(x + width / 2, y + 1, Math.max(6, width / 3), 3);
    }

    private void renderAnimatedWorldDetails(Graphics2D g) {
        // Gentle fireflies floating over 1-2 Firefly Canopy
        for (int i = 0; i < 4; i++) {
            int fx = 46 + i * 11 + (int) Math.round(Math.sin(time * 2.2 + i * 1.6) * 2.5);
            int fy = 104 + (i % 2) * 7 + (int) Math.round(Math.cos(time * 2.5 + i) * 2.0);
            g.setColor(new Color(238, 255, 110, 80));
            g.fillRect(fx - 1, fy - 1, 3, 3);
            g.setColor(Palette.FIREFLY_CORE);
            g.fillRect(fx, fy, 1, 1);
        }

        // Subtle animated horizontal lagoon wave glints (clean & calm!)
        int shift = (int) Math.round(Math.sin(time * 2.4) * 3.0);
        int[][] waves = {
            {136, 178, 10}, {214, 162, 12}, {268, 172, 10}, {326, 158, 12}, {360, 176, 10}
        };
        for (int i = 0; i < waves.length; i++) {
            int wx = waves[i][0] + ((i % 2 == 0) ? shift : -shift);
            int wy = waves[i][1];
            int wl = waves[i][2];
            g.setColor(C_WATER_FOAM);
            g.fillRect(wx, wy, wl, 1);
            g.setColor(C_CREAM);
            g.fillRect(wx + 2, wy, 3, 1);
        }

        // Calm mossy raft gently bobbing in Driftwood Rapids (1-4)
        int raftX = 136 + (int) Math.round(Math.sin(time * 2.0) * 9.0);
        int raftY = 148;
        g.setColor(C_OUTLINE);
        g.fillRect(raftX - 1, raftY - 1, 14, 5);
        g.setColor(C_GRASS);
        g.fillRect(raftX, raftY, 12, 2);
        g.setColor(C_DIRT);
        g.fillRect(raftX, raftY + 2, 12, 1);
        g.setColor(C_WATER_FOAM);
        g.fillRect(raftX - 1, raftY + 4, 14, 1);

        // Crisp pixel waterfall pouring from 1-6 Skyward Shoals into the lagoon!
        int wfX = 235, wfTop = 130, wfBot = 147;
        int scroll = (int) (time * 16.0) % 4;
        g.setColor(C_WATER_SHAL);
        g.fillRect(wfX, wfTop, 4, wfBot - wfTop);
        g.setColor(C_WATER_FOAM);
        g.fillRect(wfX + 1, wfTop, 2, wfBot - wfTop);
        g.setColor(C_CREAM);
        for (int wy = wfTop + scroll; wy < wfBot; wy += 4) {
            g.fillRect(wfX + 1, wy, 1, 2);
        }
        int splashW = 8 + ((int) (time * 5.0) % 2) * 2;
        g.setColor(C_WATER_FOAM);
        g.fillRect(wfX + 2 - splashW / 2, wfBot - 1, splashW, 2);
        g.setColor(C_CREAM);
        g.fillRect(wfX + 2 - (splashW - 4) / 2, wfBot - 2, Math.max(2, splashW - 4), 2);
    }

    // =========================================================================
    //  6. CLEAN PIXEL STAGE TILES & HERO AVATAR
    // =========================================================================

    private void renderStageNodePedestals(Graphics2D g) {
        for (int i = 0; i < Math.min(levels.size(), NODES.length); i++) {
            MapNode node = NODES[i];
            boolean selected = (i == selectedIndex);
            boolean cleared = ctx.isLevelCleared(i);
            int nx = node.x();
            int ny = node.y();

            // Animated pixel selection brackets
            if (selected) {
                int p = ((int) (time * 5.0) % 2 == 0) ? 0 : 1;
                g.setColor(C_GOLD_LIGHT);
                g.fillRect(nx - 8 - p, ny - 5 - p, 3, 1);
                g.fillRect(nx - 8 - p, ny - 5 - p, 1, 2);
                g.fillRect(nx + 6 + p, ny - 5 - p, 3, 1);
                g.fillRect(nx + 8 + p, ny - 5 - p, 1, 2);
                g.fillRect(nx - 8 - p, ny + 4 + p, 3, 1);
                g.fillRect(nx - 8 - p, ny + 3 + p, 1, 2);
                g.fillRect(nx + 6 + p, ny + 4 + p, 3, 1);
                g.fillRect(nx + 8 + p, ny + 3 + p, 1, 2);
            }

            // Clean compact 3D pixel stone/gold stage tile (13x8 px)
            g.setColor(C_OUTLINE);
            g.fillRect(nx - 5, ny - 4, 11, 8);
            g.fillRect(nx - 6, ny - 3, 13, 6);

            g.setColor(selected ? C_GOLD_SHADE : C_STONE_SHADE);
            g.fillRect(nx - 5, ny + 1, 11, 2);
            g.setColor(selected ? C_GOLD : C_STONE_HI);
            g.fillRect(nx - 5, ny - 3, 11, 4);

            Color face = selected ? C_GOLD_LIGHT : (cleared ? C_GRASS : node.badgeColor());
            Color faceHi = selected ? C_CREAM : (cleared ? C_GRASS_HI : node.badgeLight());
            Color faceDk = selected ? C_GOLD_SHADE : (cleared ? C_GRASS_SHADE : node.badgeDark());
            g.setColor(faceDk);
            g.fillRect(nx - 3, ny - 1, 7, 3);
            g.setColor(face);
            g.fillRect(nx - 3, ny - 2, 7, 3);
            g.setColor(faceHi);
            g.fillRect(nx - 3, ny - 2, 3, 1);

            if (cleared) {
                g.setColor(C_CREAM);
                g.fillRect(nx, ny - 1, 1, 1);
            }
        }
    }

    private void renderStageNodeLabels(Graphics2D g) {
        g.setFont(BADGE_FONT);
        for (int i = 0; i < Math.min(levels.size(), NODES.length); i++) {
            MapNode node = NODES[i];
            boolean selected = (i == selectedIndex);
            boolean cleared = ctx.isLevelCleared(i);
            String tag = cleared ? (node.shortTag() + "*") : node.shortTag();
            drawCenteredShadow(g, tag, node.x(), node.y() + 12, selected ? Palette.TEXT_GOLD : Palette.TEXT_CREAM);
        }
    }

    private void renderHeroOnMap(Graphics2D g) {
        MapNode target = nodeFor(selectedIndex);
        boolean walking = walkProgress < 1.0 || Math.hypot(target.x() - heroX, target.y() - heroY) > 1.5;
        var heroSprites = ctx.sprites().hero(ctx.heroKind());
        PixelSprite sprite = walking
            ? (((int) (time * 12) % 2 == 0) ? heroSprites.run0() : heroSprites.run1())
            : (((int) (time * 3.2) % 2 == 0) ? heroSprites.idle0() : heroSprites.idle1());

        int hop = walking
            ? (int) Math.abs(Math.sin(time * 16.0) * 3.5)
            : (int) Math.abs(Math.sin(time * 5.0) * 2.5);

        int hx = (int) Math.round(heroX);
        int hy = (int) Math.round(heroY);
        int drawX = hx - 8;
        int drawY = hy - 16 - hop;

        g.setColor(new Color(20, 14, 28, 105));
        g.fillRect(hx - 4, hy - 1, 9, 2);

        g.drawImage(sprite.image(heroFacingLeft), drawX, drawY, null);

        int ay = drawY - 6 + (((int) (time * 5.0) % 2 == 0) ? 0 : 1);
        g.setColor(C_OUTLINE);
        g.fillRect(hx - 3, ay, 7, 2);
        g.fillRect(hx - 2, ay + 2, 5, 1);
        g.fillRect(hx - 1, ay + 3, 3, 1);
        g.fillRect(hx,     ay + 4, 1, 1);
        g.setColor(C_GOLD);
        g.fillRect(hx - 2, ay + 1, 5, 1);
        g.fillRect(hx - 1, ay + 2, 3, 1);
        g.fillRect(hx,     ay + 3, 1, 1);
    }

    // =========================================================================
    //  7. HD TYPOGRAPHY HEADER & STAGE CARD (Pass 2: 1200x672 Crisp Text!)
    // =========================================================================

    private void renderTopHeader(Graphics2D g, int w) {
        g.setColor(Palette.UI_BG);
        g.fillRect(0, 0, w, 16);
        g.setColor(Palette.UI_BORDER);
        g.fillRect(0, 16, w, 1);

        g.setFont(HEADER_FONT);
        drawShadow(g, "ACORN HOP", 6, 11, Palette.TEXT_GOLD);
        g.setFont(SMALL_FONT);
        drawShadow(g, "WORLD MAP", 68, 11, Palette.TEXT_MINT);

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
        Color heroColor = ctx.heroKind() == SpriteBank.HeroKind.FOX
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

        drawShadow(g, level.subtitle(), cardX + 8, cardY + 20, Palette.TEXT_CREAM);

        String prompt = "Arrows/1-9,0: Stage  U: Upgrades  SPACE: Play  M: Sound";
        drawCenteredShadow(g, prompt, w / 2, cardY + 28, Palette.TEXT_MINT);
    }

    private static Color lerpColor(Color a, Color b, double t) {
        int r = (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t);
        int g = (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t);
        int bl = (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t);
        return new Color(Math.max(0, Math.min(255, r)), Math.max(0, Math.min(255, g)), Math.max(0, Math.min(255, bl)));
    }

    private static void setPx(BufferedImage img, int x, int y, Color c) {
        if (x >= 0 && x < img.getWidth() && y >= 17 && y < img.getHeight() - 34) {
            img.setRGB(x, y, c.getRGB());
        }
    }

    private static void blendPixel(BufferedImage img, int x, int y, Color overlay) {
        int bg = img.getRGB(x, y);
        int a = overlay.getAlpha();
        int inv = 255 - a;
        int r = (((bg >> 16) & 0xFF) * inv + overlay.getRed() * a) / 255;
        int gr = (((bg >> 8) & 0xFF) * inv + overlay.getGreen() * a) / 255;
        int b = ((bg & 0xFF) * inv + overlay.getBlue() * a) / 255;
        img.setRGB(x, y, (0xFF << 24) | (r << 16) | (gr << 8) | b);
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
