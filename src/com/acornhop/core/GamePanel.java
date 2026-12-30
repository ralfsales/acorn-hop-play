package com.acornhop.core;

import com.acornhop.gfx.Palette;
import com.acornhop.gfx.SpriteBank;
import com.acornhop.state.GameContext;
import com.acornhop.state.GameState;
import com.acornhop.state.StateMachine;
import com.acornhop.state.WorldMapState;

import javax.swing.JPanel;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;

/**
 * Dual-pass HD Pixel-Art canvas (Celeste / Stardew Valley style):
 *  1. Pass 1 renders the entire world onto an authentic 400x224 pixel-art buffer (no vector smoothing!)
 *     and scales it 3x nearest-neighbor into the 1200x672 display buffer.
 *  2. Pass 2 renders all HUD bars, labels, banners, and menus directly at 3x HD (1200x672)
 *     so typography stays razor-sharp while the game world keeps 100% crisp retro pixel-art edges!
 */
public final class GamePanel extends JPanel {

    private static final long serialVersionUID = 1L;
    public static final int RENDER_SCALE = GameContext.RENDER_SCALE;
    public static final int BUFFER_WIDTH = GameContext.LOGICAL_WIDTH * RENDER_SCALE;
    public static final int BUFFER_HEIGHT = GameContext.LOGICAL_HEIGHT * RENDER_SCALE;

    private final transient BufferedImage pixelCanvas;
    private final transient BufferedImage hdCanvas;
    private final transient InputState input;
    private final transient StateMachine stateMachine;
    private final transient GameLoop gameLoop;

    public GamePanel() {
        this.pixelCanvas = new BufferedImage(
            GameContext.LOGICAL_WIDTH,
            GameContext.LOGICAL_HEIGHT,
            BufferedImage.TYPE_INT_ARGB
        );
        this.hdCanvas = new BufferedImage(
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
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
            }
        });
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                input.clearAll();
            }
        });
    }

    /** Renders any GameState through the exact dual-pass Pixel-World + HD-Text pipeline into a 1200x672 image. */
    public static BufferedImage renderStateToHd(GameState state) {
        BufferedImage px = new BufferedImage(GameContext.LOGICAL_WIDTH, GameContext.LOGICAL_HEIGHT, BufferedImage.TYPE_INT_ARGB);
        BufferedImage hd = new BufferedImage(BUFFER_WIDTH, BUFFER_HEIGHT, BufferedImage.TYPE_INT_ARGB);
        renderDualPass(px, hd, state::render, state::renderHudHd);
        return hd;
    }

    @FunctionalInterface
    private interface RenderPass {
        void draw(Graphics2D g);
    }

    private static void renderDualPass(BufferedImage pixelBuf, BufferedImage hdBuf, RenderPass worldPass, RenderPass hudPass) {
        // Pass 1: Authentic pixel-art world (400x224, zero vector antialiasing!)
        Graphics2D pg = pixelBuf.createGraphics();
        pg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        pg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        pg.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
        worldPass.draw(pg);
        pg.dispose();

        // Pass 2: Upscale pixel world 3x nearest-neighbor, then overlay crisp 3x HD text & UI!
        Graphics2D hg = hdBuf.createGraphics();
        hg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        hg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        hg.drawImage(pixelBuf, 0, 0, BUFFER_WIDTH, BUFFER_HEIGHT, null);

        hg.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        hg.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        hg.scale(RENDER_SCALE, RENDER_SCALE);
        hudPass.draw(hg);
        hg.dispose();
    }

    public void start() {
        requestFocusInWindow();
        gameLoop.start();
    }

    private void tick() {
        input.poll();
        synchronized (hdCanvas) {
            stateMachine.update(GameLoop.FIXED_DT, input);
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        synchronized (hdCanvas) {
            renderDualPass(pixelCanvas, hdCanvas, stateMachine::render, stateMachine::renderHudHd);
        }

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
        g2.drawImage(hdCanvas, drawX, drawY, drawW, drawH, null);
    }
}
