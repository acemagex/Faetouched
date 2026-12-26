package dev.acemagex.instinct.way;

import java.util.Arrays;

/**
 * The bare land round a creature's home: its height at every fourth block, each read once, a chunk at a time, and kept from then on.
 * Over a place the surface is the lowest of it within 8 blocks: else the foot of a cliff would count as deep under its top.
 */
public final class Surface {
    /** Blocks between two heights, and how many of them a chunk has to a side. */
    private static final int EVERY = 4;
    private static final int SIDE = 16 / EVERY;
    private static final int ROUND = 8;
    private static final int UNREAD = Integer.MAX_VALUE;

    /** The land it is read from. */
    public interface Land {
        /** Whether a chunk is there to be read. */
        boolean ready(int cx, int cz);

        /** The y on top of the bare land there. */
        int top(int x, int z);
    }

    public final double radius;
    /** The first chunk, and how many there are to each side. */
    private final int west;
    private final int north;
    private final int wide;
    private final int deep;
    /** Chunk by chunk. The array itself is what is kept. */
    private final int[] heights;
    private int unread;
    private int next;

    /** @param kept what {@link #heights} gave, or null; one that was read for another radius is begun anew */
    public Surface(final double x, final double z, final double radius, final int[] kept) {
        this.radius = radius;
        west = chunk(x - radius - ROUND);
        north = chunk(z - radius - ROUND);
        wide = chunk(x + radius + ROUND) - west + 1;
        deep = chunk(z + radius + ROUND) - north + 1;
        final int size = wide * deep * SIDE * SIDE;
        if (kept != null && kept.length == size) {
            heights = kept;
        } else {
            heights = new int[size];
            Arrays.fill(heights, UNREAD);
        }
        for (int i = 0; i < size; i += SIDE * SIDE) if (heights[i] == UNREAD) unread++;
        next = wide * deep / 2;
    }

    private static int chunk(final double at) {
        return (int) Math.floor(at) >> 4;
    }

    public int[] heights() {
        return heights;
    }

    /** How many chunks are still to be read. */
    public int unread() {
        return unread;
    }

    /** Reads the next chunk that was not read yet, if it is there. One in a tick is little, and all of them would be felt. */
    public void more(final Land land) {
        if (unread == 0) return;
        do next = (next + 1) % (wide * deep); while (heights[next * SIDE * SIDE] != UNREAD);
        final int cx = west + next % wide;
        final int cz = north + next / wide;
        if (!land.ready(cx, cz)) return;
        for (int i = 0; i < SIDE * SIDE; i++) heights[next * SIDE * SIDE + i] = land.top(cx * 16 + i % SIDE * EVERY, cz * 16 + i / SIDE * EVERY);
        unread--;
    }

    /** The surface over a place, by what is read of the land about it; not a number where none is. */
    public double lowest(final double px, final double pz) {
        int low = UNREAD;
        for (int x = Math.ceilDiv((int) Math.ceil(px - ROUND), EVERY) * EVERY; x <= px + ROUND; x += EVERY) {
            for (int z = Math.ceilDiv((int) Math.ceil(pz - ROUND), EVERY) * EVERY; z <= pz + ROUND; z += EVERY) {
                if ((x - px) * (x - px) + (z - pz) * (z - pz) <= ROUND * ROUND) low = Math.min(low, at(x, z));
            }
        }
        return low == UNREAD ? Double.NaN : low;
    }

    private int at(final int x, final int z) {
        final int cx = (x >> 4) - west;
        final int cz = (z >> 4) - north;
        if (cx < 0 || cz < 0 || cx >= wide || cz >= deep) return UNREAD;
        return heights[((cz * wide + cx) * SIDE + (z & 15) / EVERY) * SIDE + (x & 15) / EVERY];
    }
}
