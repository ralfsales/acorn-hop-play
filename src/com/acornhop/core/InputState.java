package com.acornhop.core;

import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.util.BitSet;

/**
 * Captures keyboard state cleanly each simulation tick.
 *
 * Two-hand ergonomic control layout:
 *  - Arrow Keys : Move (Left/Right) & Aim / Ground Slam / Fly (Up/Down)
 *  - Space      : Jump / Double Jump / Fly Up
 *  - F          : Primary Attack (Fox: Fireball, Frog: Water Shot)
 *  - D          : Secondary Attack (Fox: Taming Orb, Frog: Grass Vine Shot)
 *  - A          : Switch Hero (Pip the Fox <-> Bramble the Frog)
 *  - S          : Ride / Dismount Ally
 *  - W          : Switch / Cycle Active Ally (swap mount or choose lead ally!)
 *  - E          : Release Active Ally (frees slot to tame another; Map while paused)
 *  - Q / R / M  : Pause (Q/Esc), Respawn (R), Mute Sound (M)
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
        return isHeld(KeyEvent.VK_LEFT);
    }

    public boolean isRightHeld() {
        return isHeld(KeyEvent.VK_RIGHT);
    }

    public boolean isJumpHeld() {
        return isHeld(KeyEvent.VK_SPACE);
    }

    public boolean isJumpJustPressed() {
        return isJustPressed(KeyEvent.VK_SPACE);
    }

    public boolean isUpHeld() {
        return isHeld(KeyEvent.VK_UP);
    }

    public boolean isDownHeld() {
        return isHeld(KeyEvent.VK_DOWN);
    }

    public boolean isDownJustPressed() {
        return isJustPressed(KeyEvent.VK_DOWN);
    }

    /** Primary attack (F): Fox Fireball or Frog Water Shot. */
    public boolean isFireHeld() {
        return isHeld(KeyEvent.VK_F);
    }

    public boolean isFireJustPressed() {
        return isJustPressed(KeyEvent.VK_F);
    }

    public boolean isFireJustReleased() {
        return isJustReleased(KeyEvent.VK_F);
    }

    /** Secondary attack (D): Fox Taming Orb or Frog Grass Vine Shot. */
    public boolean isTameHeld() {
        return isHeld(KeyEvent.VK_D);
    }

    public boolean isTameJustPressed() {
        return isJustPressed(KeyEvent.VK_D);
    }

    public boolean isTameJustReleased() {
        return isJustReleased(KeyEvent.VK_D);
    }

    /** Switch hero (A): Pip the Fox <-> Bramble the Frog. */
    public boolean isSwitchHeroJustPressed() {
        return isJustPressed(KeyEvent.VK_A);
    }

    /** Ride / Dismount ally (S). */
    public boolean isMountJustPressed() {
        return isJustPressed(KeyEvent.VK_S);
    }

    /** Switch / cycle between tamed allies (W). */
    public boolean isSwitchAllyJustPressed() {
        return isJustPressed(KeyEvent.VK_W);
    }

    /** Pause / Resume (Q or Esc). */
    public boolean isPauseJustPressed() {
        return isJustPressed(KeyEvent.VK_Q) || isJustPressed(KeyEvent.VK_ESCAPE);
    }

    /** Mute / Unmute audio (M). */
    public boolean isMuteJustPressed() {
        return isJustPressed(KeyEvent.VK_M);
    }

    /** Release active/mounted tamed ally (E during gameplay) to free an ally slot. */
    public boolean isReleaseAllyJustPressed() {
        return isJustPressed(KeyEvent.VK_E);
    }

    /** Return to World Map while paused (E). */
    public boolean isTitleJustPressed() {
        return isJustPressed(KeyEvent.VK_E);
    }

    /** Respawn at last Light Pole checkpoint (R). */
    public boolean isRespawnJustPressed() {
        return isJustPressed(KeyEvent.VK_R);
    }

    /** Open / Close Firefly Jar Upgrade Menu (U). */
    public boolean isUpgradeMenuJustPressed() {
        return isJustPressed(KeyEvent.VK_U);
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
