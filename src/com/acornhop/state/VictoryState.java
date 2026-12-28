package com.acornhop.state;

import com.acornhop.core.InputState;
import com.acornhop.core.TamingStats;
import com.acornhop.gfx.BackgroundRenderer;
import com.acornhop.gfx.Palette;
import com.acornhop.gfx.PixelSprite;
import com.acornhop.world.LevelData;
import com.acornhop.world.TileMap;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;

/**
 * Cozy celebration screen shown after clearing all forest stages.
 */
public final class VictoryState implements GameState {

    private static final Font TITLE_FONT = new Font(Font.MONOSPACED, Font.BOLD, 16);
    private static final Font BODY_FONT = new Font(Font.MONOSPACED, Font.BOLD, 9);
    private static final Font HINT_FONT = new Font(Font.MONOSPACED, Font.PLAIN, 8);

    private final GameContext ctx;
    private final BackgroundRenderer bg;
    private final int acorns;
    private final int fireflies;
    private final int maxFireflies;
    private final int crystals;
    private final int tamedFriends;
    private double time;

    public VictoryState(GameContext ctx, int acorns, int fireflies, int maxFireflies, int crystals, int tamedFriends) {
        this.ctx = ctx;
        this.bg = new BackgroundRenderer(GameContext.LOGICAL_WIDTH, GameContext.LOGICAL_HEIGHT);
        this.acorns = acorns;
        this.fireflies = fireflies;
        this.maxFireflies = maxFireflies;
        this.crystals = crystals;
        this.tamedFriends = tamedFriends;
    }

    @Override
    public void update(double dt, InputState input) {
        time += dt;
        bg.update(dt);

        if (input.isJustPressed(KeyEvent.VK_ENTER) || input.isJustPressed(KeyEvent.VK_SPACE)) {
            ctx.sound().playCheckpoint();
            ctx.states().setState(new PlayingState(ctx));
        } else if (input.isJustPressed(KeyEvent.VK_ESCAPE)) {
            ctx.states().setState(new WorldMapState(ctx));
        }
    }

    @Override
    public void render(Graphics2D g) {
        int w = GameContext.LOGICAL_WIDTH;
        int h = GameContext.LOGICAL_HEIGHT;

        bg.render(g, time * 10.0, LevelData.Theme.TWILIGHT);

        int floorY = h - 32;
        for (int x = 0; x < w; x += TileMap.TILE_SIZE) {
            g.drawImage(ctx.sprites().tileGrass.image(), x, floorY, null);
            g.drawImage(ctx.sprites().tileDirt.image(), x, floorY + 16, null);
        }

        // Cozy cabin, celebratory hero & a happy tamed beetle friend!
        g.drawImage(ctx.sprites().cozyCabin.image(), w / 2 + 24, floorY - 32, null);
        g.drawImage(ctx.sprites().lightPoleOff.image(), w / 2 - 58, floorY - 16, null);
        if (tamedFriends > 0) {
            PixelSprite friendSprite = ((int) (time * 6) % 2 == 0)
                ? ctx.sprites().beetleTamed0
                : ctx.sprites().beetleTamed1;
            g.drawImage(friendSprite.image(false), w / 2 - 36, floorY - 14, null);
            g.drawImage(ctx.sprites().miniHeart.image(), w / 2 - 31, floorY - 19, null);
        }

        int hop = (int) Math.abs(Math.sin(time * 6.5) * 9);
        var heroSprites = ctx.sprites().hero(ctx.heroKind());
        PixelSprite sprite = hop > 3 ? heroSprites.jump() : heroSprites.idle0();
        g.drawImage(sprite.image(false), w / 2 - 14, floorY - 16 - hop, null);
    }

    @Override
    public void renderHudHd(Graphics2D g) {
        int w = GameContext.LOGICAL_WIDTH;
        int h = GameContext.LOGICAL_HEIGHT;

        // Celebration card in crisp HD typography
        int boxW = 232;
        int boxH = 98;
        int bx = (w - boxW) / 2;
        int by = 18;
        g.setColor(Palette.UI_BG);
        g.fillRoundRect(bx, by, boxW, boxH, 10, 10);
        g.setColor(Palette.UI_BORDER);
        g.drawRoundRect(bx, by, boxW, boxH, 10, 10);

        g.setFont(TITLE_FONT);
        drawCentered(g, "WORLD 1 CLEARED!", w / 2, by + 20, Palette.TEXT_GOLD);

        TamingStats taming = TamingStats.forCrystals(crystals);
        g.setFont(BODY_FONT);
        drawCentered(g, "Clockwork Queen Defeated!", w / 2, by + 35, Palette.TAME_PINK);
        drawCentered(g, "Golden Acorns : " + acorns, w / 2, by + 48, Palette.TEXT_CREAM);
        drawCentered(g, "Firefly Jars  : " + fireflies + " / " + maxFireflies, w / 2, by + 60, Palette.FIREFLY_CORE);
        drawCentered(g, "Ally Slots    : " + taming.maxSlots() + " / 3  |  Tamed: " + tamedFriends, w / 2, by + 73, Palette.TEXT_VIOLET);

        String rating = (fireflies >= maxFireflies)
            ? "Forest Legend! Every firefly found!"
            : "Hero of the Glade! Replay stages on the World Map!";
        g.setFont(HINT_FONT);
        drawCentered(g, rating, w / 2, by + 89, Palette.TEXT_MINT);

        drawCentered(g, "ENTER / SPACE: Play Again    ESC: World Map", w / 2, h - 6, Palette.TEXT_CREAM);
    }

    private static void drawCentered(Graphics2D g, String text, int cx, int y, Color color) {
        FontMetrics fm = g.getFontMetrics();
        int x = cx - fm.stringWidth(text) / 2;
        g.setColor(Palette.OUTLINE);
        g.drawString(text, x + 1, y + 1);
        g.setColor(color);
        g.drawString(text, x, y);
    }
}
