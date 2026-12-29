package com.acornhop.state;

import com.acornhop.core.InputState;
import com.acornhop.core.SoundSynth;
import com.acornhop.core.UpgradeCatalog;
import com.acornhop.gfx.SpriteBank;

import java.util.HashSet;
import java.util.Set;

/**
 * Shared immutable/mutable services passed to every GameState (Dependency Injection).
 */
public final class GameContext {

    /** Widescreen 16:9 logical viewport (25 x 14 tiles) rendered at 3x HD (1200x672). */
    public static final int LOGICAL_WIDTH = 400;
    public static final int LOGICAL_HEIGHT = 224;
    public static final int RENDER_SCALE = 3;

    public static final int STARTING_LIVES = 3;
    public static final int MAX_LIVES = 9;
    public static final int STARTING_MAX_HEARTS = 5;
    public static final int MAX_HEARTS_CAP = 10;
    public static final int STARTING_ALLY_SLOTS = 1;
    public static final int MAX_ALLY_SLOTS_CAP = 2;

    private final SpriteBank sprites;
    private final SoundSynth sound;
    private final StateMachine stateMachine;
    private SpriteBank.HeroKind heroKind = SpriteBank.HeroKind.FOX;
    private int selectedLevelIndex;
    private int lives = STARTING_LIVES;
    private int maxHearts = STARTING_MAX_HEARTS;
    private int maxAllySlots = STARTING_ALLY_SLOTS;
    private int fireflyJars;
    private int lifetimeFireflyJars;
    private final Set<Integer> clearedLevels = new HashSet<>();

    public GameContext(SpriteBank sprites, SoundSynth sound, StateMachine stateMachine) {
        this.sprites = sprites;
        this.sound = sound;
        this.stateMachine = stateMachine;
    }

    public SpriteBank sprites() { return sprites; }
    public SoundSynth sound() { return sound; }
    public StateMachine states() { return stateMachine; }

    public SpriteBank.HeroKind heroKind() { return heroKind; }
    public void setHeroKind(SpriteBank.HeroKind kind) { this.heroKind = kind; }
    public void toggleHeroKind() { this.heroKind = this.heroKind.next(); }

    public int selectedLevelIndex() { return selectedLevelIndex; }
    public void setSelectedLevelIndex(int index) { this.selectedLevelIndex = Math.max(0, index); }

    public int lives() { return lives; }
    public void addLife() { lives = Math.min(MAX_LIVES, lives + 1); }
    public void loseLife() { lives = Math.max(0, lives - 1); }
    public void resetLives() { lives = STARTING_LIVES; }

    public int maxHearts() { return maxHearts; }
    public boolean canUpgradeMaxHearts() { return maxHearts < MAX_HEARTS_CAP; }
    public boolean upgradeMaxHearts() {
        if (!canUpgradeMaxHearts()) {
            return false;
        }
        maxHearts++;
        return true;
    }

    public int maxAllySlots() { return maxAllySlots; }
    public boolean canUpgradeAllySlots() { return maxAllySlots < MAX_ALLY_SLOTS_CAP; }
    public boolean upgradeAllySlots() {
        if (!canUpgradeAllySlots()) {
            return false;
        }
        maxAllySlots = Math.min(MAX_ALLY_SLOTS_CAP, maxAllySlots + 1);
        return true;
    }

    public int fireflyJars() { return fireflyJars; }
    public int lifetimeFireflyJars() { return lifetimeFireflyJars; }
    public void addFireflyJar() {
        fireflyJars++;
        lifetimeFireflyJars++;
    }
    public boolean spendFireflyJars(int cost) {
        if (cost <= 0 || fireflyJars < cost) {
            return false;
        }
        fireflyJars -= cost;
        return true;
    }
    public boolean canAffordHeartUpgrade() {
        return fireflyJars >= UpgradeCatalog.HEART_UPGRADE_COST && canUpgradeMaxHearts();
    }
    public boolean canAffordAllySlotUpgrade() {
        return fireflyJars >= UpgradeCatalog.ALLY_SLOT_UPGRADE_COST && canUpgradeAllySlots();
    }
    public boolean canAffordAnyUpgrade() {
        return canAffordHeartUpgrade() || canAffordAllySlotUpgrade();
    }

    public void markLevelCleared(int index) { clearedLevels.add(index); }
    public boolean isLevelCleared(int index) { return clearedLevels.contains(index); }
    public int clearedCount() { return clearedLevels.size(); }

    public boolean isValidInput(InputState input) {
        return input != null;
    }
}
