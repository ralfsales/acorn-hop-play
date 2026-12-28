package com.acornhop.state;

import com.acornhop.core.InputState;

import java.awt.Graphics2D;

/**
 * Coordinates clean lifecycle transitions between {@link GameState} implementations.
 */
public final class StateMachine {

    private GameState current;

    public void setState(GameState next) {
        if (current != null) {
            current.onExit();
        }
        current = next;
        if (current != null) {
            current.onEnter();
        }
    }

    public void update(double dt, InputState input) {
        if (current != null) {
            current.update(dt, input);
        }
    }

    public void render(Graphics2D g) {
        if (current != null) {
            current.render(g);
        }
    }

    public void renderHudHd(Graphics2D g) {
        if (current != null) {
            current.renderHudHd(g);
        }
    }

    public GameState getCurrent() {
        return current;
    }
}
