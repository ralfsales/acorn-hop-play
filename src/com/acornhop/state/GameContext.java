package com.acornhop.state;

import com.acornhop.core.InputState;
import com.acornhop.core.SoundSynth;
import com.acornhop.gfx.SpriteBank;

/**
 * Shared immutable/mutable services passed to every GameState (Dependency Injection).
 */
public final class GameContext {

    public static final int LOGICAL_WIDTH = 320;
    public static final int LOGICAL_HEIGHT = 192;

    private final SpriteBank sprites;
    private final SoundSynth sound;
    private final StateMachine stateMachine;
    private SpriteBank.HeroKind heroKind = SpriteBank.HeroKind.FOX;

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

    public boolean isValidInput(InputState input) {
        return input != null;
    }
}
