package com.acornhop.core;

import com.acornhop.gfx.Palette;

import java.awt.Color;

/**
 * Elemental rock-paper-scissors triangle:
 *   GRASS > WATER > FIRE > GRASS
 *
 * Used for both wild foe affinities (shown by a colored shell stripe)
 * and interactive scenery reactions (bushes, fires, magma, water/ice).
 */
public enum ElementType {
    FIRE("Fire", new Color(0xFF3B4E), Palette.FIRE_ORANGE),
    WATER("Water", new Color(0x2EA8FF), Palette.WATER_MINT),
    GRASS("Grass", new Color(0x42D958), Palette.LEAF_EMERALD);

    private final String displayName;
    private final Color stripeColor;
    private final Color particleColor;

    ElementType(String displayName, Color stripeColor, Color particleColor) {
        this.displayName = displayName;
        this.stripeColor = stripeColor;
        this.particleColor = particleColor;
    }

    public String displayName() { return displayName; }
    public Color stripeColor() { return stripeColor; }
    public Color particleColor() { return particleColor; }

    /** Returns true if this attacking element is super-effective against {@code defender}. */
    public boolean isStrongAgainst(ElementType defender) {
        if (defender == null) return false;
        return (this == GRASS && defender == WATER)
            || (this == WATER && defender == FIRE)
            || (this == FIRE && defender == GRASS);
    }

    /** Returns true if this attacking element is resisted by {@code defender}. */
    public boolean isWeakAgainst(ElementType defender) {
        return defender != null && defender.isStrongAgainst(this);
    }
}
