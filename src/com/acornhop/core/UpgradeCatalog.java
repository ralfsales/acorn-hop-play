package com.acornhop.core;

import java.util.List;

/**
 * Central extensible catalog of Firefly Jar upgrades.
 * Unlocks +1 Max Heart (up to 10) and +1 Ally Slot (1 -> 2 max) for Firefly Jars,
 * with structured slots ready for future Hero Skills, Ally Skills, and Hero/Ally Skins!
 */
public final class UpgradeCatalog {

    public static final int HEART_UPGRADE_COST = 10;
    public static final int ALLY_SLOT_UPGRADE_COST = 10;

    public enum Category {
        MAX_HEART("Heart"),
        ALLY_SLOT("Slot"),
        HERO_SKILL("Skill"),
        ALLY_SKILL("Ally"),
        SKIN("Skin");

        private final String tag;

        Category(String tag) {
            this.tag = tag;
        }

        public String tag() { return tag; }
    }

    public record UpgradeEntry(
        String id,
        Category category,
        String title,
        String description,
        int jarCost,
        boolean available
    ) {}

    private static final List<UpgradeEntry> ENTRIES = List.of(
        new UpgradeEntry(
            "max_heart",
            Category.MAX_HEART,
            "+1 Max Heart",
            "Permanently gain +1 Max Heart & heal immediately!",
            HEART_UPGRADE_COST,
            true
        ),
        new UpgradeEntry(
            "ally_slot",
            Category.ALLY_SLOT,
            "+1 Ally Slot",
            "Permanently unlock a 2nd Ally Slot (Max 2 allies)!",
            ALLY_SLOT_UPGRADE_COST,
            true
        ),
        new UpgradeEntry(
            "hero_skills",
            Category.HERO_SKILL,
            "Hero Skills",
            "Unlock new Pip & Bramble skills (Coming Soon!)",
            10,
            false
        ),
        new UpgradeEntry(
            "ally_skills",
            Category.ALLY_SKILL,
            "Ally Skills",
            "Teach tamed Robo-Bugs new powers (Coming Soon!)",
            10,
            false
        ),
        new UpgradeEntry(
            "skins",
            Category.SKIN,
            "Hero & Ally Skins",
            "Cozy pixel outfits & chrome skins (Coming Soon!)",
            10,
            false
        )
    );

    private UpgradeCatalog() {}

    public static List<UpgradeEntry> entries() {
        return ENTRIES;
    }
}
