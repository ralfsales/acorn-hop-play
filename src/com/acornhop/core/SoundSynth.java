package com.acornhop.core;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Zero-dependency procedural cozy chiptune sound synthesizer using javax.sound.sampled.
 * Generates warm triangle/sine tones asynchronously so audio never stalls the game loop.
 */
public final class SoundSynth {

    private static final float SAMPLE_RATE = 22050f;

    private final ExecutorService audioExecutor = new ThreadPoolExecutor(
        1, 2, 30L, TimeUnit.SECONDS,
        new ArrayBlockingQueue<>(3),
        r -> {
            Thread t = new Thread(r, "AcornHop-Audio");
            t.setDaemon(true);
            return t;
        },
        new ThreadPoolExecutor.DiscardOldestPolicy()
    );

    private volatile boolean muted = false;
    private volatile boolean audioUnavailable = false;
    private final AtomicInteger consecutiveAudioErrors = new AtomicInteger(0);

    public boolean isMuted() {
        return muted;
    }

    public void toggleMute() {
        muted = !muted;
    }

    public void playJump() {
        playSweep(310, 620, 0.11, 0.18, Wave.TRIANGLE);
    }

    public void playBounce() {
        playSweep(240, 880, 0.18, 0.22, Wave.SINE);
    }

    public void playAcorn() {
        playNotes(new double[]{659.25, 880.0}, 0.065, 0.16, Wave.TRIANGLE);
    }

    public void playFirefly() {
        playNotes(new double[]{587.33, 739.99, 880.0, 1174.66}, 0.075, 0.18, Wave.SINE);
    }

    public void playStomp() {
        playSweep(420, 160, 0.09, 0.20, Wave.TRIANGLE);
    }

    public void playHurt() {
        playSweep(260, 110, 0.20, 0.22, Wave.SQUARE);
    }

    public void playCheckpoint() {
        playNotes(new double[]{523.25, 659.25, 783.99}, 0.08, 0.16, Wave.SINE);
    }

    public void playLevelClear() {
        playNotes(new double[]{523.25, 659.25, 783.99, 1046.50, 783.99, 1046.50}, 0.095, 0.20, Wave.TRIANGLE);
    }

    public void playFireball() {
        playSweep(540, 180, 0.12, 0.19, Wave.SQUARE);
    }

    public void playTameShot() {
        playNotes(new double[]{523.25, 783.99}, 0.055, 0.15, Wave.SINE);
    }

    public void playCrystal() {
        playNotes(new double[]{783.99, 1046.50, 1318.51}, 0.06, 0.16, Wave.SINE);
    }

    public void playTameUpgrade() {
        playNotes(new double[]{523.25, 659.25, 783.99, 1046.50, 1318.51}, 0.075, 0.20, Wave.TRIANGLE);
    }

    public void playTamed() {
        playNotes(new double[]{587.33, 880.0, 1174.66}, 0.075, 0.18, Wave.SINE);
    }

    public void playAllyRevive() {
        playNotes(new double[]{440.0, 587.33, 880.0, 1174.66, 1318.51}, 0.07, 0.21, Wave.SINE);
    }

    public void playExtraLife() {
        playNotes(new double[]{659.25, 783.99, 1318.51, 1046.50, 1174.66, 1567.98}, 0.065, 0.20, Wave.TRIANGLE);
    }

    public void playHeal() {
        playNotes(new double[]{523.25, 659.25, 783.99}, 0.06, 0.17, Wave.SINE);
    }

    public void playAcornToss() {
        playSweep(380, 740, 0.09, 0.16, Wave.TRIANGLE);
    }

    public void playHappyChirp() {
        playNotes(new double[]{880.0, 1174.66, 1318.51, 1760.0, 1318.51, 1760.0}, 0.048, 0.18, Wave.SINE);
    }

    public void playPuzzleSolved() {
        playNotes(new double[]{523.25, 659.25, 783.99, 1046.50, 1318.51}, 0.08, 0.22, Wave.TRIANGLE);
    }

    public void playSeesawCreak() {
        playSweep(210, 145, 0.18, 0.16, Wave.TRIANGLE);
    }

    public void playMount() {
        playNotes(new double[]{440.0, 659.25}, 0.055, 0.17, Wave.TRIANGLE);
    }

    public void playDoubleJump() {
        playSweep(420, 920, 0.13, 0.19, Wave.SINE);
    }

    public void playWaterSplash() {
        playSweep(360, 130, 0.16, 0.20, Wave.TRIANGLE);
    }

    public void playWaterShot() {
        playSweep(480, 760, 0.10, 0.18, Wave.SINE);
    }

