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
 * Swing canvas that renders the game onto a crisp 320x192 pixel-art buffer and
 * scales it up with nearest-neighbor filtering to fill the window cleanly.
 */
public final class GamePanel extends JPanel {

    private static final long serialVersionUID = 1L;
    public static final int DEFAULT_SCALE = 3;

    private final transient BufferedImage canvas;
    private final transient InputState input;
    private final transient StateMachine stateMachine;
    private final transient GameLoop gameLoop;

    public GamePanel() {
        this.canvas = new BufferedImage(
            GameContext.LOGICAL_WIDTH,
            GameContext.LOGICAL_HEIGHT,
            BufferedImage.TYPE_INT_ARGB
        );
        this.input = new InputState();
        this.stateMachine = new StateMachine();

        SpriteBank sprites = new SpriteBank();
        SoundSynth sound = new SoundSynth();
        GameContext ctx = new GameContext(sprites, sound, stateMachine);
        stateMachine.setState(new WorldMapState(ctx));

        this.gameLoop = new GameLoop(this::tick, this::repaint);

        setPreferredSize(new Dimension(
            GameContext.LOGICAL_WIDTH * DEFAULT_SCALE,
            GameContext.LOGICAL_HEIGHT * DEFAULT_SCALE
        ));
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
        synchronized (canvas) {
            stateMachine.render(cg);
        }
        cg.dispose();

        // Maintain exact 320:192 aspect ratio with nearest-neighbor pixel crispness
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);

        int panelW = getWidth();
        int panelH = getHeight();
        double scale = Math.min(
            (double) panelW / GameContext.LOGICAL_WIDTH,
            (double) panelH / GameContext.LOGICAL_HEIGHT
        );
        int drawW = (int) Math.round(GameContext.LOGICAL_WIDTH * scale);
        int drawH = (int) Math.round(GameContext.LOGICAL_HEIGHT * scale);
        int drawX = (panelW - drawW) / 2;
        int drawY = (panelH - drawH) / 2;

        g2.setColor(Palette.OUTLINE);
        g2.fillRect(0, 0, panelW, panelH);
        g2.drawImage(canvas, drawX, drawY, drawW, drawH, null);
    }
}
