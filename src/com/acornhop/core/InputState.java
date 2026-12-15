package com.acornhop.core;

import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.util.BitSet;

/**
 * Captures keyboard state cleanly each simulation tick.
 *
 * Controls:
 *  - A / D / Left / Right : Move
 *  - Space                : Jump / Double Jump / Fly Up
 *  - W / Up               : Aim Up (direction only)
 *  - S / Down             : Aim Down / Mid-air Ground Slam / Fly Down
 *  - E (or J)             : Primary Attack (Fox: Fireball, Frog: Water Shot)
 *  - Q (or K)             : Secondary Attack (Fox: Taming Orb, Frog: Grass Vine Shot)
 *  - V (or Shift)         : Ride / Dismount Ally
 */
public final class InputState implements KeyListener {

    private final BitSet rawDown = new BitSet(512);
    private final BitSet current = new BitSet(512);
    private final BitSet previous = new BitSet(512);

    /** Call once at the beginning of every fixed simulation tick. */
    public synchronized void poll() {
        previous.clear();
        previous.or(current);

        current.clear();
        current.or(rawDown);
    }

    public synchronized void clearAll() {
        rawDown.clear();
        current.clear();
        previous.clear();
    }

    public boolean isHeld(int keyCode) {
        return keyCode >= 0 && keyCode < 512 && current.get(keyCode);
    }

    public boolean isJustPressed(int keyCode) {
        return keyCode >= 0 && keyCode < 512 && current.get(keyCode) && !previous.get(keyCode);
    }

    public boolean isJustReleased(int keyCode) {
        return keyCode >= 0 && keyCode < 512 && !current.get(keyCode) && previous.get(keyCode);
    }

    public boolean isLeftHeld() {
        return isHeld(KeyEvent.VK_LEFT) || isHeld(KeyEvent.VK_A);
    }

    public boolean isRightHeld() {
        return isHeld(KeyEvent.VK_RIGHT) || isHeld(KeyEvent.VK_D);
    }

    /** Spacebar is dedicated to jumping (W / Up are strictly directional). */
    public boolean isJumpHeld() {
        return isHeld(KeyEvent.VK_SPACE);
    }

    public boolean isJumpJustPressed() {
        return isJustPressed(KeyEvent.VK_SPACE);
    }

    public boolean isUpHeld() {
        return isHeld(KeyEvent.VK_UP) || isHeld(KeyEvent.VK_W);
    }

    public boolean isDownHeld() {
        return isHeld(KeyEvent.VK_DOWN) || isHeld(KeyEvent.VK_S);
    }

    public boolean isDownJustPressed() {
        return isJustPressed(KeyEvent.VK_DOWN) || isJustPressed(KeyEvent.VK_S);
    }

    /** Primary attack (E / J): Fox Fireball or Frog Water Shot. */
    public boolean isFireHeld() {
        return isHeld(KeyEvent.VK_E) || isHeld(KeyEvent.VK_J);
    }

    public boolean isFireJustPressed() {
        return isJustPressed(KeyEvent.VK_E) || isJustPressed(KeyEvent.VK_J);
    }

    public boolean isFireJustReleased() {
        return isJustReleased(KeyEvent.VK_E) || isJustReleased(KeyEvent.VK_J);
    }

    /** Secondary attack (Q / K): Fox Taming Orb or Frog Grass Vine Shot. */
    public boolean isTameHeld() {
        return isHeld(KeyEvent.VK_Q) || isHeld(KeyEvent.VK_K);
    }

    public boolean isTameJustPressed() {
        return isJustPressed(KeyEvent.VK_Q) || isJustPressed(KeyEvent.VK_K);
    }

    public boolean isTameJustReleased() {
        return isJustReleased(KeyEvent.VK_Q) || isJustReleased(KeyEvent.VK_K);
    }

    public boolean isMountJustPressed() {
        return isJustPressed(KeyEvent.VK_V) || isJustPressed(KeyEvent.VK_SHIFT);
    }

    @Override
    public synchronized void keyPressed(KeyEvent e) {
        int code = e.getKeyCode();
        if (code >= 0 && code < 512) {
            rawDown.set(code);
        }
    }

    @Override
    public synchronized void keyReleased(KeyEvent e) {
        int code = e.getKeyCode();
        if (code >= 0 && code < 512) {
            rawDown.clear(code);
        }
    }

    @Override
    public void keyTyped(KeyEvent e) {
        // Unused
    }
}
