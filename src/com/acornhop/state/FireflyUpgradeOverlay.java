package com.acornhop.state;

import com.acornhop.core.InputState;
import com.acornhop.core.UpgradeCatalog;
import com.acornhop.gfx.Palette;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.util.List;

/**
 * Reusable cozy Firefly Jar Upgrade Menu overlay accessible via [U] from both
 * {@link PlayingState} and {@link WorldMapState}.
 * Spend Firefly Jars to permanently gain +1 Max Heart (up to 10) or +1 Ally Slot (1 -> 2 max),
 * with extensible slots reserved for future Hero Skills, Ally Skills & Skins!
 */
public final class FireflyUpgradeOverlay {

    public enum Outcome {
        NONE,
        CLOSED,
        MAX_HEART_UPGRADED,
        ALLY_SLOT_UPGRADED
    }

    private static final Font TITLE_FONT = new Font(Font.MONOSPACED, Font.BOLD, 11);
    private static final Font ITEM_FONT = new Font(Font.MONOSPACED, Font.BOLD, 9);
    private static final Font SMALL_FONT = new Font(Font.MONOSPACED, Font.PLAIN, 8);

    private boolean open;
    private int selectedIndex;
    private double time;
    private String feedbackMessage = "";
    private Color feedbackColor = Palette.TEXT_MINT;
    private double feedbackTimer;

    public boolean isOpen() {
        return open;
    }

    public void open() {
        this.open = true;
        this.selectedIndex = 0;
        this.feedbackMessage = "";
        this.feedbackTimer = 0;
    }

    public void close() {
        this.open = false;
    }

    public int getSelectedIndex() {
        return selectedIndex;
    }

    public Outcome update(double dt, InputState input, GameContext ctx) {
        if (!open) {
            return Outcome.NONE;
        }
        time += dt;
        if (feedbackTimer > 0) {
            feedbackTimer = Math.max(0, feedbackTimer - dt);
        }

        if (input.isUpgradeMenuJustPressed() || input.isPauseJustPressed()) {
            close();
            ctx.sound().playAcorn();
            return Outcome.CLOSED;
        }

        List<UpgradeCatalog.UpgradeEntry> entries = UpgradeCatalog.entries();
        if (input.isJustPressed(KeyEvent.VK_DOWN)) {
            selectedIndex = (selectedIndex + 1) % entries.size();
            ctx.sound().playAcorn();
        } else if (input.isJustPressed(KeyEvent.VK_UP)) {
            selectedIndex = (selectedIndex - 1 + entries.size()) % entries.size();
            ctx.sound().playAcorn();
        }

        if (input.isJustPressed(KeyEvent.VK_SPACE) || input.isJustPressed(KeyEvent.VK_ENTER)) {
            UpgradeCatalog.UpgradeEntry entry = entries.get(selectedIndex);
            if (!entry.available()) {
                ctx.sound().playResist();
                setFeedback(entry.title() + " coming in a future update!", Palette.TEXT_VIOLET);
                return Outcome.NONE;
            }
            if (entry.category() == UpgradeCatalog.Category.MAX_HEART) {
                if (!ctx.canUpgradeMaxHearts()) {
                    ctx.sound().playResist();
                    setFeedback("Max Hearts already at cap (" + GameContext.MAX_HEARTS_CAP + "/" + GameContext.MAX_HEARTS_CAP + ")!", Palette.LEAF_EMERALD);
                    return Outcome.NONE;
                }
                if (!ctx.spendFireflyJars(entry.jarCost())) {
                    int needed = entry.jarCost() - ctx.fireflyJars();
                    ctx.sound().playResist();
                    setFeedback("Need " + needed + " more Firefly " + (needed == 1 ? "Jar!" : "Jars!"), Palette.TEXT_CORAL);
                    return Outcome.NONE;
                }
                ctx.upgradeMaxHearts();
                ctx.sound().playTameUpgrade();
                setFeedback("+1 Max Heart gained! Now " + ctx.maxHearts() + "/" + GameContext.MAX_HEARTS_CAP + " Hearts!", Palette.TEXT_GOLD);
                return Outcome.MAX_HEART_UPGRADED;
            }
            if (entry.category() == UpgradeCatalog.Category.ALLY_SLOT) {
                if (!ctx.canUpgradeAllySlots()) {
                    ctx.sound().playResist();
                    setFeedback("Ally Slots already at max (" + GameContext.MAX_ALLY_SLOTS_CAP + "/" + GameContext.MAX_ALLY_SLOTS_CAP + ")!", Palette.LEAF_EMERALD);
                    return Outcome.NONE;
                }
                if (!ctx.spendFireflyJars(entry.jarCost())) {
                    int needed = entry.jarCost() - ctx.fireflyJars();
                    ctx.sound().playResist();
                    setFeedback("Need " + needed + " more Firefly " + (needed == 1 ? "Jar!" : "Jars!"), Palette.TEXT_CORAL);
                    return Outcome.NONE;
                }
                ctx.upgradeAllySlots();
                ctx.sound().playTameUpgrade();
                setFeedback("+1 Ally Slot unlocked! Now " + ctx.maxAllySlots() + "/" + GameContext.MAX_ALLY_SLOTS_CAP + " Ally Slots!", Palette.TAME_PINK);
                return Outcome.ALLY_SLOT_UPGRADED;
            }
        }
        return Outcome.NONE;
    }

