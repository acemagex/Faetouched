package dev.acemagex.trellis.core.rules;

/**
 * A tile's coarse state, what the host places as blocks: the ground (layer 0) and what stands on it (layer 1). The
 * rules keep more per plant than this (timers, round, magic); they place a tile only when this changes.
 */
public record TileState(boolean edge, boolean tilled, boolean ring, Top top) {

    public static TileState soil(final boolean edge) {
        return new TileState(edge, false, false, Top.NONE);
    }

    public TileState withTop(final Top t) {
        return new TileState(edge, tilled, ring, t);
    }

    public TileState withTilled(final boolean t) {
        return new TileState(edge, t, ring, top);
    }

    public TileState withRing(final boolean r) {
        return new TileState(edge, tilled, r, top);
    }

    public boolean empty() {
        return top instanceof Top.None;
    }

    /** What stands on a tile. */
    public sealed interface Top {

        Top NONE = new None();

        record None() implements Top {
        }

        /** size 1 small, 2 medium, 3 large. */
        record Rock(int size) implements Top {
        }

        record Grass(boolean tall) implements Top {
        }

        /** Decoration from tier 1 that nothing clears (the author's third round); variant 0..2. */
        record Obstacle(int variant) implements Top {
        }

        record Weed(String type, int health) implements Top {
        }

        /** {@code magical}: the session's mark on a plant it bred; watering never speeds it (the author's F1). Shown to watchers. */
        record Plant(String species, int stage, boolean dry, boolean pollinating, boolean enchanted, boolean defended,
                     boolean magical) implements Top {
        }

        /** Rocks and obstacles: what a walking pest cannot cross. */
        default boolean blocks() {
            return this instanceof Rock || this instanceof Obstacle;
        }
    }
}
