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
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Random;

/**
 * Handcrafted pixel-art Overworld Map matching the exact tile textures, outlines, and
 * storybook palette of Acorn Hop gameplay. Connects all 10 biomes with a continuous
 * biome-adapted pixel-art pathway (woodland cobble -> lagoon timber boardwalk ->
 * ancient sky-stone & vine causeway -> Clockwork Iron Citadel bridge).
 */
public final class WorldMapState implements GameState {

    private record MapNode(int x, int y, String shortTag, Color badgeColor, Color badgeLight, Color badgeDark) {}
    private record Star(int x, int y, double phase, boolean big) {}

    private static final Font HEADER_FONT = new Font(Font.MONOSPACED, Font.BOLD, 10);
    private static final Font STAGE_FONT = new Font(Font.MONOSPACED, Font.BOLD, 10);
    private static final Font SMALL_FONT = new Font(Font.MONOSPACED, Font.PLAIN, 8);
    private static final Font BADGE_FONT = new Font(Font.MONOSPACED, Font.BOLD, 8);

    // Gameplay SpriteBank palette colors for 100% aesthetic cohesion
    private static final Color C_OUTLINE     = new Color(0x2B1B2E);
    private static final Color C_GRASS_HI    = new Color(0x8CF279);
    private static final Color C_GRASS       = new Color(0x46C956);
    private static final Color C_GRASS_SHADE = new Color(0x248A4B);
    private static final Color C_GRASS_DEEP  = new Color(0x195E3B);
    private static final Color C_DIRT_HI     = new Color(0xC98856);
    private static final Color C_DIRT        = new Color(0x9E603B);
    private static final Color C_DIRT_SHADE  = new Color(0x6E3D26);
    private static final Color C_DIRT_DEEP   = new Color(0x4E2A1B);
    private static final Color C_WATER_FOAM  = new Color(0x88F0FF);
    private static final Color C_WATER_AQUA  = new Color(0x2EC4E6);
    private static final Color C_WATER_DEEP  = new Color(0x1482B8);
    private static final Color C_WATER_ABYSS = new Color(0x0E5C8A);
    private static final Color C_STONE_HI    = new Color(0xC2D4DB);
    private static final Color C_STONE       = new Color(0x8FA3AD);
    private static final Color C_STONE_SHADE = new Color(0x5B6E78);
    private static final Color C_STONE_DARK  = new Color(0x3D4C56);
    private static final Color C_OBSIDIAN    = new Color(0x3D3052);
    private static final Color C_OBSIDIAN_HI = new Color(0x6D5A8A);
    private static final Color C_OBSIDIAN_DK = new Color(0x271E38);
    private static final Color C_FLOWER_PINK = new Color(0xFF6B9D);
    private static final Color C_GOLD        = new Color(0xFFD53D);
    private static final Color C_GOLD_LIGHT  = new Color(0xFFF799);
    private static final Color C_GOLD_SHADE  = new Color(0xD48A18);
    private static final Color C_CREAM       = new Color(0xFFFDF5);
    private static final Color C_SAND        = new Color(0xFFEBC8);
    private static final Color C_SAND_MID    = new Color(0xE0B382);
    private static final Color C_ROOF_RED    = new Color(0xFF4757);
    private static final Color C_ROOF_SHADE  = new Color(0xC02942);
    private static final Color C_CRYSTAL_HI  = new Color(0xE8C2FF);
    private static final Color C_CRYSTAL     = new Color(0xB36BFF);
    private static final Color C_CRYSTAL_DK  = new Color(0x6D28D9);

    // 10 biome nodes climbing from forest -> 4 water stages -> 3 sky stages -> 1-10 Boss Citadel (400x224)
    private static final MapNode[] NODES = {
        new MapNode(36,  160, "1-1",  new Color(0x46C956), new Color(0x8CF279), new Color(0x248A4B)), // Sunlit Glade
        new MapNode(94,  138, "1-2",  new Color(0x4E86D6), new Color(0x8AC0FF), new Color(0x2B4F8F)), // Firefly Canopy
        new MapNode(158, 160, "1-3",  new Color(0x2EC4E6), new Color(0x88F0FF), new Color(0x1482B8)), // Lilypad Lagoon
        new MapNode(224, 162, "1-4",  new Color(0x38D9E8), new Color(0xA6F7FF), new Color(0x188FA6)), // Driftwood Rapids
        new MapNode(292, 158, "1-5",  new Color(0x2498F2), new Color(0x7EC8FF), new Color(0x145BA6)), // Open Atoll
        new MapNode(356, 130, "1-6",  new Color(0x4EE2EC), new Color(0xB4FAFF), new Color(0x1B93A8)), // Skyward Shoals
        new MapNode(278, 100, "1-7",  new Color(0x63C5F2), new Color(0xB5E8FF), new Color(0x2B7CB0)), // Sky Islands
        new MapNode(146,  80, "1-8",  new Color(0x70D6FF), new Color(0xC4EEFF), new Color(0x2E84B8)), // Windward Isles
        new MapNode(228,  58, "1-9",  new Color(0xB36BFF), new Color(0xE8C2FF), new Color(0x6D28D9)), // Starlit Summit
        new MapNode(328,  50, "1-10", new Color(0xFF4769), new Color(0xFF99AC), new Color(0xA81D3A))  // Clockwork Queen Boss!
    };

