package com.acornhop.world;

/**
 * Immutable level blueprint record.
 * Legend for ASCII rows:
 *   '.' = Air        '#' = Grass top     'D' = Dirt        'S' = Stone brick (Slam to break!)
 *   '=' = Mossy log  '~' = Water         'I' = Ice block (Melt w/ Fire or Slam to break!)
 *   'V' = Bush (Burn w/ Fire!)           'X' = Fire (Put out w/ Water!)
 *   'K' = Magma (Solidify to Obsidian w/ Water!)
 *   'P' = Player     'A' = Acorn         'F' = Firefly Jar 'T' = Taming Crystal
 *   'G' = Cozy Cabin Goal (unlocks once ALL Light Poles are turned off!)
 *
 * Interactive Light Poles (start LIT and spawn bugs; Water=OFF, Fire=ON):
 *   'L' = Visible Light Pole (spawns Hopper Beetles)
 *   'Y' = Visible Canopy Light Pole (spawns Winged Flying Beetles)
 *   'Z' = Visible Lagoon Light Pole (spawns Water Spiders)
 *   '1' = Light Pole HIDDEN inside a Bush (burn Bush w/ Fire to reveal!)
 *   '2' = Canopy Light Pole HIDDEN inside an Ice Block (evaporate w/ Fire or Ground Slam!)
 *   '3' = Light Pole HIDDEN inside a Stone Brick (Ground Slam or Grass+Fire to reveal!)
 *   '4' = Lagoon Light Pole HIDDEN inside an Ice Block (evaporate w/ Fire or Ground Slam!)
 *
 * Initial Wild Foes (Red=Fire, Blue=Water, Green=Grass shell stripe):
 *   'B' = Grass Hopper   'R' = Fire Hopper   'N' = Water Hopper
 *   'E' = Grass Flyer    'W' = Fire Flyer    'Q' = Water Flyer
 *   'U' = Water Spider
 */
public record LevelData(
    String name,
    String subtitle,
    Theme theme,
    String[] rows,
    boolean foxTutorialOnly,
    boolean bossStage
) {
    public LevelData(String name, String subtitle, Theme theme, String[] rows) {
        this(name, subtitle, theme, rows, false, false);
    }

    public LevelData(String name, String subtitle, Theme theme, String[] rows, boolean foxTutorialOnly) {
        this(name, subtitle, theme, rows, foxTutorialOnly, false);
    }

    public enum Theme {
        SUNLIT,
        TWILIGHT,
        LAGOON,
        SKY_ISLANDS,
        HIGH_SKY
    }
}
