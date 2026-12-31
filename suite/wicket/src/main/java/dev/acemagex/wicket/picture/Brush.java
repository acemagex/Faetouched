package dev.acemagex.wicket.picture;

/** What {@link Night} draws with: the game's own drawing, or a plain picture outside the game. Colours are ARGB. */
public interface Brush {

    /**
     * What the following patches are cut from. The first two cover what lies under them. The soft two lighten it instead, by
     * {@code new + old * (1 - new)}, so that light on light never turns into a white blot; the alpha of the colour is their
     * strength.
     */
    enum Sheet {
        /** No picture: colour alone. */
        PLAIN,
        /** {@link Painting#castle()}, with hard edges. What is less than a tenth there is not drawn at all. */
        CASTLE,
        /** {@link Painting#mist()}, soft, and it goes on for ever to all sides. */
        MIST,
        /** {@link Painting#glow()}, soft. */
        GLOW
    }

    /** Everything until the next call comes from this sheet. */
    void take(Sheet sheet);

    /** One upright patch. The places are pixels of the screen, those in the sheet are parts of it, 0 to 1. The colours belong to the corners. */
    void patch(double left, double top, double right, double bottom, double u0, double v0, double u1, double v1, int topLeft, int topRight, int bottomLeft, int bottomRight);

    default void patch(final double left, final double top, final double right, final double bottom, final double u0, final double v0, final double u1, final double v1, final int above, final int below) {
        patch(left, top, right, bottom, u0, v0, u1, v1, above, above, below, below);
    }

    default void plain(final double left, final double top, final double right, final double bottom, final int above, final int below) {
        patch(left, top, right, bottom, 0, 0, 0, 0, above, above, below, below);
    }
}
