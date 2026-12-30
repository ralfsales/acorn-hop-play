package com.acornhop;

import com.acornhop.core.GamePanel;
import com.acornhop.state.GameContext;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.Dimension;

/**
 * Entry point for Acorn Hop — a cozy 2D pixel-art forest platformer in pure Java.
 */
public final class Main {

    public static void main(String[] args) {
        boolean webMode = false;
        int webWidth = GameContext.LOGICAL_WIDTH * 2;
        int webHeight = GameContext.LOGICAL_HEIGHT * 2;
        for (int i = 0; i < args.length; i++) {
            if ("--web".equals(args[i])) {
                webMode = true;
                if (i + 2 < args.length) {
                    try {
                        webWidth = Math.max(400, Integer.parseInt(args[i + 1]));
                        webHeight = Math.max(224, Integer.parseInt(args[i + 2]));
                    } catch (NumberFormatException ignored) {
                        // Fall back to crisp 2x (800x448) web canvas size
                    }
                }
            }
        }

        // Ensure crisp integer pixel rendering across HiDPI desktop displays where possible
        if (!webMode) {
            System.setProperty("sun.java2d.opengl", "true");
        }

        final boolean isWeb = webMode;
        final int targetW = webWidth;
        final int targetH = webHeight;

        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Acorn Hop — Cozy Forest Platformer");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

            GamePanel gamePanel = new GamePanel(isWeb);
            if (isWeb) {
                frame.setUndecorated(true);
                frame.setResizable(false);
                gamePanel.setPreferredSize(new Dimension(targetW, targetH));
            } else {
                frame.setResizable(true);
            }

            frame.setContentPane(gamePanel);
            frame.pack();
            if (isWeb) {
                frame.setLocation(0, 0);
            } else {
                frame.setLocationRelativeTo(null);
            }
            frame.setVisible(true);

            gamePanel.start();
        });
    }
}
