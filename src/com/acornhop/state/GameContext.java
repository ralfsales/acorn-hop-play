package com.acornhop.state;

import com.acornhop.core.InputState;
import com.acornhop.core.SoundSynth;
import com.acornhop.gfx.SpriteBank;

import java.util.HashSet;
import java.util.Set;

/**
 * Shared immutable/mutable services passed to every GameState (Dependency Injection).
 */
public final class GameContext {

    public static final int LOGICAL_WIDTH = 320;
    public static final int LOGICAL_HEIGHT = 192;

    public static final int STARTING_LIVES = 3;
    public static final int MAX_LIVES = 9;

    private final SpriteBank sprites;
    private final SoundSynth sound;
    private final StateMachine stateMachine;
    private SpriteBank.HeroKind heroKind = SpriteBank.HeroKind.FOX;
    private int selectedLevelIndex;
    private int lives = STARTING_LIVES;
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

    public void markLevelCleared(int index) { clearedLevels.add(index); }
    public boolean isLevelCleared(int index) { return clearedLevels.contains(index); }
    public int clearedCount() { return clearedLevels.size(); }

    public boolean isValidInput(InputState input) {
        return input != null;
    }
}