    // Quadratic Bezier control points (cx, cy) for each of the 9 continuous pathway segments
    private static final int[][] PATH_CTRL = {
        {64,  144}, // 0: 1-1 -> 1-2 (woodland cobblestone up the ridge)
        {128, 144}, // 1: 1-2 -> 1-3 (woodland trail down to lagoon shore)
        {191, 166}, // 2: 1-3 -> 1-4 (lagoon timber boardwalk)
        {258, 164}, // 3: 1-4 -> 1-5 (lagoon timber boardwalk to sea atoll)
        {334, 154}, // 4: 1-5 -> 1-6 (ascending coastal stone-and-timber causeway)
        {324, 108}, // 5: 1-6 -> 1-7 (sky-stone & vine sky-bridge)
        {212,  76}, // 6: 1-7 -> 1-8 (sweeping sky-bridge over gliding shuttle)
        {182,  62}, // 7: 1-8 -> 1-9 (starlit stone causeway)
        {278,  48}  // 8: 1-9 -> 1-10 (iron & obsidian citadel bridge)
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

        Random rng = new Random(77L);
        this.stars = new Star[42];
        for (int i = 0; i < stars.length; i++) {
            stars[i] = new Star(
                6 + rng.nextInt(GameContext.LOGICAL_WIDTH - 12),
                19 + rng.nextInt(60),
                rng.nextDouble() * Math.PI * 2,
                (i % 6 == 0)
            );
        }

        int w = GameContext.LOGICAL_WIDTH;
        int h = GameContext.LOGICAL_HEIGHT;
        this.skyBackdrop = bakeSkyBackdrop(w, h);
        this.worldLayer = bakeWorldLayer(ctx.sprites(), w, h);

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

        // Walk hero smoothly right along the continuous pixel-art pathway when moving between adjacent stages!
        if (walkProgress < 1.0 && Math.abs(walkToIndex - walkFromIndex) == 1) {
            int seg = Math.min(walkFromIndex, walkToIndex);
            boolean forward = walkToIndex > walkFromIndex;
            walkProgress = Math.min(1.0, walkProgress + dt * 2.9);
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

        // 1. Pre-baked stratosphere sky, pixel crescent moon & distant mountain horizon
        g.drawImage(skyBackdrop, 0, 0, null);

        // 2. Live animated sky atmosphere (twinkling stars, aurora & pixel clouds drifting BEHIND islands/trees!)
        renderAnimatedSkyBackdrop(g, w);

        // 3. Pre-baked handcrafted foreground biomes, craggy floating islands, landmarks & continuous pathway
        g.drawImage(worldLayer, 0, 0, null);

        // 4. Live animated foreground details (waterfall, waves, rafts, fireflies, chimney smoke, sky shuttle, cog)
        renderAnimatedForegroundDetails(g);

        // 5. Pixel-art beveled stage pedestals & hero walking along the continuous pathway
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
    //  STATIC PIXEL-ART OVERWORLD BAKERS (Sky Backdrop + Foreground World Layer)
    // =========================================================================

    private static int forestSurfaceY(int x) {
        double y;
        if (x < 56) {
            y = 152.0 - Math.sin(x * 0.08) * 2.0;
        } else if (x < 126) {
            double t = (x - 56) / 70.0;
            y = 151.0 - Math.sin(t * Math.PI) * 21.0;
        } else {
            double t = (x - 126) / 52.0;
            y = 151.0 + t * 8.0 - Math.sin(t * Math.PI) * 3.0;
        }
        return (int) Math.round(y);
    }

    private static BufferedImage bakeSkyBackdrop(int w, int h) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

        // 1. Rich sky gradient (stratosphere indigo -> azure -> warm coastal horizon)
        g.setPaint(new GradientPaint(0, 16, new Color(0x0E1844), 0, 78, new Color(0x285AB8)));
        g.fillRect(0, 16, w, 64);
        g.setPaint(new GradientPaint(0, 78, new Color(0x285AB8), 0, 138, new Color(0x7CD4FA)));
        g.fillRect(0, 78, w, 62);
        g.setPaint(new GradientPaint(0, 138, new Color(0x7CD4FA), 0, h, new Color(0xF6ECC2)));
        g.fillRect(0, 138, w, h - 138);

        // 2. Crisp handcrafted pixel-art crescent moon with dithered pixel halo
        drawPixelCrescentMoon(img, 46, 40);

        // 3. Gently sloped distant pixel-art mountain & pine horizon (no abrupt cliff!)
        drawDistantPixelHorizon(g, w);

        g.dispose();
        return img;
    }

    private static BufferedImage bakeWorldLayer(SpriteBank sprites, int w, int h) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

        // 1. Sparkling Lagoon Sea built from gameplay tileWaterDeep + shallow coastal turquoise
        drawPixelLagoonBase(img, sprites, w, h);

        // 2. Handcrafted Forest Peninsula & Firefly Terrace (exact gameplay tileDirt + lush grass turf + lower terrace!)
        drawPixelForestLandmass(img, sprites);

        // 3. Sea Atoll (1-5) & sturdy wooden Pier Dock (1-4) rising cleanly from the Lagoon
        drawPixelSeaAtoll(img, sprites, 292, 154, 46, 15);
        drawLagoonPierDock(g, 224, 162);

        // 4. Forest Landmarks planted FLUSH on exact forestSurfaceY(x)!
        drawMiniCabin(g, 8, forestSurfaceY(16) - 13);
        drawPixelOakTree(g, 56, forestSurfaceY(56) + 2, false);
        drawPixelPineTree(g, 74, forestSurfaceY(74) + 2, C_GRASS_SHADE, C_GRASS_DEEP);
        drawPixelPineTree(g, 114, forestSurfaceY(114) + 2, C_GRASS_SHADE, C_GRASS_DEEP);
        drawPixelPineTree(g, 131, forestSurfaceY(131) + 2, C_GRASS, C_GRASS_SHADE);
        drawMiniBush(g, 48, forestSurfaceY(52) + 4);
        drawMiniBush(g, 108, forestSurfaceY(112) + 3);
        drawMiniBush(g, 141, forestSurfaceY(145) + 1);
        // Cozy foreground shrubs framing the lower woodland meadow terrace
        drawMiniBush(g, 16, 179);
        drawMiniBush(g, 64, 181);
        drawMiniBush(g, 98, 179);

        // Pixel-art Lilypads with pink lotus blossoms in Lilypad Lagoon (1-3)
        drawPixelLilypad(g, 140, 175, true);
        drawPixelLilypad(g, 178, 172, false);
        drawPixelLilypad(g, 198, 178, true);
        drawPixelLilypad(g, 128, 182, false);

        // Mini pixel Light Pole standing clear on the left edge of Open Atoll (1-5)
        drawMiniLightPole(g, 275, 143);

        // 5. Handcrafted Craggy Pixel-Art Floating Sky Islands (NO flat triangles!)
        drawCraggyFloatingIsland(img, sprites, 356, 126, 54, 20, false, 16);

        drawCraggyFloatingIsland(img, sprites, 278, 96, 62, 22, false, 17);
        drawMiniStoneRuin(g, 295, 81);
        drawMiniBush(g, 254, 90);

        drawCraggyFloatingIsland(img, sprites, 146, 76, 52, 20, false, 18);
        drawPixelPineTree(g, 128, 78, C_GRASS, C_GRASS_SHADE);

        drawCraggyFloatingIsland(img, sprites, 228, 54, 54, 19, false, 19);
        drawMiniCrystalCluster(g, 244, 42);
        drawMiniBush(g, 207, 48);

        drawCraggyFloatingIsland(img, sprites, 336, 46, 76, 22, true, 110);
        drawPixelClockworkCitadel(g, sprites, 344, 24);

        // 6. Continuous Biome-Adapted Pixel-Art Pathway connecting ALL 10 stages (NO dots!)
        drawContinuousPixelPathways(img);

        g.dispose();
        return img;
    }

    /** Crisp pixel-art crescent moon with dithered pixel halo (no smooth vector circles). */
    private static void drawPixelCrescentMoon(BufferedImage img, int cx, int cy) {
        for (int dy = -17; dy <= 17; dy++) {
            for (int dx = -17; dx <= 17; dx++) {
                int x = cx + dx;
                int y = cy + dy;
                if (x < 0 || x >= img.getWidth() || y < 17 || y >= img.getHeight()) continue;
                int d2 = dx * dx + dy * dy;
                // Soft checker-dithered outer halo
                if (d2 <= 289 && d2 > 144) {
                    if (((x + y) & 1) == 0) {
                        blendPixel(img, x, y, new Color(255, 248, 200, 30));
                    }
                } else if (d2 <= 144) {
                    blendPixel(img, x, y, new Color(255, 248, 200, 44));
                }
                // Crisp pixel crescent body
                int ox = dx - 4;
                int oy = dy + 2;
                boolean insideMoon = d2 <= 68;
                boolean insideCut = (ox * ox + oy * oy) <= 52;
                if (insideMoon && !insideCut) {
                    Color c = (dx < -2) ? C_CREAM : C_GOLD_LIGHT;
                    if (dy > 5) c = C_GOLD;
                    img.setRGB(x, y, c.getRGB());
                }
            }
        }
    }

    /** Stepped pixel-art distant woodland mountains tapering smoothly into coastal sea hills. */
    private static void drawDistantPixelHorizon(Graphics2D g, int w) {
        // Far misty sea horizon headland spanning the full width softly
        for (int x = 0; x < w; x++) {
            int seaHill = (int) Math.round(Math.sin(x * 0.018 + 0.5) * 4.0 + Math.cos(x * 0.042) * 2.0);
            int topY = ((140 + seaHill) / 2) * 2;
            g.setColor(new Color(0x63BBD0));
            g.fillRect(x, topY, 1, 152 - topY);
        }

        // Woodland green mountain ridge on the left, sloping gracefully down to sea level at x=196!
        for (int x = 0; x < 198; x++) {
            double fade = (x < 126) ? 0.0 : (x - 126) / 72.0; // Smooth coastal slope
            double ridge = Math.sin(x * 0.028) * 6.0 + Math.cos(x * 0.06 + 1.0) * 3.5;
            int topY = (int) Math.round(126.0 + ridge * (1.0 - fade * 0.6) + fade * fade * 24.0);
            topY = (topY / 2) * 2;
            if (topY < 150) {
                g.setColor(new Color(0x459A84));
                g.fillRect(x, topY, 1, 152 - topY);
            }
        }

        // Distant pixel pine ridge silhouettes tapering cleanly along the left woodland headland
        g.setColor(new Color(0x2F7B64));
        for (int x = 2; x < 160; x += 11) {
            int taper = (x > 120) ? ((x - 120) / 5) : 0;
            int h = Math.max(5, 11 + ((x * 7) % 8) - taper);
            int baseY = 136 + ((x * 3) % 4) + taper * 2;
            g.fillRect(x + 3, baseY - h, 2, 3);
            g.fillRect(x + 2, baseY - h + 3, 4, 3);
            g.fillRect(x + 1, baseY - h + 6, 6, 4);
            g.fillRect(x, baseY - h + 10, 8, Math.max(2, 152 - (baseY - h + 10)));
        }
    }

