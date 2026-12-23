package dev.acemagex.heddle.api.client;

/**
 * How much room a {@link dev.acemagex.heddle.api.Drawing.Text} takes with this player's font and language
 * ({@link Scenes#size}), so that something can be put under it or beside it. In blocks, its backing's margins and its pose's
 * scale included, and counted from its anchor, or from where its pose's offset moves that: the middle of the top of the space
 * it stands in, however the words lie in that space. Made by Heddle.
 *
 * @param rows   how many rows its lines came to
 * @param left   its left edge, as the reader sees it: how far right of that point, so mostly below 0
 * @param width  from its left edge to the end of its widest row
 * @param height from its top edge to its bottom
 *
 * <p>Since 0.25.0.
 */
public record TextSize(int rows, float left, float width, float height) {

    /** Its right edge: how far right of that point. */
    public float right() {
        return left + width;
    }
}
