package com.acornhop.core;

import com.acornhop.gfx.Palette;
import com.acornhop.gfx.SpriteBank;
import com.acornhop.state.GameContext;
import com.acornhop.state.StateMachine;
import com.acornhop.state.WorldMapState;

import javax.swing.JPanel;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.image.BufferedImage;

/**
 * Swing canvas that renders Acorn Hop in crisp 3x HD Pixel-Art (1200x672 native buffer
 * over a 400x224 16:9 widescreen logical viewport): pixel-art sprites stay razor-sharp
 * via nearest-neighbor sampling while typography, HUD cards, lighting, and curved backdrops
 * render cleanly at full 3x HD resolution.
 */
public final class GamePanel extends JPanel {

    private static final long serialVersionUID = 1L;
    public static final int RENDER_SCALE = GameContext.RENDER_SCALE;
    public static final int BUFFER_WIDTH = GameContext.LOGICAL_WIDTH * RENDER_SCALE;
    public static final int BUFFER_HEIGHT = GameContext.LOGICAL_HEIGHT * RENDER_SCALE;

    private final transient BufferedImage canvas;
    private final transient InputState input;
    private final transient StateMachine stateMachine;
    private final transient GameLoop gameLoop;

    public GamePanel() {
        this.canvas = new BufferedImage(
            BUFFER_WIDTH,
            BUFFER_HEIGHT,
            BufferedImage.TYPE_INT_ARGB
        );
        this.input = new InputState();
        this.stateMachine = new StateMachine();

        SpriteBank sprites = new SpriteBank();
        SoundSynth sound = new SoundSynth();
        GameContext ctx = new GameContext(sprites, sound, stateMachine);
        stateMachine.setState(new WorldMapState(ctx));

        this.gameLoop = new GameLoop(this::tick, this::repaint);

        setPreferredSize(new Dimension(BUFFER_WIDTH, BUFFER_HEIGHT));
        setBackground(Palette.OUTLINE);
        setFocusable(true);
        addKeyListener(input);
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                input.clearAll();
            }
        });
    }

    /** Configures a Graphics2D context for HD Pixel-Art rendering at {@code scale}x logical resolution. */
    public static void configureHdGraphics(Graphics2D cg, double scale) {
        cg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        cg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        cg.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        cg.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        cg.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        cg.scale(scale, scale);
    }

    public void start() {
        requestFocusInWindow();
        gameLoop.start();
    }

    private void tick() {
        input.poll();
        synchronized (canvas) {
            stateMachine.update(GameLoop.FIXED_DT, input);
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        Graphics2D cg = canvas.createGraphics();
        configureHdGraphics(cg, RENDER_SCALE);
        synchronized (canvas) {
            stateMachine.render(cg);
        }
        cg.dispose();

        // Maintain exact 400:224 (16:9) aspect ratio inside the resizable window
        Graphics2D g2 = (Graphics2D) g;
        int panelW = getWidth();
        int panelH = getHeight();
        boolean nativeSize = (panelW == BUFFER_WIDTH && panelH == BUFFER_HEIGHT);
        g2.setRenderingHint(
            RenderingHints.KEY_INTERPOLATION,
            nativeSize ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR : RenderingHints.VALUE_INTERPOLATION_BILINEAR
        );

        double scale = Math.min(
            (double) panelW / BUFFER_WIDTH,
            (double) panelH / BUFFER_HEIGHT
        );
        int drawW = (int) Math.round(BUFFER_WIDTH * scale);
        int drawH = (int) Math.round(BUFFER_HEIGHT * scale);
        int drawX = (panelW - drawW) / 2;
        int drawY = (panelH - drawH) / 2;

        g2.setColor(Palette.OUTLINE);
        g2.fillRect(0, 0, panelW, panelH);
        g2.drawImage(canvas, drawX, drawY, drawW, drawH, null);
    }
}
