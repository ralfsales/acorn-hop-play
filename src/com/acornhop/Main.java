package com.acornhop;

import com.acornhop.core.GamePanel;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

/**
 * Entry point for Acorn Hop — a cozy 2D pixel-art forest platformer in pure Java.
 */
public final class Main {

    public static void main(String[] args) {
        // Ensure crisp integer pixel rendering across HiDPI Windows displays where possible
        System.setProperty("sun.java2d.opengl", "true");

        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Acorn Hop — Cozy Forest Platformer");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setResizable(true);

            GamePanel gamePanel = new GamePanel();
            frame.setContentPane(gamePanel);
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);

            gamePanel.start();
        });
    }
}
