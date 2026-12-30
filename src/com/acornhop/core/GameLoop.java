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
    private static final double MAX_FRAME_TIME = 0.08; // Prevent spiral of death on pauses
    private static final int MAX_TICKS_PER_FRAME = 3;

    private final Runnable tickCallback;
    private final Runnable renderCallback;
    private final boolean webMode;

    private volatile boolean running;
    private Thread thread;

    private int currentFps;

    public GameLoop(Runnable tickCallback, Runnable renderCallback) {
        this(tickCallback, renderCallback, false);
    }

    public GameLoop(Runnable tickCallback, Runnable renderCallback, boolean webMode) {
        this.tickCallback = tickCallback;
        this.renderCallback = renderCallback;
        this.webMode = webMode;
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

        long targetFrameNs = webMode ? 22_000_000L : 16_000_000L; // ~45 FPS smooth in browser WASM, 60 FPS desktop
        long minSleepMs = webMode ? 6L : 2L;

        while (running) {
            long loopStart = System.nanoTime();
            double frameTime = (loopStart - previousTime) / 1_000_000_000.0;
            previousTime = loopStart;

            if (frameTime > MAX_FRAME_TIME) {
                frameTime = MAX_FRAME_TIME;
            }
            accumulator += frameTime;

            int ticksRun = 0;
            while (accumulator >= FIXED_DT && ticksRun < MAX_TICKS_PER_FRAME) {
                tickCallback.run();
                accumulator -= FIXED_DT;
                ticksRun++;
            }
            if (ticksRun == MAX_TICKS_PER_FRAME && accumulator > FIXED_DT) {
                accumulator = 0.0;
            }

            if (ticksRun > 0) {
                renderCallback.run();
                frames++;
            }

            if (loopStart - fpsTimer >= 1_000_000_000L) {
                currentFps = frames;
                frames = 0;
                fpsTimer = loopStart;
            }

            // Sleep remaining frame budget so Swing EDT / browser event loop never starves
            long elapsedNs = System.nanoTime() - loopStart;
            long remainingMs = (targetFrameNs - elapsedNs) / 1_000_000L;
            long sleepMs = Math.max(minSleepMs, remainingMs);
            try {
                Thread.sleep(sleepMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }
}