    private void setFeedback(String msg, Color color) {
        this.feedbackMessage = msg;
        this.feedbackColor = color;
        this.feedbackTimer = 2.6;
    }

    public void render(Graphics2D g, GameContext ctx, int w, int h) {
        if (!open) {
            return;
        }

        g.setColor(new Color(18, 12, 26, 180));
        g.fillRect(0, 0, w, h);

        int boxW = 282;
        int boxH = 172;
        int bx = (w - boxW) / 2;
        int by = (h - boxH) / 2;

        g.setColor(Palette.UI_BG);
        g.fillRoundRect(bx, by, boxW, boxH, 9, 9);
        g.setColor(Palette.UI_BORDER);
        g.drawRoundRect(bx, by, boxW, boxH, 9, 9);

        // Header: Title + Live Firefly Jar count, Ally Slots & Max Hearts badge
        g.setFont(TITLE_FONT);
        drawShadow(g, "FIREFLY UPGRADES", bx + 10, by + 16, Palette.TEXT_GOLD);

        g.setFont(SMALL_FONT);
        String heartMeta = ctx.maxHearts() + "/" + GameContext.MAX_HEARTS_CAP;
        String slotMeta = ctx.maxAllySlots() + "/" + GameContext.MAX_ALLY_SLOTS_CAP;
        String jarMeta = String.valueOf(ctx.fireflyJars());
        FontMetrics sfm = g.getFontMetrics();
        int rightCursor = bx + boxW - 10;

        rightCursor -= sfm.stringWidth(heartMeta);
        drawShadow(g, heartMeta, rightCursor, by + 15, Palette.TEXT_CORAL);
        rightCursor -= 11;
        g.drawImage(ctx.sprites().heartFull.image(), rightCursor, by + 8, 9, 7, null);

        rightCursor -= 7 + sfm.stringWidth(slotMeta);
        drawShadow(g, slotMeta, rightCursor, by + 15, Palette.TAME_PINK);
        rightCursor -= 9;
        g.drawImage(ctx.sprites().miniHeart.image(), rightCursor, by + 9, null);

        rightCursor -= 7 + sfm.stringWidth(jarMeta);
        Color jarColor = ctx.canAffordAnyUpgrade() ? Palette.TEXT_GOLD : Palette.FIREFLY_CORE;
        drawShadow(g, jarMeta, rightCursor, by + 15, jarColor);
        rightCursor -= 10;
        g.drawImage(ctx.sprites().miniFirefly.image(), rightCursor, by + 10, null);

        g.setColor(new Color(255, 224, 130, 95));
        g.drawLine(bx + 8, by + 21, bx + boxW - 8, by + 21);

        // Upgrade list rows
        List<UpgradeCatalog.UpgradeEntry> entries = UpgradeCatalog.entries();
        int rowY = by + 26;
        int rowH = 24;
        for (int i = 0; i < entries.size(); i++) {
            UpgradeCatalog.UpgradeEntry entry = entries.get(i);
            boolean selected = (i == selectedIndex);
            int ry = rowY + i * (rowH + 2);

            if (selected) {
                g.setColor(new Color(86, 56, 114, 185));
                g.fillRoundRect(bx + 8, ry, boxW - 16, rowH, 5, 5);
                g.setColor(Palette.TEXT_GOLD);
                g.drawRoundRect(bx + 8, ry, boxW - 16, rowH, 5, 5);
            } else {
                g.setColor(new Color(44, 30, 58, 135));
                g.fillRoundRect(bx + 8, ry, boxW - 16, rowH, 5, 5);
            }

            // Selection cursor + Title
            g.setFont(ITEM_FONT);
            int nudge = selected ? (int) Math.round(Math.sin(time * 8.0)) : 0;
            String prefix = selected ? "> " : "  ";
            Color titleColor = !entry.available()
                ? new Color(175, 160, 195)
                : (selected ? Palette.TEXT_GOLD : Palette.TEXT_CREAM);
            drawShadow(g, prefix + entry.title(), bx + 13 + nudge, ry + 10, titleColor);

            // Right-side cost / status badge
            g.setFont(SMALL_FONT);
            String badge;
            Color badgeColor;
            if (!entry.available()) {
                badge = "[SOON]";
                badgeColor = Palette.TEXT_VIOLET;
            } else if ((entry.category() == UpgradeCatalog.Category.MAX_HEART && !ctx.canUpgradeMaxHearts())
                    || (entry.category() == UpgradeCatalog.Category.ALLY_SLOT && !ctx.canUpgradeAllySlots())) {
                badge = "MAXED!";
                badgeColor = Palette.LEAF_EMERALD;
            } else {
                boolean canAfford = ctx.fireflyJars() >= entry.jarCost();
                badge = entry.jarCost() + " Jars";
                badgeColor = canAfford ? Palette.TEXT_GOLD : new Color(160, 148, 175);
            }
            int bw = sfm.stringWidth(badge);
            drawShadow(g, badge, bx + boxW - bw - 14, ry + 10, badgeColor);

            // Description line
            String desc;
            if (entry.category() == UpgradeCatalog.Category.MAX_HEART && ctx.canUpgradeMaxHearts()) {
                desc = "Max Hearts: " + ctx.maxHearts() + " -> " + (ctx.maxHearts() + 1) + " (+1 Heart healed!)";
            } else if (entry.category() == UpgradeCatalog.Category.ALLY_SLOT) {
                desc = ctx.canUpgradeAllySlots()
                    ? ("Ally Slots: " + ctx.maxAllySlots() + " -> " + (ctx.maxAllySlots() + 1) + " (Max " + GameContext.MAX_ALLY_SLOTS_CAP + " allies!)")
                    : ("Max Ally Slots unlocked (" + GameContext.MAX_ALLY_SLOTS_CAP + "/" + GameContext.MAX_ALLY_SLOTS_CAP + ")!");
            } else {
                desc = entry.description();
            }
            drawShadow(g, desc, bx + 24, ry + 20, entry.available() ? Palette.TEXT_CREAM : new Color(155, 145, 170));
        }

        // Bottom prompt / purchase feedback
        g.setFont(SMALL_FONT);
        if (feedbackTimer > 0 && !feedbackMessage.isEmpty()) {
            drawCentered(g, feedbackMessage, w / 2, by + boxH - 7, feedbackColor);
        } else {
            drawCentered(g, "UP/DOWN: Pick   SPACE/ENTER: Claim   U/ESC: Back", w / 2, by + boxH - 7, Palette.TEXT_MINT);
        }
    }

    private static void drawShadow(Graphics2D g, String text, int x, int y, Color color) {
        g.setColor(Palette.OUTLINE);
        g.drawString(text, x + 1, y + 1);
        g.setColor(color);
        g.drawString(text, x, y);
    }

    private static void drawCentered(Graphics2D g, String text, int cx, int y, Color color) {
        FontMetrics fm = g.getFontMetrics();
        drawShadow(g, text, cx - fm.stringWidth(text) / 2, y, color);
    }
}
