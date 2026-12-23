package dev.acemagex.heddle.api.client;

/**
 * How much room a {@link dev.acemagex.heddle.api.Drawing.Text} takes with this player's font and language
 * ({@link Scenes#size}), so that something can be put under it: how many rows its lines came to, and its width and height
 * in blocks, its backing's margins and its pose's scale included. Made by Heddle.
 *
 * <p>Since 0.25.0.
 */
public record TextSize(int rows, float width, float height) {
}