    /** Full-bleed Lagoon Sea textured directly from SpriteBank.tileWaterDeep + shallow turquoise zones. */
    private static void drawPixelLagoonBase(BufferedImage img, SpriteBank sprites, int w, int h) {
        BufferedImage waterDeep = sprites.tileWaterDeep.image();
        int seaTop = 148;

        for (int y = seaTop; y < h; y++) {
            for (int x = 104; x < w; x++) {
                int argb = waterDeep.getRGB(x & 15, y & 15);
                // Brighter sunlit aqua band near horizon and around shallow bays (1-3, 1-5, 1-6)
                boolean nearTop = (y < seaTop + 9);
                boolean nearAtoll = Math.hypot((x - 292) * 0.85, (y - 160) * 1.9) < 34;
                boolean nearCove = Math.hypot((x - 160) * 0.75, (y - 164) * 1.8) < 38;
                boolean nearReef = Math.hypot((x - 358) * 0.85, (y - 156) * 1.8) < 28;
                if (nearTop || nearAtoll || nearCove || nearReef) {
                    int base = C_WATER_AQUA.getRGB();
                    // Preserve deep water fleck accents gently
                    if ((argb & 0xFFFFFF) == 0x0E5C8A) {
                        base = C_WATER_DEEP.getRGB();
                    } else if ((argb & 0xFFFFFF) == 0x2EC4E6) {
                        base = C_WATER_FOAM.getRGB();
                    }
                    img.setRGB(x, y, base);
                } else {
                    img.setRGB(x, y, argb);
                }
            }
        }

        // Crisp sunlit horizon foam line along the top of the sea
        for (int x = 116; x < w; x++) {
            Color c = ((x / 4) % 3 == 0) ? C_CREAM : C_WATER_FOAM;
            img.setRGB(x, seaTop, c.getRGB());
            img.setRGB(x, seaTop + 1, C_WATER_AQUA.getRGB());
        }
    }

    /**
     * Handcrafted pixel-art Forest Peninsula (1-1) + Firefly Canopy Terrace (1-2) + Lagoon Cove (1-3),
     * textured directly with gameplay tileDirt + overhanging grass turf + wildflowers + dark plum outlines!
     */
    private static void drawPixelForestLandmass(BufferedImage img, SpriteBank sprites) {
        BufferedImage dirt = sprites.tileDirt.image();
        int w = img.getWidth();
        int h = img.getHeight();

        // Compute upper terrain surface height y(x) for x = 0..177 using shared forestSurfaceY(x)
        int[] surfaceY = new int[w];
        for (int x = 0; x < 178; x++) {
            surfaceY[x] = forestSurfaceY(x);
        }

        // Lower coastline boundary: forest peninsula curves naturally into the lagoon around x=116..177
        int[] bottomY = new int[w];
        for (int x = 0; x < 178; x++) {
            if (x < 118) {
                bottomY[x] = h - 1;
            } else {
                double t = (x - 118) / 60.0;
                int shore = (int) Math.round(189 - t * 20 + Math.sin(x * 0.19) * 2.0);
                bottomY[x] = Math.min(h - 1, Math.max(surfaceY[x] + 6, shore));
            }
        }

        // Fill landmass using authentic gameplay tileDirt + grass turf layers
        for (int x = 0; x < 178; x++) {
            int top = surfaceY[x];
            int bot = bottomY[x];
            // Soft shoreline foam halo in the water beneath the cape
            if (x >= 116 && bot + 1 < h) {
                img.setRGB(x, bot + 1, C_WATER_FOAM.getRGB());
                if (bot + 2 < h && ((x / 3) % 2 == 0)) {
                    img.setRGB(x, bot + 2, C_CREAM.getRGB());
                }
            }
            for (int y = top; y <= bot; y++) {
                int depth = y - top;
                int turfDepth = 6 + ((x * 5 + (x / 7)) % 3); // Organic pixel overhanging grass fringe!
                if (y == top) {
                    img.setRGB(x, y, C_OUTLINE.getRGB());
                } else if (depth == 1) {
                    img.setRGB(x, y, C_GRASS_HI.getRGB());
                } else if (depth <= turfDepth - 2) {
                    // Lush meadow interior with tiny flowers & sunlight blades
                    int hash = (x * 37 + y * 17) & 63;
                    Color c = C_GRASS;
                    if (hash == 3) c = C_GRASS_HI;
                    else if (hash == 11 && depth >= 3) c = C_FLOWER_PINK;
                    else if (hash == 27 && depth >= 3) c = C_GOLD;
                    else if (hash == 41) c = C_GRASS_SHADE;
                    img.setRGB(x, y, c.getRGB());
                } else if (depth == turfDepth - 1) {
                    img.setRGB(x, y, C_GRASS_SHADE.getRGB());
                } else if (depth == turfDepth) {
                    img.setRGB(x, y, C_GRASS_DEEP.getRGB());
                } else {
                    // Speckled gameplay dirt cliff face (sampled directly from tileDirt!)
                    boolean isShoreCliff = (bot - y) <= 1;
                    if (isShoreCliff && x >= 118) {
                        img.setRGB(x, y, C_OUTLINE.getRGB());
                    } else if (y == top + turfDepth + 1) {
                        img.setRGB(x, y, C_DIRT_SHADE.getRGB());
                    } else {
                        img.setRGB(x, y, dirt.getRGB(x & 15, y & 15));
                    }
                }
            }
            // Right edge outline on cape tip
            if (x == 177) {
                for (int y = top; y <= bot; y++) {
                    img.setRGB(x, y, C_OUTLINE.getRGB());
                }
            }
        }

        // Add subtle terraced grass cliff step below 1-2 Firefly Canopy for rich 3D depth!
        for (int x = 62; x <= 122; x++) {
            double t = (x - 62) / 60.0;
            int ledgeY = (int) Math.round(150 + Math.sin(t * Math.PI) * 3.0);
            img.setRGB(x, ledgeY, C_GRASS_SHADE.getRGB());
            img.setRGB(x, ledgeY + 1, C_GRASS_DEEP.getRGB());
            img.setRGB(x, ledgeY + 2, C_DIRT_SHADE.getRGB());
            if ((x % 5) != 0) {
                img.setRGB(x, ledgeY + 3, dirt.getRGB(x & 15, (ledgeY + 3) & 15));
            }
        }

        // Cozy lower foreground meadow terrace (x = 0..118, y = 179..191) to break up the cliff dirt wall!
        for (int x = 0; x < 120; x++) {
            int grassTop = 180 + (int) Math.round(Math.sin(x * 0.07) * 2.0) + (x > 102 ? (x - 102) / 2 : 0);
            for (int y = grassTop; y < h; y++) {
                int d = y - grassTop;
                if (d == 0) {
                    img.setRGB(x, y, C_OUTLINE.getRGB());
                } else if (d == 1) {
                    img.setRGB(x, y, C_GRASS_HI.getRGB());
                } else if (d <= 5) {
                    int h2 = (x * 29 + y * 13) & 31;
                    Color c = (h2 == 4) ? C_FLOWER_PINK : ((h2 == 17) ? C_GOLD : C_GRASS);
                    img.setRGB(x, y, c.getRGB());
                } else if (d == 6) {
                    img.setRGB(x, y, C_GRASS_SHADE.getRGB());
                } else {
                    img.setRGB(x, y, C_GRASS_DEEP.getRGB());
                }
            }
        }
    }

