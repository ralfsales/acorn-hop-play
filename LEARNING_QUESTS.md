# Intermediate Java Coding Quests

Use **Acorn Hop** as your playground to practice clean OOP design, modern Java features, and real game-development patterns. Try them in order — each quest builds on the existing architecture!

---

## Quest 1: Design Level 1-3 ("Starlight Hollow") — *Data-Driven Design*
- **Files:** `world/LevelLibrary.java`
- **Goal:** Add a third stage to `LevelLibrary.allLevels()` using the ASCII legend in `LevelData.java`.
- **Bonus:** Add a `Theme` enum (`SUNLIT`, `TWILIGHT`, `AUTUMN`) to `LevelData` instead of the `boolean twilight` flag, and make `BackgroundRenderer` switch palettes cleanly with a Java `switch` expression!

## Quest 2: Give Pip & Bramble Unique Abilities — *Strategy Pattern*
- **Files:** `gfx/SpriteBank.java`, `entity/Player.java`, `state/PlayingState.java`
- **Goal:** Right now Pip the Fox and Bramble the Frog share the exact same physics. Differentiate them cleanly without `if (kind == FOX)` scattered everywhere!
  - Define a `HeroStats` record (e.g., `maxRunSpeed`, `jumpVelocity`, `maxAirJumps`) on `HeroKind`:
    - **Pip the Fox:** slightly faster runner (`122 px/s`) with a short dash or faster acceleration.
    - **Bramble the Frog:** higher jump (`-270 px/s`) OR a **double jump** in mid-air!
- **Skills practiced:** Records, Strategy/Data-driven polymorphism, encapsulating physics tuning.

## Quest 3: Floating Moving Mossy Logs — *Polymorphism & Platform Riding*
- **Files:** `entity/MovingPlatform.java` (new), `world/TileMap.java`, `entity/Player.java`
- **Goal:** Add a `'='` variant (e.g., `'H'` for horizontal moving log) that smoothly glides back and forth using `Math.sin(...)`.
- **Challenge:** When the player stands on top of a moving platform, carry the player horizontally by the platform's `deltaX` each tick so they don't slip off!
- **Skills practiced:** Extending `Entity`, clean collision ordering, decoupling platform motion.

## Quest 4: Decouple Gameplay Events — *Observer / Event Bus Pattern*
- **Files:** `core/GameEvent.java` (new sealed interface!), `core/EventBus.java` (new), `state/PlayingState.java`
- **Goal:** Notice how `PlayingState` directly calls `ctx.sound().playAcorn()`, `Particle.spawnSparkles(...)`, and `camera.triggerShake(...)` in the same method.
  - Create a `sealed interface GameEvent` with `record` implementations: `AcornCollected`, `FireflyCollected`, `MushroomBounced`, `CritterStomped`, `CheckpointLit`.
  - Publish events to a lightweight `EventBus` and subscribe separate listeners for Audio, Particles, and Screen Shake!
- **Skills practiced:** Java `sealed` interfaces, `record`s, pattern matching in `switch`, Observer pattern.

## Quest 5: External `.txt` Levels & High-Score Save — *Java NIO (`java.nio.file`)*
- **Files:** `world/LevelLoader.java` (new), `core/SaveData.java` (new)
- **Goal:**
  1. Load levels from `.txt` files in a `levels/` folder using `Files.readAllLines(Path)` so you can edit maps without recompiling!
  2. Persist best acorns & fireflies per stage to a local `save.properties` (using `java.util.Properties`) and display best scores on the Title/Victory screens.
- **Skills practiced:** `java.nio.file.Files`, exception handling with sensible fallbacks, serialization.

## Quest 6: Paint a New Woodland Critter — *Custom Pixel Art & AI State*
- **Files:** `gfx/SpriteBank.java`, `entity/Critter.java`
- **Goal:** Draw a cute **Hopping Pinecone** or **Buzzing Bumblebee** in `SpriteBank` using the ASCII color legend, then give it a second movement behavior (e.g., a `CritterBehavior` interface: `PatrolBehavior` vs `SineHoverBehavior`!).
- **Skills practiced:** Composition over inheritance, functional interfaces, animation timing.