    public void playVineShot() {
        playNotes(new double[]{392.0, 523.25}, 0.05, 0.16, Wave.TRIANGLE);
    }

    public void playVineWrap() {
        playNotes(new double[]{330.0, 440.0, 659.25}, 0.055, 0.18, Wave.TRIANGLE);
    }

    public void playSteam() {
        playSweep(760, 240, 0.16, 0.15, Wave.TRIANGLE);
    }

    public void playFreeze() {
        playNotes(new double[]{987.77, 1318.51, 1567.98}, 0.05, 0.16, Wave.SINE);
    }

    public void playResist() {
        playSweep(240, 170, 0.08, 0.13, Wave.SINE);
    }

    public void playSuperEffective() {
        playNotes(new double[]{587.33, 880.0, 1174.66}, 0.055, 0.21, Wave.SQUARE);
    }

    public void playSlam() {
        playSweep(210, 65, 0.16, 0.24, Wave.SQUARE);
    }

    public void playShatter() {
        playNotes(new double[]{320.0, 180.0, 110.0}, 0.045, 0.23, Wave.SQUARE);
    }

    public void playBossRoar() {
        playSweep(280, 95, 0.28, 0.24, Wave.SQUARE);
    }

    public void playBossShieldBreak() {
        playNotes(new double[]{880.0, 1174.66, 1567.98, 1046.50}, 0.055, 0.22, Wave.TRIANGLE);
    }

    public void playBossLaser() {
        playSweep(640, 260, 0.12, 0.17, Wave.SQUARE);
    }

    public void playBossDefeat() {
        playNotes(new double[]{523.25, 659.25, 783.99, 1046.50, 987.77, 1046.50, 1318.51, 1567.98}, 0.09, 0.23, Wave.TRIANGLE);
    }

    private enum Wave {
        SINE, TRIANGLE, SQUARE
    }

    private void playSweep(double startHz, double endHz, double seconds, double volume, Wave wave) {
        if (muted || audioUnavailable) {
            return;
        }
        audioExecutor.submit(() -> {
            int totalSamples = (int) (SAMPLE_RATE * seconds);
            byte[] buffer = new byte[totalSamples];
            double phase = 0.0;
            for (int i = 0; i < totalSamples; i++) {
                double progress = (double) i / totalSamples;
                double freq = startHz + (endHz - startHz) * progress;
                phase += (2.0 * Math.PI * freq) / SAMPLE_RATE;
                double env = Math.sin(Math.PI * progress); // Soft attack & release
                double sample = sampleWave(wave, phase) * env * volume;
                buffer[i] = (byte) Math.max(-127, Math.min(127, (int) (sample * 127)));
            }
            writePcm(buffer);
        });
    }

    private void playNotes(double[] frequencies, double noteSeconds, double volume, Wave wave) {
        if (muted || audioUnavailable) {
            return;
        }
        audioExecutor.submit(() -> {
            int samplesPerNote = (int) (SAMPLE_RATE * noteSeconds);
            byte[] buffer = new byte[samplesPerNote * frequencies.length];
            int cursor = 0;
            for (double freq : frequencies) {
                double phase = 0.0;
                for (int i = 0; i < samplesPerNote; i++) {
                    double progress = (double) i / samplesPerNote;
                    phase += (2.0 * Math.PI * freq) / SAMPLE_RATE;
                    double env = Math.pow(1.0 - progress, 0.65) * Math.min(1.0, progress * 14.0);
                    double sample = sampleWave(wave, phase) * env * volume;
                    buffer[cursor++] = (byte) Math.max(-127, Math.min(127, (int) (sample * 127)));
                }
            }
            writePcm(buffer);
        });
    }

    private static double sampleWave(Wave wave, double phase) {
        return switch (wave) {
            case SINE -> Math.sin(phase);
            case TRIANGLE -> (2.0 / Math.PI) * Math.asin(Math.sin(phase));
            case SQUARE -> Math.sin(phase) >= 0 ? 0.65 : -0.65;
        };
    }

    private void writePcm(byte[] data) {
        if (audioUnavailable) {
            return;
        }
        AudioFormat format = new AudioFormat(SAMPLE_RATE, 8, 1, true, false);
        try (SourceDataLine line = AudioSystem.getSourceDataLine(format)) {
            line.open(format, Math.max(1024, data.length));
            line.start();
            line.write(data, 0, data.length);
            line.drain();
            consecutiveAudioErrors.set(0);
        } catch (Exception ignored) {
            // Gracefully disable audio if no mixer/audio device is present (e.g., headless CI or browser JVM)
            if (consecutiveAudioErrors.incrementAndGet() >= 2) {
                audioUnavailable = true;
            }
        }
    }
}
