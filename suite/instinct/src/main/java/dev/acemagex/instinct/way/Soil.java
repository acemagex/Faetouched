package dev.acemagex.instinct.way;

/** Whether one could come up out of the ground at a place: out of any whole blocks, the land's own or laid by somebody, that hide it until then. */
public final class Soil {
    /** How much deeper than its box is high one begins: its ears reach over its box. */
    private static final double SINKS = 1.25;

    private Soil() {
    }

    /** What is in a block's place: a whole block that holds a body up, nothing that holds it or wets it, or anything else. */
    public enum Fill { SOLID, OPEN, OTHER }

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
        final int layers = (int) Math.ceil(deep(high));
        final int room = (int) Math.ceil(high);
        for (int bx = floor(x - 2 * half); bx <= floor(x + 2 * half); bx++) {
            for (int bz = floor(z - 2 * half); bz <= floor(z + 2 * half); bz++) {
                for (int i = 0; i < room; i++) if (land.at(bx, top + i, bz) != Fill.OPEN) return "it has no room there";
                for (int i = 1; i <= layers; i++) if (land.at(bx, top - i, bz) != Fill.SOLID) return "the ground there is not solid " + layers + " blocks deep";
                if (land.roofed(bx, top + room, bz)) return "there is a roof over it"; // last: under a tree it takes the longest
            }
        }
        return null;
    }

    private static int floor(final double of) {
        return (int) Math.floor(of);
    }
}
