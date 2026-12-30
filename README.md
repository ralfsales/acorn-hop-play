# Acorn Hop

A cozy, vivid, pixel-art 2D forest platformer inspired by classic 2D Mario — written in **100% pure Java (Swing / Java2D)** with **zero external dependencies** so you can read, tweak, and expand every line to level up your intermediate Java skills.

## Play in Browser (No Download!)

👉 **[Play Acorn Hop Online](https://ralfsales.github.io/acorn-hop-play/)** *(powered by GitHub Pages + CheerpJ WebAssembly JVM — just click **Play Acorn Hop**!)*

To refresh the browser build after editing Java code, run:

```powershell
.\build-web.ps1
```

## How to Run Locally

From PowerShell in this folder:

```powershell
.\run.ps1
```

Or from Command Prompt / File Explorer, double-click `run.bat`.

Or compile and run manually:

```powershell
mkdir out
javac -d out (Get-ChildItem -Recurse src\*.java)
java -cp out com.acornhop.Main
```

## Controls

| Key | Action |
|---|---|
| `Left` / `Right` Arrows | Move |
| `Up` Arrow | Aim Up · **Flying Mount:** Fly Up (hovers automatically off the floor!) |
| `Down` Arrow | Aim Down · **Mid-air:** Ground Slam (shatters Stone Bricks & Ice!) · **Flying:** Fly Down |
| `Space` | Jump / Double Jump (Hopper mount) / Fly Up (Winged mount) |
| `F` | **Fox:** Fireball · **Frog:** Water Shot (*Tap = short arc · Hold = straight · Up/Down = aim!*) |
| `D` | **Fox:** Taming Orb · **Frog:** Grass Vine Shot (*Up/Down = aim up/down!*) |
| `A` | Switch hero anytime (**Pip the Fox** ↔ **Bramble the Frog**) |
| `S` | **Ride / Dismount** a nearby tamed ally for its mount ability |
| `W` | **Switch / Cycle Active Ally** (swap mounts mid-ride or pick lead ally!) |
| `Q` (or `Esc`) | Pause / Resume |
| `M` | Mute / unmute procedural chiptune SFX |
| `E` | Return to World Map *(while paused)* |
| `R` | Respawn at last reached/doused Light Pole |

## Main Goal: Turn Off the Light Poles!

Each stage hides **3 to 5 glowing Light Poles** — some visibly guarded and others **hidden directly inside Bushes (`1`), Ice Blocks (`2`/`4`), or Stone Bricks (`3`)** (watch for a soft golden glow peeking out from behind the block!):
- **Destroy the covering block first** (burn Bushes with Fox Fireball, evaporate/Ground-Slam Ice, or Ground-Slam / Grass+Fire Stone Bricks) to uncover hidden Light Poles so Water can reach them!
- **Lit Light Poles spawn wild bugs** — the more poles are lit, the more bugs spawn across the map.
- **Water Shot (`F` as Frog)** turns a Light Pole **OFF**, cutting down bug spawns and saving your respawn checkpoint right there! Turn **all** Light Poles off (`0/N` in the HUD) to unlock the **Cozy Cabin** goal.
- **Fireball (`F` as Fox)** turns an unlit Light Pole **BACK ON** — super handy if you ever lose your allies and need a fresh Hopper, Flyer, or Water Spider to spawn and tame!
- **Unified Checkpoint:** Every Light Pole doubles as a respawn checkpoint when you pass or douse it (no separate lantern checkpoints needed).

## Elemental Triangle (`Grass > Water > Fire > Grass`)

Every wild foe displays a bright colored stripe across its shell: **Red (Fire)**, **Blue (Water)**, or **Green (Grass)**:
- **Fire > Grass:** Fox's Fireball (`F`) one-shots Grass foes, sets **Bushes (`V`)** on fire, evaporates dry **Ice** (or melts lake Ice back into water), and **destroys Vine-Wrapped Stone Bricks & Solid Magma (Obsidian)** to blast paths straight through walls!
- **Water > Fire:** Frog's Water Shot (`F`) one-shots Fire foes, **puts out Fires (`X`) & Light Poles**, **solidifies Magma (`K`)** into walkable **Obsidian**, and **freezes Water (`~`)** into walkable **Ice** blocks!
- **Grass > Water:** Frog's Vine Shot (`D`) wraps Water foes longer (`5.5s`) AND damages them, **grows Bushes (`V`) 1 block taller** (up to 5 blocks high — even lifting you up if you shoot down while standing on one!), and **wraps Stone Bricks (`S`) & Solid Magma (Obsidian)** in vines so Fox's Fireball can destroy them!
- Resisted elements fizzle harmlessly — press `A` to swap between **Pip the Fox** and **Bramble the Frog** to counter each foe and solve environmental puzzles!

## Pip's Taming & Ally Squad

Collect glowing violet **Taming Crystals** (`T` in ASCII maps) to unlock more **Ally Slots (1 → 3)**:

- **0–1 crystals:** **1 Ally Slot**
- **2–3 crystals:** **2 Ally Slots**
- **4+ crystals:** **3 Ally Slots** (Max)

Every Taming Orb deals 1 taming heart (3 orbs to tame a wild foe). Allies wait briefly before attacking untouched wild foes — and immediately hold back if you've already started taming one!

### How Tamed Allies & Riding Work
- **Ride Any Tamed Ally (`S`)** for species-specific mount abilities:
  - **Hopper Beetle (`B`) — Double Jump & Dismount Boost:** Grants an extra mid-air spring jump, and hopping off (`S`) launches you forward in your facing direction for an extra half-jump!
  - **Winged Beetle (`W`) — Free Flight & Auto-Hover:** Hold `Up` (or `Space`) to fly higher, `Down` to descend; releasing keys automatically maintains a smooth hovering distance above the floor!
  - **Water Spider (`U`) — Water Walk:** Glide and skate smoothly right across sparkling lagoon water (`~`) in **Stage 1-3 Lilypad Lagoon**!
- **Riding Stamina (5s) & Cool-Off:** Riding an ally drains its **5-second stamina bar** (green → gold → flashing coral). Staying mounted past 0 stamina drains **1 Ally HP** (out of 3) every 5 seconds until the ally collapses! Hop off (`S`) to let your ally cool off and recover stamina safely.
- **Battle Assist:** Unmounted allies automatically charge, leap, or swoop into nearby wild foes to defeat them for you — and carry over between stages!
- **Ally-Sacrifice Revive (Fox & Frog):** If your hero would take a lethal hit, fall in water, or drop into a pit, you **revive right in the place of one of your active allies** without losing any hearts. Only when you have **no allies left** does damage consume your hearts!

## Architecture Map (Intermediate Java Patterns)

```text
src/com/acornhop/
├── Main.java                 # JFrame entry point
├── core/
│   ├── GameLoop.java         # Fixed-timestep 60 Hz accumulator loop
│   ├── GamePanel.java        # Crisp 320x192 nearest-neighbor pixel canvas
│   ├── InputState.java       # Input Snapshot pattern (held vs justPressed)
│   ├── Camera.java           # Smooth follow camera + subtle shake
│   ├── SoundSynth.java       # Pure-Java PCM chiptune synth (javax.sound.sampled)
│   └── TamingStats.java      # Immutable Java record for crystal-driven taming upgrades
├── state/
│   ├── GameState.java        # State Pattern interface
│   ├── StateMachine.java     # Clean screen lifecycle transitions
│   ├── GameContext.java      # Dependency Injection container for shared services
│   ├── TitleState.java       # Animated title & hero picker
│   ├── WorldMapState.java    # Interactive overworld map menu to select any stage
│   ├── PlayingState.java     # Active gameplay, HUD, collisions & pause
│   └── VictoryState.java     # Celebration screen
├── world/
│   ├── TileType.java         # Rich enum encapsulating tile behaviors
│   ├── LevelData.java        # Immutable Java record for level metadata & ASCII grid
│   ├── LevelLibrary.java     # 9 handcrafted stages (2 Forest, 4 Lagoon/Water, 3 Sky stages)
│   └── TileMap.java          # ASCII parser, collision queries & culled tile renderer
├── entity/
│   ├── Entity.java           # Abstract base entity with AABB bounds
│   ├── Player.java           # Coyote time, jump buffer, variable jump, squash & stretch
│   ├── Projectile.java       # Pip's Ember Fireball & scaling Taming Orb projectiles
│   ├── Critter.java          # Wild patrolling Moss-Beetle & tamed companion follow AI
│   ├── Collectible.java      # Golden Acorns, Firefly Jars & violet Taming Crystals
│   ├── LightPole.java        # Unified Light Pole bug spawner & respawn checkpoint
│   ├── MovingPlatform.java   # Sideways-gliding sky platforms that carry the hero
│   └── Particle.java         # Dust puffs, sparkles, leaves & chimney smoke
└── gfx/
    ├── Palette.java          # Warm cozy color palette constants
    ├── PixelSprite.java      # Flyweight ASCII-to-BufferedImage sprite + flip cache
    ├── SpriteBank.java       # All 16x16 / 32x32 pixel sprites
    └── BackgroundRenderer.java # Layered parallax hills, pines, sunbeams & fireflies
```

## Ready to Code?

Open **[LEARNING_QUESTS.md](LEARNING_QUESTS.md)** for 6 structured intermediate Java quests — from designing Stage 1-3 and adding a double-jump power-up to building a file-based level loader and an Event Bus!
