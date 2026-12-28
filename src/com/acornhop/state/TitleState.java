package com.acornhop.state;

import com.acornhop.core.InputState;
import com.acornhop.gfx.BackgroundRenderer;
import com.acornhop.gfx.Palette;
import com.acornhop.gfx.PixelSprite;
import com.acornhop.gfx.SpriteBank;
import com.acornhop.world.LevelData;
import com.acornhop.world.TileMap;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;

/**
 * Cozy animated title screen where you choose between Pip the Fox and Bramble the Frog.
 */
public final class TitleState implements GameState {

    private final GameContext ctx;
    private final BackgroundRenderer bg;
    private double time;

    private static final Font TITLE_FONT = new Font(Font.MONOSPACED, Font.BOLD, 22);
    private static final Font SUB_FONT = new Font(Font.MONOSPACED, Font.BOLD, 9);
    private static final Font HINT_FONT = new Font(Font.MONOSPACED, Font.PLAIN, 8);

    public TitleState(GameContext ctx) {
        this.ctx = ctx;
        this.bg = new BackgroundRenderer(GameContext.LOGICAL_WIDTH, GameContext.LOGICAL_HEIGHT);
    }

    @Override
    public void update(double dt, InputState input) {
        time += dt;
        bg.update(dt);

        if (input.isJustPressed(KeyEvent.VK_LEFT)
            || input.isJustPressed(KeyEvent.VK_RIGHT)
            || input.isSwitchHeroJustPressed()) {
            ctx.toggleHeroKind();
            ctx.sound().playAcorn();
        }

        if (input.isMuteJustPressed()) {
            ctx.sound().toggleMute();
        }

        if (input.isJustPressed(KeyEvent.VK_ENTER) || input.isJustPressed(KeyEvent.VK_SPACE)) {
            ctx.sound().playCheckpoint();
            ctx.states().setState(new WorldMapState(ctx));
        }
    }

    @Override
    public void render(Graphics2D g) {
        int w = GameContext.LOGICAL_WIDTH;
        int h = GameContext.LOGICAL_HEIGHT;

        bg.render(g, time * 14.0, LevelData.Theme.SUNLIT);

        // Foreground cozy meadow floor
        int floorY = h - 32;
        for (int x = 0; x < w; x += TileMap.TILE_SIZE) {
            g.drawImage(ctx.sprites().tileGrass.image(), x, floorY, null);
            g.drawImage(ctx.sprites().tileDirt.image(), x, floorY + 16, null);
        }

        // Cute decorative bush, light pole & cabin on the clearing
        g.drawImage(ctx.sprites().tileBush.image(), 26, floorY - 16, null);
        g.drawImage(ctx.sprites().lightPoleOn.image(), 68, floorY - 16, null);
        g.drawImage(ctx.sprites().cozyCabin.image(), w - 58, floorY - 32, null);

        // Character selector pedestals (Fox vs Frog)
        boolean foxSelected = ctx.heroKind() == SpriteBank.HeroKind.FOX;
        int foxX = w / 2 - 42;
        int frogX = w / 2 + 26;
        int heroY = floorY - 16;

        PixelSprite foxFrame = foxSelected
            ? (((int) (time * 8) % 2 == 0) ? ctx.sprites().fox.run0() : ctx.sprites().fox.run1())
            : ctx.sprites().fox.idle0();
        PixelSprite frogFrame = !foxSelected
            ? (((int) (time * 8) % 2 == 0) ? ctx.sprites().frog.run0() : ctx.sprites().frog.run1())
            : ctx.sprites().frog.idle0();

        int foxHop = foxSelected ? (int) Math.abs(Math.sin(time * 6.0) * 5) : 0;
        int frogHop = !foxSelected ? (int) Math.abs(Math.sin(time * 6.0) * 5) : 0;

        // Selection glow behind chosen critter
        int selX = foxSelected ? foxX : frogX;
        g.setColor(new Color(255, 224, 102, 85));
        g.fillOval(selX - 5, heroY - 5, 26, 22);

        g.drawImage(foxFrame.image(false), foxX, heroY - foxHop, null);
        g.drawImage(frogFrame.image(true), frogX, heroY - frogHop, null);

        // Little golden pointer triangle above selected hero
        int arrowY = heroY - 14 + (int) (Math.sin(time * 7.0) * 2);
        int cx = selX + 8;
        g.setColor(Palette.TEXT_GOLD);
        g.fillPolygon(new int[]{cx - 4, cx + 4, cx}, new int[]{arrowY, arrowY, arrowY + 4}, 3);
    }

    @Override
    public void renderHudHd(Graphics2D g) {
        int w = GameContext.LOGICAL_WIDTH;
        int h = GameContext.LOGICAL_HEIGHT;

        // Animated title plaque in crisp HD typography
        int titleBob = (int) Math.round(Math.sin(time * 2.6) * 2.5);
        int boxW = 196;
        int boxH = 44;
        int boxX = (w - boxW) / 2;
        int boxY = 20 + titleBob;

        g.setColor(Palette.UI_BG);
        g.fillRoundRect(boxX, boxY, boxW, boxH, 10, 10);
        g.setColor(Palette.UI_BORDER);
        g.drawRoundRect(boxX, boxY, boxW, boxH, 10, 10);

        g.setFont(TITLE_FONT);
        drawCenteredShadow(g, "ACORN HOP", w / 2, boxY + 25, Palette.TEXT_GOLD);

        g.setFont(SUB_FONT);
        drawCenteredShadow(g, "A Cozy Forest Platformer", w / 2, boxY + 38, Palette.TEXT_MINT);

        // Selected hero label & start prompt
        g.setFont(SUB_FONT);
        drawCenteredShadow(g, "< " + ctx.heroKind().displayName() + " >", w / 2, 114, Palette.TEXT_CREAM);

        if ((int) (time * 2.4) % 2 == 0) {
            drawCenteredShadow(g, "Press SPACE or ENTER to Play", w / 2, 132, Palette.TEXT_GOLD);
        }

        g.setFont(HINT_FONT);
        drawCenteredShadow(g, "Arrows:Move SPACE:Jump F/D:Power A:Hero S:Ride", w / 2, h - 6, Palette.TEXT_CREAM);
    }

    private static void drawCenteredShadow(Graphics2D g, String text, int cx, int y, Color color) {
        FontMetrics fm = g.getFontMetrics();
        int x = cx - fm.stringWidth(text) / 2;
        g.setColor(Palette.OUTLINE);
        g.drawString(text, x + 1, y + 1);
        g.setColor(color);
        g.drawString(text, x, y);
    }
}
