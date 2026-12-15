package com.acornhop.core;

/**
 * Fixed-timestep game loop running simulation updates at a steady 60 Hz
 * while letting rendering run smoothly on Swing's repaint pipeline.
 *
 * Pattern: Fixed-Timestep Accumulator Loop (decouples physics from frame rate).
 */
public final class GameLoop implements Runnable {

    public static final int TARGET_TPS = 60;
    public static final double FIXED_DT = 1.0 / TARGET_TPS;
    private static final double MAX_FRAME_TIME = 0.1; // Prevent spiral of death on pauses

    private final Runnable tickCallback;
    private final Runnable renderCallback;

    private volatile boolean running;
    private Thread thread;

    private int currentFps;

    public GameLoop(Runnable tickCallback, Runnable renderCallback) {
        this.tickCallback = tickCallback;
        this.renderCallback = renderCallback;
    }

    public synchronized void start() {
        if (running) {
            return;
        }
        running = true;
        thread = new Thread(this, "AcornHop-GameLoop");
        thread.setDaemon(true);
        thread.start();
    }

    public synchronized void stop() {
        running = false;
        if (thread != null) {
            thread.interrupt();
        }
    }

    public int getCurrentFps() {
        return currentFps;
    }

    @Override
    public void run() {
        long previousTime = System.nanoTime();
        double accumulator = 0.0;

        int frames = 0;
        long fpsTimer = System.nanoTime();

        while (running) {
            long now = System.nanoTime();
            double frameTime = (now - previousTime) / 1_000_000_000.0;
            previousTime = now;

            if (frameTime > MAX_FRAME_TIME) {
                frameTime = MAX_FRAME_TIME;
            }
            accumulator += frameTime;

            while (accumulator >= FIXED_DT) {
                tickCallback.run();
                accumulator -= FIXED_DT;
            }

            renderCallback.run();
            frames++;

            if (now - fpsTimer >= 1_000_000_000L) {
                currentFps = frames;
                frames = 0;
                fpsTimer = now;
            }

            // Gentle sleep so we stay cozy on CPU usage (~60-120 FPS)
            try {
                Thread.sleep(2);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }
}
