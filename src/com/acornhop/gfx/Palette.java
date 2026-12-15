package com.acornhop.gfx;

import java.awt.Color;

/**
 * Vivid, warm cozy-forest pixel-art color palette.
 * Uses deep plum-brown outlines instead of pure black for a soft storybook look.
 */
public final class Palette {

    private Palette() {}

    // Sky & Atmosphere (vivid sunlit woodland)
    public static final Color SKY_TOP = new Color(0x45B6FE);
    public static final Color SKY_MID = new Color(0x8BE4FF);
    public static final Color SKY_HORIZON = new Color(0xFFF3B8);
    public static final Color SUN_CORE = new Color(0xFFFCE0);
    public static final Color SUN_GLOW = new Color(255, 244, 178, 90);
    public static final Color CLOUD_LIGHT = new Color(0xFFFDF5);
    public static final Color CLOUD_SHADE = new Color(0xD8EEF8);

    // Parallax Forest Layers
    public static final Color FAR_HILLS = new Color(0x52B788);
    public static final Color FAR_PINES = new Color(0x3B9B74);
    public static final Color MID_TREES = new Color(0x2D7A5C);
    public static final Color MID_TRUNK = new Color(0x6D4C41);
    public static final Color NEAR_BUSH = new Color(0x246A4D);

    // Cozy Outlines & UI
    public static final Color OUTLINE = new Color(0x2B1B2E);
    public static final Color UI_BG = new Color(36, 24, 42, 185);
    public static final Color UI_BORDER = new Color(0xFFE082);
    public static final Color TEXT_CREAM = new Color(0xFFF8E7);
    public static final Color TEXT_GOLD = new Color(0xFFD54F);
    public static final Color TEXT_MINT = new Color(0xA7F3D0);
    public static final Color TEXT_CORAL = new Color(0xFF8A80);
    public static final Color TEXT_VIOLET = new Color(0xE0B3FF);

    // Ambient Fireflies & Particles
    public static final Color FIREFLY_CORE = new Color(0xFFFFA8);
    public static final Color FIREFLY_GLOW = new Color(238, 255, 110, 105);
    public static final Color LEAF_AMBER = new Color(0xFFB74D);
    public static final Color LEAF_CORAL = new Color(0xFF7043);
    public static final Color LEAF_EMERALD = new Color(0x66BB6A);
    public static final Color DUST = new Color(255, 245, 224, 195);
    public static final Color SPARKLE_GOLD = new Color(0xFFE55C);

    // Fox Magic: Ember Fire & Taming Crystal Aura
    public static final Color FIRE_ORANGE = new Color(0xFF6B2B);
    public static final Color FIRE_GOLD = new Color(0xFFE066);
    public static final Color TAME_VIOLET = new Color(0xB86BFF);
    public static final Color TAME_PINK = new Color(0xFF70B8);
    public static final Color CRYSTAL_GLOW = new Color(196, 130, 255, 95);

    // Sparkling Lagoon Water & Elemental FX
    public static final Color WATER_SPLASH = new Color(0xB8F2FF);
    public static final Color WATER_MINT = new Color(0x4DE1E8);
    public static final Color ICE_FROST = new Color(0xD8FAFF);
    public static final Color STEAM = new Color(245, 250, 255, 210);
    public static final Color MAGMA_GLOW = new Color(0xFF5722);
    public static final Color OBSIDIAN_SPARK = new Color(0x9575CD);
}
