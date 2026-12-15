package com.acornhop.state;

import com.acornhop.core.InputState;

import java.awt.Graphics2D;

/**
 * State Pattern interface for distinct game screens (Title, Playing, Victory).
 */
public interface GameState {

    default void onEnter() {}

    default void onExit() {}

    void update(double dt, InputState input);

    void render(Graphics2D g);
}
