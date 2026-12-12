package com.wizardon007.tomsdigitalstorage;

import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class ModGuiHelper {
    private ModGuiHelper() {}

    /**
     * Draws a standard Minecraft / Tom's Storage 3px rounded GUI panel with outer 1px dark border
     * and classic light/dark bevels.
     */
    public static void drawRoundedPanel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        int bg = 0xFFC6C6C6;
        int hi = 0xFFFFFFFF;
        int sh = 0xFF555555;
        int bd = 0xFF000000;

        // Main interior fill (leaving 3px rounded corners)
        g.fill(x + 3, y + 1, x + w - 3, y + h - 1, bg);
        g.fill(x + 1, y + 3, x + w - 1, y + h - 3, bg);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, bg);

        // Outer 1px black border (top, bottom, left, right + rounded corner pixels)
        g.fill(x + 3, y, x + w - 3, y + 1, bd);
        g.fill(x + 3, y + h - 1, x + w - 3, y + h, bd);
        g.fill(x, y + 3, x + 1, y + h - 3, bd);
        g.fill(x + w - 1, y + 3, x + w, y + h - 3, bd);

        // Corner border steps
        g.fill(x + 2, y + 1, x + 3, y + 2, bd);
        g.fill(x + 1, y + 2, x + 2, y + 3, bd);
        g.fill(x + w - 3, y + 1, x + w - 2, y + 2, bd);
        g.fill(x + w - 2, y + 2, x + w - 1, y + 3, bd);
        g.fill(x + 1, y + h - 3, x + 2, y + h - 2, bd);
        g.fill(x + 2, y + h - 2, x + 3, y + h - 1, bd);
        g.fill(x + w - 2, y + h - 3, x + w - 1, y + h - 2, bd);
        g.fill(x + w - 3, y + h - 2, x + w - 2, y + h - 1, bd);

        // Top & left white bevel
        g.fill(x + 3, y + 1, x + w - 3, y + 2, hi);
        g.fill(x + 3, y + 2, x + w - 4, y + 3, hi);
        g.fill(x + 1, y + 3, x + 2, y + h - 3, hi);
        g.fill(x + 2, y + 3, x + 3, y + h - 4, hi);
        g.fill(x + 2, y + 2, x + 4, y + 4, hi);

        // Bottom & right dark shadow bevel
        g.fill(x + 3, y + h - 2, x + w - 3, y + h - 1, sh);
        g.fill(x + 4, y + h - 3, x + w - 3, y + h - 2, sh);
        g.fill(x + w - 2, y + 3, x + w - 1, y + h - 3, sh);
        g.fill(x + w - 3, y + 4, x + w - 2, y + h - 3, sh);
        g.fill(x + w - 4, y + h - 4, x + w - 2, y + h - 2, sh);
    }

    /**
     * Trims the 3px outer corners of a square 256x256 PNG GUI texture and draws rounded black/bevel
     * corner pixels so PNG-backed screens match Tom's Storage rounded corners.
     */
    public static void roundPngCorners(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        int bd = 0xFF000000;
        int hi = 0xFFFFFFFF;
        int sh = 0xFF555555;
        // Top-left 3px corner
        g.fill(x + 2, y + 1, x + 3, y + 2, bd);
        g.fill(x + 1, y + 2, x + 2, y + 3, bd);
        g.fill(x + 2, y + 2, x + 3, y + 3, hi);
        // Top-right 3px corner
        g.fill(x + w - 3, y + 1, x + w - 2, y + 2, bd);
        g.fill(x + w - 2, y + 2, x + w - 1, y + 3, bd);
        // Bottom-left 3px corner
        g.fill(x + 1, y + h - 3, x + 2, y + h - 2, bd);
        g.fill(x + 2, y + h - 2, x + 3, y + h - 1, bd);
        // Bottom-right 3px corner
        g.fill(x + w - 2, y + h - 3, x + w - 1, y + h - 2, bd);
        g.fill(x + w - 3, y + h - 2, x + w - 2, y + h - 1, bd);
        g.fill(x + w - 3, y + h - 3, x + w - 2, y + h - 2, sh);
    }
}