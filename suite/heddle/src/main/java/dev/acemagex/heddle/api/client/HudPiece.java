package dev.acemagex.heddle.api.client;

/**
 * One small element near the crosshair, implemented by mods; registered in {@link RegisterHeddleClientEvent#hudPiece}.
 * Heddle lays the visible pieces out in one row near the crosshair (above it by default), centred, in registration
 * order, so pieces of
 * different mods never overlap. Render thread. A piece must leave the pose stack as it found it; one that throws, or that
 * pops two or more beyond its pushes (which also stops the row for that frame), is logged once and left out until the
 * game restarts.
 *
 * <p>Since 0.7.0 (api-sketch-0.7.md, section 8). Documentation: suite/heddle/docs/client.md.
 */
public interface HudPiece {

    /** Whether it shows this frame. Asked every frame: keep it cheap. */
    boolean visible(HudQuery query);

    /** Its width in GUI pixels, while visible. */
    int width(HudQuery query);

    /** Its height in GUI pixels, while visible. */
    int height(HudQuery query);

    /** Draws it with its top-left corner at {@code frame.x()}, {@code frame.y()}, in GUI pixels. */
    void render(HudFrame frame);
}
