package dev.acemagex.instinct.way;

import java.util.Arrays;
import java.util.Comparator;
import java.util.stream.IntStream;

/**
 * The bare land round a creature's home: its height at every fourth block, each read once, a chunk at a time, and kept from then on.
 * Over a place the surface is the lowest of it within 8 blocks: else the foot of a cliff would count as deep under its top.
 */
public final class Surface {
    /** Blocks between two heights, and how many of them a chunk has to a side. */
    private static final int EVERY = 4;
    private static final int SIDE = 16 / EVERY;
    static final int ROUND = 8;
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
    /** The chunks in the order they are read: the home's first, and the nearest to it. */
    private final int[] order;
    private int unread;
    /** The lowest height read so far. */
    private int least = UNREAD;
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
        for (final int h : heights) least = Math.min(least, h);
        final int hx = chunk(x) - west;
        final int hz = chunk(z) - north;
        order = IntStream.range(0, wide * deep).boxed().sorted(Comparator.comparingInt(c -> (c % wide - hx) * (c % wide - hx) + (c / wide - hz) * (c / wide - hz))).mapToInt(c -> c).toArray();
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
        for (int i = 0; i < order.length && unread > 0; i++) {
            final int c = order[next];
            next = (next + 1) % order.length;
            if (heights[c * SIDE * SIDE] != UNREAD) continue;
            final int cx = west + c % wide;
            final int cz = north + c / wide;
            if (!land.ready(cx, cz)) return;
            final int[] read = new int[SIDE * SIDE]; // whole or not at all: its first height says that it is read
            for (int k = 0; k < read.length; k++) read[k] = land.top(cx * 16 + k % SIDE * EVERY, cz * 16 + k / SIDE * EVERY);
            System.arraycopy(read, 0, heights, c * read.length, read.length);
            for (final int h : read) least = Math.min(least, h);
            unread--;
            return;
        }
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

    /** The lowest of all the land that is read. */
    double least() {
        return least;
    }

    /** The height that answered last, for whoever asks about one place after another: mostly it answers again. */
    static final class Hint {
        private int x;
        private int z;
        private int height = UNREAD;
    }

    /** Whether some of the land within so many blocks of a place is no higher than that: 1 if so, 0 if all of it is higher, and -1 where none is read. Open ground answers with the first height that is looked at. */
    int reaches(final double px, final double pz, final double round, final double height, final Hint hint) {
        if (hint.height <= height && (hint.x - px) * (hint.x - px) + (hint.z - pz) * (hint.z - pz) <= round * round) return 1;
        boolean read = false;
        final int fromZ = Math.ceilDiv((int) Math.ceil(pz - round), EVERY) * EVERY;
        for (int x = Math.ceilDiv((int) Math.ceil(px - round), EVERY) * EVERY; x <= px + round; x += EVERY) {
            for (int z = fromZ; z <= pz + round; z += EVERY) {
                if ((x - px) * (x - px) + (z - pz) * (z - pz) > round * round) continue;
                final int h = at(x, z);
                if (h == UNREAD) continue;
                if (h <= height) {
                    hint.x = x;
                    hint.z = z;
                    hint.height = h;
                    return 1;
                }
                read = true;
            }
        }
        return read ? 0 : -1;
    }

    /** The same land, read as far: a creature that is called in takes over a copy of its caller's. */
    @Override
    public boolean equals(final Object o) {
        return o == this || o instanceof Surface s && radius == s.radius && west == s.west && north == s.north && wide == s.wide && deep == s.deep && Arrays.equals(heights, s.heights);
    }

    @Override
    public int hashCode() {
        return 31 * (31 * west + north) + wide;
    }

    private int at(final int x, final int z) {
        final int cx = (x >> 4) - west;
        final int cz = (z >> 4) - north;
        if (cx < 0 || cz < 0 || cx >= wide || cz >= deep) return UNREAD;
        return heights[((cz * wide + cx) * SIDE + (z & 15) / EVERY) * SIDE + (x & 15) / EVERY];
    }
}
