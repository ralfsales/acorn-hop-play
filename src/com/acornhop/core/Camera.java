package com.acornhop.core;

/**
 * Smooth-following 2D camera with world clamping and subtle cozy bounce/shake.
 */
public final class Camera {

    private double x;
    private double y;
    private final int viewportWidth;
    private final int viewportHeight;

    private double shakeTimer;
    private double shakeIntensity;

    public Camera(int viewportWidth, int viewportHeight) {
        this.viewportWidth = viewportWidth;
        this.viewportHeight = viewportHeight;
    }

    public void snapTo(double targetCenterX, double targetCenterY, int worldWidth, int worldHeight) {
        this.x = clamp(targetCenterX - viewportWidth / 2.0, 0, Math.max(0, worldWidth - viewportWidth));
        this.y = clamp(targetCenterY - viewportHeight / 2.0, 0, Math.max(0, worldHeight - viewportHeight));
    }

    public void follow(double targetCenterX, double targetCenterY, int worldWidth, int worldHeight, double dt) {
        double desiredX = clamp(targetCenterX - viewportWidth * 0.42, 0, Math.max(0, worldWidth - viewportWidth));
        double desiredY = clamp(targetCenterY - viewportHeight * 0.56, 0, Math.max(0, worldHeight - viewportHeight));

        double smooth = Math.min(1.0, dt * 8.5);
        x += (desiredX - x) * smooth;
        y += (desiredY - y) * smooth;

        if (shakeTimer > 0) {
            shakeTimer = Math.max(0, shakeTimer - dt);
        }
    }

    public void triggerShake(double intensity, double durationSeconds) {
        this.shakeIntensity = Math.max(this.shakeIntensity, intensity);
        this.shakeTimer = Math.max(this.shakeTimer, durationSeconds);
    }

    public int getRenderX() {
        double offset = shakeTimer > 0 ? Math.sin(shakeTimer * 70.0) * shakeIntensity : 0;
        return (int) Math.round(x + offset);
    }

    public int getRenderY() {
        double offset = shakeTimer > 0 ? Math.cos(shakeTimer * 85.0) * shakeIntensity : 0;
        return (int) Math.round(y + offset);
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
