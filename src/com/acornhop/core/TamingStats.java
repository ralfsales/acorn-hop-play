package com.acornhop.core;

/**
 * Immutable snapshot describing Pip the Fox's Taming Orb stats and Ally Slot cap.
 * Heroes start with 1 Ally Slot and can unlock 1 extra Ally Slot via the Firefly Upgrade Menu
 * (maximum 2 Ally Slots — never more than 2).
 */
public record TamingStats(
    int maxSlots,
    int crystalsForNextSlot
) {

    public static final int STARTING_SLOTS = 1;
    public static final int MAX_SLOTS_CAP = 2;

    // Consistent base Taming Orb stats
    public static final int BASE_TAME_POWER = 1;
    public static final double BASE_ORB_SPEED = 175.0;
    public static final double BASE_ORB_RANGE_PX = 64.0;

    public static TamingStats forUnlockedSlots(int unlockedSlots) {
        int clamped = Math.max(STARTING_SLOTS, Math.min(MAX_SLOTS_CAP, unlockedSlots));
        return new TamingStats(clamped, 0);
    }

    public static TamingStats forCrystals(int crystalCount) {
        return new TamingStats(STARTING_SLOTS, 0);
    }
}
