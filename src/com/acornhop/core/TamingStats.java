package com.acornhop.core;

/**
 * Immutable snapshot describing Pip the Fox's Taming Ally Slots unlocked by Taming Crystals.
 * Taming Orbs keep consistent base power; collecting Taming Crystals unlocks up to 3 Ally Slots:
 *
 *  - 0-1 crystals: 1 Ally Slot
 *  - 2-3 crystals: 2 Ally Slots
 *  - 4+ crystals : 3 Ally Slots (Max)
 */
public record TamingStats(
    int maxSlots,
    int crystalsForNextSlot
) {

    public static final int MAX_SLOTS_CAP = 3;

    // Consistent base Taming Orb stats (crystals strictly unlock Ally Slots)
    public static final int BASE_TAME_POWER = 1;
    public static final double BASE_ORB_SPEED = 175.0;
    public static final double BASE_ORB_RANGE_PX = 64.0;

    public static TamingStats forCrystals(int crystalCount) {
        if (crystalCount >= 4) {
            return new TamingStats(3, 0);
        }
        if (crystalCount >= 2) {
            return new TamingStats(2, 4 - crystalCount);
        }
        return new TamingStats(1, 2 - crystalCount);
    }
}