    /** Sturdy pixel-art timber pier deck supporting Stage 1-4 in Driftwood Rapids! */
    private static void drawLagoonPierDock(Graphics2D g, int cx, int cy) {
        // Two sturdy wooden corner pilings dipping into the lagoon
        g.setColor(C_OUTLINE);
        g.fillRect(cx - 10, cy + 1, 4, 11);
        g.fillRect(cx + 6,  cy + 1, 4, 11);
        g.setColor(C_DIRT_SHADE);
        g.fillRect(cx - 9, cy + 2, 2, 9);
        g.fillRect(cx + 7, cy + 2, 2, 9);
        g.setColor(C_DIRT_HI);
        g.fillRect(cx - 9, cy + 2, 1, 8);
        g.fillRect(cx + 7, cy + 2, 1, 8);

        // Timber deck apron under the 1-4 pedestal
        g.setColor(C_OUTLINE);
        g.fillRect(cx - 12, cy - 2, 24, 9);
        g.setColor(C_DIRT_SHADE);
        g.fillRect(cx - 11, cy + 3, 22, 3);
        g.setColor(C_DIRT);
        g.fillRect(cx - 11, cy - 1, 22, 4);
        g.setColor(C_DIRT_HI);
        for (int px = cx - 10; px <= cx + 8; px += 4) {
            g.fillRect(px, cy - 1, 2, 3);
        }

        // Sparkling foam ripples around pier pilings
        g.setColor(C_WATER_FOAM);
        g.fillRect(cx - 12, cy + 12, 8, 1);
        g.fillRect(cx + 4,  cy + 12, 8, 1);
        g.setColor(C_CREAM);
        g.fillRect(cx - 10, cy + 12, 3, 1);
        g.fillRect(cx + 6,  cy + 12, 3, 1);
    }

    /** Handcrafted pixel-art rocky-grassy sea atoll rising out of the Lagoon for Stage 1-5. */
    private static void drawPixelSeaAtoll(BufferedImage img, SpriteBank sprites, int cx, int topY, int width, int height) {
        BufferedImage dirt = sprites.tileDirt.image();
        int halfW = width / 2;
        int left = cx - halfW;
        int right = cx + halfW;

        boolean[][] mask = new boolean[height + 4][width + 4];
        for (int lx = 0; lx < width; lx++) {
            double nx = (lx - halfW) / (double) halfW; // -1..1
            int topOff = (int) Math.round(nx * nx * 3.0);
            int botOff = height - (int) Math.round(nx * nx * 4.0) + ((lx * 7) % 2);
            for (int ly = topOff; ly <= botOff; ly++) {
                if (ly >= 0 && ly < height + 2) {
                    mask[ly + 1][lx + 1] = true;
                }
            }
        }

        // Shoreline water foam ring
        for (int ly = 0; ly < height + 2; ly++) {
            for (int lx = 0; lx < width; lx++) {
                if (!mask[ly + 1][lx + 1]) continue;
                int x = left + lx;
                int y = topY + ly;
                if (y + 2 < img.getHeight() && !mask[ly + 2][lx + 1]) {
                    img.setRGB(x, y + 1, C_WATER_FOAM.getRGB());
                    if (y + 2 < img.getHeight() && ((x / 2) % 2 == 0)) {
                        img.setRGB(x, y + 2, C_CREAM.getRGB());
                    }
                }
            }
        }

        // Paint pixels with exact gameplay grass + dirt + crisp 1px dark plum outline
        for (int ly = 0; ly < height + 2; ly++) {
            for (int lx = 0; lx < width; lx++) {
                if (!mask[ly + 1][lx + 1]) continue;
                boolean edge = !mask[ly][lx + 1] || !mask[ly + 2][lx + 1]
                    || !mask[ly + 1][lx] || !mask[ly + 1][lx + 2];
                int x = left + lx;
                int y = topY + ly;
                if (edge) {
                    img.setRGB(x, y, C_OUTLINE.getRGB());
                } else {
                    int topDist = 0;
                    while (ly - topDist >= 0 && mask[ly - topDist + 1][lx + 1]) topDist++;
                    int grassDepth = 5 + ((lx * 3) % 2);
                    if (topDist <= 2) {
                        img.setRGB(x, y, C_GRASS_HI.getRGB());
                    } else if (topDist <= grassDepth) {
                        Color c = ((lx * 13 + ly * 7) % 19 == 0) ? C_FLOWER_PINK : C_GRASS;
                        img.setRGB(x, y, c.getRGB());
                    } else if (topDist == grassDepth + 1) {
                        img.setRGB(x, y, C_GRASS_SHADE.getRGB());
                    } else {
                        img.setRGB(x, y, dirt.getRGB(x & 15, y & 15));
                    }
                }
            }
        }
    }

    /**
     * Handcrafted craggy pixel-art floating island (replaces flat triangles!).
     * Uses organic asymmetric rock/earth underside crags, overhanging grass turf (or iron plates for Boss),
     * exact gameplay tileDirt / tileStone / tileObsidian textures, crisp 1px #2B1B2E outline, & hanging vines!
     */
    private static void drawCraggyFloatingIsland(BufferedImage img, SpriteBank sprites,
                                                 int cx, int topY, int width, int maxDepth,
                                                 boolean citadelTheme, int seed) {
        BufferedImage dirtTex = citadelTheme ? sprites.tileObsidian.image() : sprites.tileDirt.image();
        BufferedImage stoneTex = citadelTheme ? sprites.tileIron.image() : sprites.tileStone.image();
        int left = cx - width / 2;
        int pad = 2;
        boolean[][] mask = new boolean[maxDepth + pad * 2][width + pad * 2];

        // Organic stepped craggy profile per column
        int[] colTop = new int[width];
        int[] colBot = new int[width];
        for (int lx = 0; lx < width; lx++) {
            double nx = (lx - width * 0.5) / (width * 0.5); // -1..1
            double distEdge = Math.abs(nx);
            int topOff = (distEdge > 0.88) ? 2 : (distEdge > 0.72 ? 1 : 0);
            // Multi-crag asymmetric stalactite underside (looks like real floating earth, never a triangle!)
            double arch = Math.max(0.0, 1.0 - nx * nx);
            double crag1 = Math.sin(lx * 0.27 + seed) * 2.4;
            double crag2 = Math.cos(lx * 0.52 + seed * 1.7) * 1.6;
            double centerSpire = Math.exp(-Math.pow((nx - 0.08) * 3.2, 2)) * 5.0;
            double sideSpire = Math.exp(-Math.pow((nx + 0.45) * 4.5, 2)) * 3.5;
            int depth = (int) Math.round(5.0 + arch * (maxDepth - 9.0) + (crag1 + crag2) * arch + centerSpire + sideSpire);
            depth = Math.max(4, Math.min(maxDepth - 1, depth));
            // Quantize slightly in 2px chunks for crisp blocky pixel-art rock strata
            if (lx > 2 && lx < width - 2 && (lx % 2 == 1)) {
                depth = colBot[lx - 1];
            }
            colTop[lx] = topOff;
            colBot[lx] = Math.max(topOff + 3, depth);
            for (int ly = colTop[lx]; ly <= colBot[lx]; ly++) {
                mask[ly + pad][lx + pad] = true;
            }
        }

        // Paint island interior + crisp 1px dark plum outline
        for (int ly = 0; ly < maxDepth; ly++) {
            for (int lx = 0; lx < width; lx++) {
                if (!mask[ly + pad][lx + pad]) continue;
                int x = left + lx;
                int y = topY + ly;
                if (x < 0 || x >= img.getWidth() || y < 17 || y >= img.getHeight()) continue;

                boolean border = !mask[ly + pad - 1][lx + pad] || !mask[ly + pad + 1][lx + pad]
                    || !mask[ly + pad][lx + pad - 1] || !mask[ly + pad][lx + pad + 1];
                if (border) {
                    img.setRGB(x, y, C_OUTLINE.getRGB());
                    continue;
                }

                int dTop = ly - colTop[lx];
                int dBot = colBot[lx] - ly;
                if (citadelTheme) {
                    // Riveted steel top platform over dark obsidian crags
                    if (dTop == 1) {
                        img.setRGB(x, y, C_STONE_HI.getRGB());
                    } else if (dTop <= 4) {
                        img.setRGB(x, y, stoneTex.getRGB(x & 15, y & 15));
                    } else if (dTop == 5) {
                        img.setRGB(x, y, C_STONE_DARK.getRGB());
                    } else if (dBot <= 2) {
                        img.setRGB(x, y, C_OBSIDIAN_DK.getRGB());
                    } else {
                        img.setRGB(x, y, dirtTex.getRGB(x & 15, y & 15));
                    }
                } else {
                    int turfH = 4 + ((lx * 5 + seed) % 3);
                    if (dTop == 1) {
                        img.setRGB(x, y, C_GRASS_HI.getRGB());
                    } else if (dTop < turfH) {
                        int h2 = (lx * 17 + ly * 29 + seed) & 31;
                        Color c = (h2 == 2) ? C_FLOWER_PINK : ((h2 == 9) ? C_GRASS_HI : C_GRASS);
                        img.setRGB(x, y, c.getRGB());
                    } else if (dTop == turfH) {
                        img.setRGB(x, y, C_GRASS_SHADE.getRGB());
                    } else if (dTop == turfH + 1) {
                        img.setRGB(x, y, C_DIRT_SHADE.getRGB());
                    } else if (dBot <= 3) {
                        // Rocky gray stone core peeking out at the lowest hanging crags!
                        Color c = (dBot == 1) ? C_STONE_SHADE : C_STONE;
                        if (((x + y) & 3) == 0) c = C_DIRT_DEEP;
                        img.setRGB(x, y, c.getRGB());
                    } else {
                        img.setRGB(x, y, dirtTex.getRGB(x & 15, y & 15));
                    }
                }
            }
        }

        // Hanging emerald pixel vines draping off mossy sky islands!
        if (!citadelTheme) {
            for (int lx = 6; lx < width - 6; lx += 11) {
                int vineLen = 4 + ((lx * 7 + seed) % 7);
                int vx = left + lx;
                int startY = topY + colBot[lx] - 1;
                for (int v = 0; v < vineLen; v++) {
                    int vy = startY + v;
                    if (vy >= img.getHeight() - 35) break;
                    int sway = ((v / 3) % 2 == 0) ? 0 : (((lx & 1) == 0) ? 1 : -1);
                    int px = vx + sway;
                    if (px > 0 && px < img.getWidth() - 1) {
                        img.setRGB(px, vy, (v % 2 == 0 ? C_GRASS_SHADE : C_GRASS).getRGB());
                        if (v == vineLen - 1) {
                            img.setRGB(px, vy, C_GRASS_HI.getRGB());
                        }
                    }
                }
            }
        }
    }

