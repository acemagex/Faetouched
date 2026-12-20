package dev.acemagex.heddle.api.client;

/**
 * How wide an outline's lines are: the game's line width for each step, fixed in pixels (the game widens only its own
 * selection box with the window, which asks for no width; these do not grow so).
 *
 * <p>Since 0.12.0.
 */
public enum OutlineWidth {
    THIN(1.5F), MEDIUM(2.5F), THICK(4.0F);

    private final float lineWidth;

    OutlineWidth(final float lineWidth) {
        this.lineWidth = lineWidth;
    }

    /** The game's line width for this step. */
    public float lineWidth() {
        return lineWidth;
    }
}
