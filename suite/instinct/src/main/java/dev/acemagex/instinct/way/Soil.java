package dev.acemagex.instinct.way;

/** Whether one could come up out of the ground at a place: out of the earth itself, and not out of what somebody built on it. */
public final class Soil {
    /** How much deeper than its box is high one begins: its ears reach over its box. */
    private static final double SINKS = 1.25;
    /** Layers of earth there must be below where it begins: a floor laid over a room has none. */
    private static final int BELOW = 1;

    private Soil() {
    }

    /** What is in a block's place: a whole block of earth or of stone as the land has it, nothing that holds a body or wets it, or anything else. */
    public enum Fill { EARTH, STONE, OPEN, OTHER }

    /** The blocks of the land. */
    public interface Land {
        Fill at(int x, int y, int z);

        /** Whether anything but the crown of a tree lies at that height there or over it. */
        boolean roofed(int x, int y, int z);
    }

    /** Blocks below the ground at which one so high begins, out of sight. */
    public static double deep(final double high) {
        return high * SINKS;
    }

    /**
     * Why nobody can come up there, or null where one can. Asked of all it may stand on and in as it turns: a beast is about
     * twice as long as its box is wide.
     *
     * @param y    the height of the ground
     * @param half blocks from its middle to its side
     */
    public static String refuses(final Land land, final double x, final double y, final double z, final double half, final double high) {
        final int top = (int) Math.rint(y);
        if (Math.abs(y - top) > 0.01) return "the ground there is no whole block";
        final int layers = (int) Math.ceil(deep(high)) + BELOW;
        final int room = (int) Math.ceil(high);
        for (int bx = floor(x - 2 * half); bx <= floor(x + 2 * half); bx++) {
            for (int bz = floor(z - 2 * half); bz <= floor(z + 2 * half); bz++) {
                for (int i = 0; i < room; i++) if (land.at(bx, top + i, bz) != Fill.OPEN) return "it has no room there";
                Fill over = Fill.OPEN;
                for (int i = 1; i <= layers; i++) {
                    final Fill fill = land.at(bx, top - i, bz);
                    if (fill != Fill.EARTH && fill != Fill.STONE) return "there is no natural ground " + layers + " blocks deep";
                    // the land has its earth on its stone: the other way round somebody laid a floor
                    if (fill == Fill.EARTH && over == Fill.STONE) return "stone was laid on the earth there";
                    over = fill;
                }
                if (land.roofed(bx, top + room, bz)) return "there is a roof over it"; // last: under a tree it takes the longest
            }
        }
        return null;
    }

    private static int floor(final double of) {
        return (int) Math.floor(of);
    }
}