    // =========================================================================
    //  HANDCRAFTED PIXEL-ART LANDMARKS & PROPS (100% Gameplay Aesthetic!)
    // =========================================================================

    /** Miniature cozy pixel-art woodland cabin near Stage 1-1! */
    private static void drawMiniCabin(Graphics2D g, int x, int y) {
        // Chimney + roof outline
        g.setColor(C_OUTLINE);
        g.fillRect(x + 11, y - 3, 4, 6);
        g.fillRect(x + 2, y, 12, 2);
        g.fillRect(x + 1, y + 2, 14, 2);
        g.fillRect(x, y + 4, 16, 3);
        g.fillRect(x + 1, y + 7, 14, 9);
        // Chimney stone
        g.setColor(C_STONE);
        g.fillRect(x + 12, y - 2, 2, 4);
        // Warm red-terracotta pixel roof
        g.setColor(C_ROOF_RED);
        g.fillRect(x + 3, y + 1, 10, 2);
        g.fillRect(x + 2, y + 3, 12, 2);
        g.setColor(C_ROOF_SHADE);
        g.fillRect(x + 1, y + 5, 14, 1);
        // Cozy timber walls
        g.setColor(C_DIRT_HI);
        g.fillRect(x + 2, y + 7, 12, 8);
        g.setColor(C_DIRT);
        g.fillRect(x + 2, y + 9, 12, 1);
        g.fillRect(x + 2, y + 12, 12, 1);
        // Warm glowing golden window & wooden door
        g.setColor(C_OUTLINE);
        g.fillRect(x + 3, y + 9, 4, 4);
        g.fillRect(x + 9, y + 9, 4, 6);
        g.setColor(C_GOLD_LIGHT);
        g.fillRect(x + 4, y + 10, 2, 2);
        g.setColor(C_DIRT_SHADE);
        g.fillRect(x + 10, y + 10, 2, 5);
        g.setColor(C_GOLD);
        g.fillRect(x + 11, y + 12, 1, 1);
    }

    /** Crisp stepped pixel-art leafy oak tree with #2B1B2E outline & shaded bark trunk. */
    private static void drawPixelOakTree(Graphics2D g, int cx, int baseY, boolean small) {
        int r = small ? 5 : 7;
        // Trunk
        g.setColor(C_OUTLINE);
        g.fillRect(cx - 2, baseY - 6, 5, 8);
        g.setColor(C_DIRT_SHADE);
        g.fillRect(cx - 1, baseY - 5, 3, 6);
        g.setColor(C_DIRT_HI);
        g.fillRect(cx - 1, baseY - 5, 1, 5);

        // Stepped pixel canopy outline
        int cy = baseY - (small ? 10 : 12);
        g.setColor(C_OUTLINE);
        g.fillRect(cx - r + 1, cy - r, r * 2 - 1, r * 2 - 1);
        g.fillRect(cx - r - 1, cy - r + 2, r * 2 + 3, r * 2 - 5);

        // Deep shadow canopy base
        g.setColor(C_GRASS_DEEP);
        g.fillRect(cx - r, cy - r + 2, r * 2 + 1, r * 2 - 5);
        g.fillRect(cx - r + 2, cy - r + 1, r * 2 - 3, r * 2 - 3);
        // Mid foliage
        g.setColor(C_GRASS_SHADE);
        g.fillRect(cx - r, cy - r + 2, r * 2, r * 2 - 7);
        g.fillRect(cx - r + 2, cy - r + 1, r * 2 - 4, r * 2 - 5);
        // Bright sunlit crown
        g.setColor(C_GRASS);
        g.fillRect(cx - r + 1, cy - r + 1, r * 2 - 3, r - 1);
        g.setColor(C_GRASS_HI);
        g.fillRect(cx - r + 2, cy - r + 1, r - 1, 2);
        g.fillRect(cx, cy - r + 2, 2, 1);
    }

    /** Tiered pixel-art pine tree matching Acorn Hop's woodland aesthetic. */
    private static void drawPixelPineTree(Graphics2D g, int cx, int baseY, Color mid, Color dark) {
        g.setColor(C_OUTLINE);
        g.fillRect(cx - 2, baseY - 2, 4, 5);
        g.setColor(C_DIRT_SHADE);
        g.fillRect(cx - 1, baseY - 2, 2, 4);

        // 3 crisp stepped pixel bough tiers with outline
        int[][] tiers = {
            {-5, -4, 11, 4},
            {-4, -8,  9, 4},
            {-2, -12, 5, 4},
            {-1, -14, 3, 2}
        };
        g.setColor(C_OUTLINE);
        for (int[] t : tiers) {
            g.fillRect(cx + t[0] - 1, baseY + t[1] - 1, t[2] + 2, t[3] + 2);
        }
        g.setColor(dark);
        for (int[] t : tiers) {
            g.fillRect(cx + t[0], baseY + t[1], t[2], t[3]);
        }
        g.setColor(mid);
        for (int[] t : tiers) {
            g.fillRect(cx + t[0], baseY + t[1], Math.max(1, t[2] - 2), Math.max(1, t[3] - 1));
        }
        g.setColor(C_GRASS_HI);
        g.fillRect(cx - 1, baseY - 14, 1, 2);
        g.fillRect(cx - 3, baseY - 8, 2, 1);
        g.fillRect(cx - 4, baseY - 4, 2, 1);
    }

    /** Mini pixel-art berry bush matching SpriteBank.tileBush! */
    private static void drawMiniBush(Graphics2D g, int x, int y) {
        g.setColor(C_OUTLINE);
        g.fillRect(x + 1, y, 7, 7);
        g.fillRect(x, y + 1, 9, 5);
        g.setColor(C_GRASS_SHADE);
        g.fillRect(x + 1, y + 2, 7, 4);
        g.setColor(C_GRASS);
        g.fillRect(x + 1, y + 1, 7, 3);
        g.setColor(C_GRASS_HI);
        g.fillRect(x + 2, y + 1, 2, 1);
        g.fillRect(x + 5, y + 1, 2, 1);
        g.setColor(C_FLOWER_PINK);
        g.fillRect(x + 3, y + 3, 1, 1);
        g.fillRect(x + 6, y + 2, 1, 1);
    }

    /** Handcrafted notched pixel-art Lilypad with optional pink lotus blossom. */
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
        // Classic lilypad V-notch
        g.setColor(C_WATER_AQUA);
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

    /** Miniature glowing pixel Light Pole landmark. */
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

