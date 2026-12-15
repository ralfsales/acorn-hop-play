package com.acornhop.world;

/**
 * Immutable level blueprint record.
 * Legend for ASCII rows:
 *   '.' = Air        '#' = Grass top     'D' = Dirt        'S' = Stone brick (Slam to break!)
 *   '=' = Mossy log  '~' = Water         'I' = Ice block (Melt w/ Fire or Slam to break!)
 *   'V' = Bush (Burn w/ Fire!)           'X' = Fire (Put out w/ Water!)
 *   'K' = Magma (Solidify to Obsidian w/ Water!)
 *   'P' = Player     'A' = Acorn         'F' = Firefly Jar 'T' = Taming Crystal
 *   'C' = Drifting Sky Cloud (Hit w/ Grass Vine Shot to anchor as a sky platform!)
 *   'G' = Cozy Cabin Goal (unlocks once ALL Light Poles are turned off!)
 *
 * Interactive Light Poles (start LIT and spawn bugs; Water=OFF, Fire=ON):
 *   'L' = Light Pole (spawns Hopper Beetles)
 *   'Y' = Canopy Light Pole (spawns Winged Flying Beetles)
 *   'Z' = Lagoon Light Pole (spawns Water Spiders)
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
    String[] rows
) {
    public enum Theme {
        SUNLIT,
        TWILIGHT,
        LAGOON
    }
}
