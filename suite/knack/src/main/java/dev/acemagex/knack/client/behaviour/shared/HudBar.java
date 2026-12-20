package dev.acemagex.knack.client.behaviour.shared;

import net.minecraft.client.gui.GuiGraphics;

/** The small bar Knack's own HUD elements draw: a dark frame one pixel wide and a fill from the left. */
public final class HudBar {

    /** The bar's size inside its frame, in GUI pixels. */
    public static final int WIDTH = 32;
    public static final int HEIGHT = 4;
    /** With the frame. */
    public static final int OUTER_WIDTH = WIDTH + 2;
    public static final int OUTER_HEIGHT = HEIGHT + 2;
    private static final int FRAME = 0xC0000000;
    private static final int TRACK = 0x60000000;

    private HudBar() {
    }

    /** Draws the bar with its top-left corner (frame included) at x, y, filled to the share (0 to 1) in colour. */
    public static void draw(final GuiGraphics g, final int x, final int y, final double share, final int colour) {
        g.fill(x, y, x + OUTER_WIDTH, y + OUTER_HEIGHT, FRAME);
        g.fill(x + 1, y + 1, x + 1 + WIDTH, y + 1 + HEIGHT, TRACK);
        final int filled = filled(share);
        if (filled > 0) g.fill(x + 1, y + 1, x + 1 + filled, y + 1 + HEIGHT, colour);
    }

    /** The pixels filled for a share: rounded, from 0 to WIDTH; a share above 0 shows at least one pixel. */
    public static int filled(final double share) {
        if (!(share > 0)) return 0;
        return Math.max(1, Math.min(WIDTH, (int) Math.round(share * WIDTH)));
    }
}