    /** Mossy carved stone brick ruin pillar for Stage 1-7 Sky Islands. */
    private static void drawMiniStoneRuin(Graphics2D g, int x, int y) {
        g.setColor(C_OUTLINE);
        g.fillRect(x, y, 11, 16);
        g.fillRect(x - 1, y, 13, 4);
        g.setColor(C_STONE);
        g.fillRect(x + 1, y + 1, 9, 14);
        g.setColor(C_STONE_HI);
        g.fillRect(x, y + 1, 11, 2);
        g.fillRect(x + 2, y + 5, 3, 3);
        g.fillRect(x + 6, y + 10, 3, 3);
        g.setColor(C_STONE_SHADE);
        g.fillRect(x + 1, y + 4, 9, 1);
        g.fillRect(x + 1, y + 9, 9, 1);
        g.fillRect(x + 5, y + 5, 1, 4);
        // Draping pixel vine matching tileVinedStone
        g.setColor(C_GRASS);
        g.fillRect(x + 1, y + 1, 4, 2);
        g.fillRect(x + 2, y + 3, 2, 4);
        g.setColor(C_GRASS_HI);
        g.fillRect(x + 1, y + 1, 2, 1);
        g.setColor(C_FLOWER_PINK);
        g.fillRect(x + 3, y + 5, 1, 1);
    }

    /** Glowing amethyst crystal spires for Stage 1-9 Starlit Summit. */
    private static void drawMiniCrystalCluster(Graphics2D g, int x, int y) {
        g.setColor(C_OUTLINE);
        g.fillRect(x + 2, y, 5, 13);
        g.fillRect(x, y + 4, 4, 9);
        g.fillRect(x + 6, y + 5, 4, 8);
        // Center spire
        g.setColor(C_CRYSTAL);
        g.fillRect(x + 3, y + 1, 3, 11);
        g.setColor(C_CRYSTAL_HI);
        g.fillRect(x + 3, y + 2, 1, 6);
        // Left & right shards
        g.setColor(C_CRYSTAL_DK);
        g.fillRect(x + 1, y + 5, 2, 7);
        g.fillRect(x + 7, y + 6, 2, 6);
        g.setColor(C_CRYSTAL);
        g.fillRect(x + 1, y + 5, 1, 4);
        g.fillRect(x + 7, y + 6, 1, 4);
    }

    /** Detailed riveted iron & obsidian Clockwork Citadel fortress for Stage 1-10 Boss! */
    private static void drawPixelClockworkCitadel(Graphics2D g, SpriteBank sprites, int x, int y) {
        BufferedImage iron = sprites.tileIron.image();
        // Main fortress keep outline + twin turrets
        g.setColor(C_OUTLINE);
        g.fillRect(x, y + 4, 24, 20);
        g.fillRect(x - 2, y + 1, 7, 23);
        g.fillRect(x + 19, y + 1, 7, 23);
        // Battlement merlons
        g.fillRect(x + 7, y + 2, 4, 4);
        g.fillRect(x + 13, y + 2, 4, 4);

        // Fill keep & turrets with actual gameplay tileIron texture!
        for (int py = 0; py < 18; py++) {
            for (int px = 0; px < 22; px++) {
                g.setColor(new Color(iron.getRGB(px & 15, py & 15)));
                g.fillRect(x + 1 + px, y + 5 + py, 1, 1);
            }
        }
        // Turret highlights & rivets
        g.setColor(C_STONE);
        g.fillRect(x - 1, y + 2, 5, 21);
        g.fillRect(x + 20, y + 2, 5, 21);
        g.setColor(C_STONE_HI);
        g.fillRect(x - 1, y + 2, 5, 2);
        g.fillRect(x + 20, y + 2, 5, 2);
        g.fillRect(x + 8, y + 3, 2, 2);
        g.fillRect(x + 14, y + 3, 2, 2);
        g.setColor(C_STONE_DARK);
        g.fillRect(x + 3, y + 4, 1, 19);
        g.fillRect(x + 20, y + 4, 1, 19);

        // Glowing crimson Boss core window & iron-grate portcullis!
        g.setColor(C_OUTLINE);
        g.fillRect(x + 9, y + 8, 6, 6);
        g.setColor(C_ROOF_RED);
        g.fillRect(x + 10, y + 9, 4, 4);
        g.setColor(C_GOLD_LIGHT);
        g.fillRect(x + 11, y + 10, 2, 2);

        // Iron-grate gate at fortress base
        g.setColor(C_OUTLINE);
        g.fillRect(x + 8, y + 16, 8, 7);
        g.setColor(C_OBSIDIAN_DK);
        g.fillRect(x + 9, y + 17, 6, 6);
        g.setColor(C_STONE_HI);
        g.fillRect(x + 10, y + 17, 1, 6);
        g.fillRect(x + 13, y + 17, 1, 6);

        // Royal golden pixel crown perched atop the citadel!
        int cx = x + 7;
        int cy = y - 3;
        g.setColor(C_OUTLINE);
        g.fillRect(cx, cy + 2, 10, 4);
        g.fillRect(cx, cy, 2, 3);
        g.fillRect(cx + 4, cy - 1, 2, 4);
        g.fillRect(cx + 8, cy, 2, 3);
        g.setColor(C_GOLD);
        g.fillRect(cx + 1, cy + 3, 8, 2);
        g.fillRect(cx + 1, cy + 1, 1, 2);
        g.fillRect(cx + 4, cy, 2, 3);
        g.fillRect(cx + 8, cy + 1, 1, 2);
        g.setColor(C_ROOF_RED);
        g.fillRect(cx + 4, cy + 3, 2, 1);
    }

    // =========================================================================
    //  CONTINUOUS BIOME-ADAPTED PIXEL-ART PATHWAYS (NO CURVY DOTS!)
    // =========================================================================

    private static double[] evalPathSegment(int seg, double t) {
        MapNode a = NODES[seg];
        MapNode b = NODES[seg + 1];
        double cx = PATH_CTRL[seg][0];
        double cy = PATH_CTRL[seg][1];
        double omt = 1.0 - t;
        double x = omt * omt * a.x() + 2.0 * omt * t * cx + t * t * b.x();
        double y = omt * omt * a.y() + 2.0 * omt * t * cy + t * t * b.y();
        return new double[]{x, y};
    }

