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

    /** Renders the authentic 400x224 pixel-art world (scaled crisp nearest-neighbor to HD). */
    void render(Graphics2D g);

    /** Renders HUD, labels, banners, and menus at native 3x HD resolution for razor-sharp text. */
    default void renderHudHd(Graphics2D g) {}
}