    /**
     * Draws an unbroken, pixel-snapped continuous pathway linking all 10 stages:
     *  - Seg 0..1 : Woodland cobblestone & warm ochre footpath
     *  - Seg 2..3 : Lagoon wooden plank boardwalk with timber support pilings & ripples
     *  - Seg 4..7 : Ancient carved sky-stone & hanging-vine causeway
     *  - Seg 8    : Riveted Clockwork Iron & Gold royal bridge
     */
    private static void drawContinuousPixelPathways(BufferedImage img) {
        int w = img.getWidth();
        int h = img.getHeight();

        // Pass A: Under-supports (Lagoon boardwalk timber pilings + Sky bridge hanging vines)
        for (int seg = 0; seg < NODES.length - 1; seg++) {
            MapNode a = NODES[seg];
            MapNode b = NODES[seg + 1];
            int samples = Math.max(40, (int) (Math.hypot(b.x() - a.x(), b.y() - a.y()) * 3.0));
            int lastX = -999, lastY = -999;
            int stepLen = 0;

            for (int s = 0; s <= samples; s++) {
                double[] pt = evalPathSegment(seg, (double) s / samples);
                int px = (int) Math.round(pt[0]);
                int py = (int) Math.round(pt[1]);
                if (px == lastX && py == lastY) continue;
                lastX = px;
                lastY = py;
                stepLen++;

                // Lagoon wooden boardwalk pilings dipping cleanly into the water
                if ((seg == 2 || seg == 3) && stepLen > 6 && stepLen % 13 == 0) {
                    int pilingLen = 6;
                    for (int dy = 2; dy <= pilingLen; dy++) {
                        int wy = py + dy;
                        if (wy >= h - 34) break;
                        setPx(img, px - 1, wy, C_OUTLINE);
                        setPx(img, px,     wy, C_DIRT_SHADE);
                        setPx(img, px + 1, wy, C_DIRT_HI);
                        setPx(img, px + 2, wy, C_OUTLINE);
                    }
                    // Tiny foam ripple around piling base
                    int ry = py + pilingLen + 1;
                    setPx(img, px - 2, ry, C_WATER_FOAM);
                    setPx(img, px - 1, ry, C_CREAM);
                    setPx(img, px,     ry, C_WATER_FOAM);
                    setPx(img, px + 1, ry, C_CREAM);
                    setPx(img, px + 2, ry, C_WATER_FOAM);
                }

                // Hanging pixel moss vines under sky bridges (seg 4..7)
                if (seg >= 4 && seg <= 7 && stepLen > 7 && stepLen % 12 == 0) {
                    int vLen = 3 + ((px * 5 + seg * 3) % 4);
                    for (int dy = 3; dy < 3 + vLen; dy++) {
                        int sway = (dy % 3 == 0) ? 1 : 0;
                        setPx(img, px + sway, py + dy, (dy == 2 + vLen) ? C_GRASS_HI : C_GRASS_SHADE);
                    }
                }
            }
        }

        // Pass B: Crisp unbroken #2B1B2E outer dark plum outline ribbon (5px thick)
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
                        if (px + dx >= 0 && px + dx < w && py + dy >= 17 && py + dy < h - 34) {
                            img.setRGB(px + dx, py + dy, C_OUTLINE.getRGB());
                        }
                    }
                }
            }
        }

        // Pass C: Textured biome road / plank boardwalk / sky-stone slabs / iron citadel deck (3px inner core!)
        for (int seg = 0; seg < NODES.length - 1; seg++) {
            MapNode a = NODES[seg];
            MapNode b = NODES[seg + 1];
            int samples = Math.max(40, (int) (Math.hypot(b.x() - a.x(), b.y() - a.y()) * 3.0));
            int lastX = -999, lastY = -999;
            int stepLen = 0;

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
                    // Woodland cobblestone footpath
                    boolean seam = (stepLen % 4 == 0);
                    topC = seam ? C_DIRT_HI : C_SAND;
                    midC = seam ? C_DIRT : C_SAND_MID;
                    botC = C_DIRT;
                } else if (seg <= 3) {
                    // Lagoon timber plank boardwalk
                    boolean plankGap = (stepLen % 3 == 0);
                    topC = plankGap ? C_DIRT_SHADE : C_DIRT_HI;
                    midC = plankGap ? C_DIRT_DEEP  : C_DIRT;
                    botC = C_DIRT_SHADE;
                } else if (seg <= 7) {
                    // Carved pale sky-stone causeway with occasional emerald moss specks
                    boolean mortar = (stepLen % 4 == 0);
                    boolean moss = (!mortar && stepLen % 11 == 3);
                    topC = moss ? C_GRASS_HI : (mortar ? C_STONE : C_CREAM);
                    midC = moss ? C_GRASS    : (mortar ? C_STONE_SHADE : C_STONE_HI);
                    botC = C_STONE_SHADE;
                } else {
                    // Clockwork Queen riveted steel & gold royal causeway
                    boolean rivet = (stepLen % 5 == 0);
                    boolean seam = (stepLen % 5 == 2);
                    topC = rivet ? C_GOLD : (seam ? C_STONE_SHADE : C_STONE_HI);
                    midC = seam ? C_STONE_DARK : C_STONE;
                    botC = C_OBSIDIAN;
                }

                setPx(img, px, py - 1, topC);
                setPx(img, px, py,     midC);
                setPx(img, px, py + 1, botC);
            }
        }
    }

    // =========================================================================
    //  ANIMATED PIXEL-ART WORLD DETAILS (60 FPS, Zero Vector Circles!)
    // =========================================================================

    private void renderAnimatedSkyBackdrop(Graphics2D g, int w) {
        // Twinkling 1px & cross pixel stars in the upper stratosphere
        for (Star s : stars) {
            double twinkle = 0.45 + 0.55 * Math.sin(time * 2.8 + s.phase());
            int alpha = Math.max(40, Math.min(245, (int) (235 * twinkle)));
            g.setColor(new Color(255, 250, 215, alpha));
            g.fillRect(s.x(), s.y(), 1, 1);
            if (s.big() && twinkle > 0.72) {
                g.setColor(new Color(195, 238, 255, alpha / 2));
                g.fillRect(s.x() - 1, s.y(), 3, 1);
                g.fillRect(s.x(), s.y() - 1, 1, 3);
            }
        }

        // Soft pixel aurora ribbon drifting across the high stratosphere
        for (int x = 0; x < w; x += 2) {
            int ay = (int) (32 + Math.sin(x * 0.022 + time * 0.7) * 5.0);
            g.setColor(new Color(120, 245, 210, 28));
            g.fillRect(x, ay, 2, 5);
            g.setColor(new Color(175, 130, 255, 20));
            g.fillRect(x, ay + 4, 2, 5);
        }

        // Handcrafted stepped pixel-art clouds drifting smoothly BEHIND the floating islands & trees!
        int driftSlow = (int) ((time * 3.8) % 96);
        for (int x = -96 + driftSlow; x < w + 64; x += 96) {
            drawPixelCloud(g, x, 108 + ((Math.abs(x) / 96) % 2) * 6, 36);
        }
        int driftMid = (int) ((time * 5.2) % 128);
        for (int x = -128 + driftMid; x < w + 64; x += 128) {
            drawPixelCloud(g, x + 28, 66, 26);
        }
    }

    private void renderAnimatedForegroundDetails(Graphics2D g) {
        // Drifting woodland fireflies around Stage 1-2 Firefly Canopy
        for (int i = 0; i < 6; i++) {
            int fx = 72 + i * 11 + (int) Math.round(Math.sin(time * 2.3 + i * 1.4) * 3.0);
            int fy = 122 + (i % 2) * 9 + (int) Math.round(Math.cos(time * 2.7 + i) * 2.0);
            g.setColor(new Color(238, 255, 110, 85));
            g.fillRect(fx - 1, fy - 1, 3, 3);
            g.setColor(Palette.FIREFLY_CORE);
            g.fillRect(fx, fy, 1, 1);
        }

        // Cozy smoke puff rising gently from the 1-1 Cabin chimney!
        int puffPhase = (int) (time * 3.0) % 6;
        int chimneyY = forestSurfaceY(16) - 16;
        g.setColor(new Color(255, 253, 245, 165));
        g.fillRect(20 + (puffPhase / 2), chimneyY - puffPhase, 2, 2);
        g.setColor(new Color(255, 253, 245, 95));
        g.fillRect(22 + (puffPhase / 2), chimneyY - 4 - puffPhase, 2, 1);

        renderAnimatedLagoonDetails(g);
        renderAnimatedSkyIslandDetails(g);
    }

    /** Stepped pixel-art multi-puff cloud matching BackgroundRenderer's gameplay clouds! */
    private static void drawPixelCloud(Graphics2D g, int x, int y, int width) {
        g.setColor(new Color(184, 216, 245, 185));
        g.fillRect(x + 3, y + 6, width - 4, 4);
        g.setColor(new Color(216, 238, 248, 210));
        g.fillRect(x + 1, y + 4, width, 4);
        g.setColor(new Color(255, 253, 245, 225));
        g.fillRect(x + 2, y + 2, width - 3, 4);
        g.fillRect(x + 6, y, Math.max(8, width / 2 - 2), 4);
        g.fillRect(x + width / 2, y + 1, Math.max(6, width / 3), 3);
    }

    private void renderAnimatedLagoonDetails(Graphics2D g) {
        // Animated sparkling pixel wave crests across the Lagoon Sea (matching tileWaterTop!)
        int waveShift = (int) Math.round(Math.sin(time * 2.8) * 3.0);
        int[][] waves = {
            {152, 181, 10}, {202, 152, 12}, {244, 179, 10}, {262, 153, 8},
            {322, 174, 12}, {336, 157, 9},  {376, 168, 10}, {188, 169, 8}
        };
        for (int i = 0; i < waves.length; i++) {
            int wx = waves[i][0] + ((i % 2 == 0) ? waveShift : -waveShift);
            int wy = waves[i][1];
            int wl = waves[i][2];
            g.setColor(C_WATER_FOAM);
            g.fillRect(wx, wy, wl, 1);
            g.setColor(C_CREAM);
            g.fillRect(wx + 2, wy, Math.max(2, wl / 3), 1);
        }

        // Gliding mossy log raft in Driftwood Rapids (1-4)
        int raftDrift = (int) Math.round(Math.sin(time * 2.2) * 10.0);
        int rfx = 216 + raftDrift;
        int rfy = 149;
        g.setColor(C_OUTLINE);
        g.fillRect(rfx - 1, rfy - 1, 16, 6);
        g.setColor(C_GRASS_HI);
        g.fillRect(rfx, rfy, 14, 1);
        g.setColor(C_GRASS);
        g.fillRect(rfx, rfy + 1, 14, 1);
        g.setColor(C_DIRT_HI);
        g.fillRect(rfx, rfy + 2, 14, 1);
        g.setColor(C_DIRT_SHADE);
        g.fillRect(rfx, rfy + 3, 14, 1);
        g.setColor(C_WATER_FOAM);
        g.fillRect(rfx - 2, rfy + 4, 18, 1);

        // Animated pixel waterfall cascading from Stage 1-6 Skyward Shoals down into the Lagoon!
        int wfX = 370;
        int wfTop = 132;
        int wfBot = 156;
        int scroll = (int) (time * 18.0) % 4;
        g.setColor(C_WATER_AQUA);
        g.fillRect(wfX, wfTop, 5, wfBot - wfTop);
        g.setColor(C_WATER_FOAM);
        g.fillRect(wfX + 1, wfTop, 2, wfBot - wfTop);
        g.setColor(C_CREAM);
        for (int wy = wfTop + scroll; wy < wfBot; wy += 4) {
            g.fillRect(wfX + 1, wy, 1, 2);
            g.fillRect(wfX + 3, wy + 1, 1, 1);
        }
        // Frothy waterfall splash pool at sea level
        int splashW = 9 + ((int) (time * 6.0) % 2) * 2;
        g.setColor(C_WATER_FOAM);
        g.fillRect(wfX + 2 - splashW / 2, wfBot - 1, splashW, 2);
        g.setColor(C_CREAM);
        g.fillRect(wfX + 2 - (splashW - 4) / 2, wfBot - 2, Math.max(3, splashW - 4), 2);
    }

    private void renderAnimatedSkyIslandDetails(Graphics2D g) {
        // Live gliding sky shuttle platform cruising smoothly under the 1-7 <-> 1-8 sky-bridge!
        int platDrift = (int) Math.round(Math.sin(time * 1.9) * 18.0);
        int mpx = 204 + platDrift;
        int mpy = 96;
        // Subtle dashed wind rail below the shuttle
        g.setColor(new Color(255, 253, 245, 95));
        for (int rx = 184; rx <= 238; rx += 5) {
            g.fillRect(rx, mpy + 2, 2, 1);
        }
        g.setColor(C_OUTLINE);
        g.fillRect(mpx - 1, mpy - 1, 16, 6);
        g.setColor(C_GRASS_HI);
        g.fillRect(mpx, mpy, 14, 1);
        g.setColor(C_GRASS);
        g.fillRect(mpx, mpy + 1, 14, 1);
        g.setColor(C_DIRT);
        g.fillRect(mpx, mpy + 2, 14, 2);
        g.setColor(C_WATER_FOAM);
        g.fillRect(mpx + 2, mpy + 4, 2, 1);
        g.fillRect(mpx + 10, mpy + 4, 2, 1);

        // Breezy pixel wind ribbons drifting past 1-8 Windward Isles
        int windOffset = (int) (time * 22.0) % 24;
        g.setColor(new Color(216, 250, 255, 145));
        g.fillRect(102 - windOffset / 2, 74, 9, 1);
        g.fillRect(108 - windOffset / 2, 75, 2, 1);
        g.fillRect(166 - windOffset / 2, 68, 8, 1);

        // Spinning miniature brass clockwork gear on the 1-10 Citadel!
        boolean cogPhase = ((int) (time * 4.0) % 2) == 0;
        int gx = 355;
        int gy = 33;
        g.setColor(C_GOLD);
        if (cogPhase) {
            g.fillRect(gx - 3, gy, 1, 1);
            g.fillRect(gx + 3, gy, 1, 1);
            g.fillRect(gx, gy - 3, 1, 1);
            g.fillRect(gx, gy + 3, 1, 1);
        } else {
            g.fillRect(gx - 2, gy - 2, 1, 1);
            g.fillRect(gx + 2, gy - 2, 1, 1);
            g.fillRect(gx - 2, gy + 2, 1, 1);
            g.fillRect(gx + 2, gy + 2, 1, 1);
        }
    }

    // =========================================================================
    //  PIXEL-ART BEVELED STAGE PEDESTALS (NO FLAT OVALS!)
    // =========================================================================

    private void renderStageNodePedestals(Graphics2D g) {
        for (int i = 0; i < Math.min(levels.size(), NODES.length); i++) {
            MapNode node = NODES[i];
            boolean selected = (i == selectedIndex);
            boolean cleared = ctx.isLevelCleared(i);
            int nx = node.x();
            int ny = node.y();

            // Animated stepped pixel corner brackets around the selected stage
            if (selected) {
                int p = ((int) (time * 5.0) % 2 == 0) ? 0 : 1;
                g.setColor(C_GOLD_LIGHT);
                // Top-left & top-right pixel corner pips
                g.fillRect(nx - 9 - p, ny - 5 - p, 3, 1);
                g.fillRect(nx - 9 - p, ny - 5 - p, 1, 2);
                g.fillRect(nx + 7 + p, ny - 5 - p, 3, 1);
                g.fillRect(nx + 9 + p, ny - 5 - p, 1, 2);
                // Bottom-left & bottom-right pixel corner pips
                g.fillRect(nx - 9 - p, ny + 5 + p, 3, 1);
                g.fillRect(nx - 9 - p, ny + 4 + p, 1, 2);
                g.fillRect(nx + 7 + p, ny + 5 + p, 3, 1);
                g.fillRect(nx + 9 + p, ny + 4 + p, 1, 2);
            }

            // Crisp stepped octagonal 3D stone-and-jewel pixel stage plinth (14x9 px)
            g.setColor(C_OUTLINE);
            g.fillRect(nx - 6, ny - 4, 13, 9);
            g.fillRect(nx - 7, ny - 3, 15, 7);

            // 3D beveled plinth rim (stone or gold if selected)
            g.setColor(selected ? C_GOLD_SHADE : C_STONE_SHADE);
            g.fillRect(nx - 6, ny + 1, 13, 3);
            g.setColor(selected ? C_GOLD : C_STONE_HI);
            g.fillRect(nx - 6, ny - 3, 13, 5);

            // Inner recessed biome jewel tile
            Color face = selected ? C_GOLD_LIGHT : (cleared ? C_GRASS : node.badgeColor());
            Color faceHi = selected ? C_CREAM : (cleared ? C_GRASS_HI : node.badgeLight());
            Color faceDk = selected ? C_GOLD_SHADE : (cleared ? C_GRASS_SHADE : node.badgeDark());
            g.setColor(faceDk);
            g.fillRect(nx - 4, ny - 1, 9, 4);
            g.setColor(face);
            g.fillRect(nx - 4, ny - 2, 9, 4);
            g.setColor(faceHi);
            g.fillRect(nx - 3, ny - 2, 4, 1);
            g.fillRect(nx - 4, ny - 1, 1, 1);

            // Tiny pixel star / cleared gem dot right in the center if cleared!
            if (cleared) {
                g.setColor(C_CREAM);
                g.fillRect(nx, ny - 1, 1, 2);
                g.fillRect(nx - 1, ny, 3, 1);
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
            drawCenteredShadow(g, tag, node.x(), node.y() + 13, selected ? Palette.TEXT_GOLD : Palette.TEXT_CREAM);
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

        // Crisp pixel ground shadow on the stage plinth
        g.setColor(new Color(20, 14, 28, 110));
        g.fillRect(hx - 4, hy - 1, 9, 2);
        g.fillRect(hx - 3, hy - 2, 7, 1);

        g.drawImage(sprite.image(heroFacingLeft), drawX, drawY, null);

        // Crisp stepped pixel-art golden pointer arrow above hero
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
    //  HD TYPOGRAPHY HEADER & STAGE CARD (Pass 2: 1200x672 Crisp Text!)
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
