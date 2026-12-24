package dev.acemagex.pollard.rules;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * How a tree leans: by how many degrees, and which way (east and south make one step long). Worked out from where the tree
 * stands and from nothing else, so both sides know it, nothing is saved or sent, and a tree keeps its lean for good.
 */
public record Lean(double degrees, double east, double south) {

    /** The most a tree leans. */
    public static final double MOST = 7;

    private static final long STEP = 0x9E3779B97F4A7C15L;

    /** The lean of the tree whose lowest trunk block is this. Small leans are the common ones: the degrees go by the square. */
    public static Lean at(final BlockPos base) {
        final long first = base.asLong() + STEP;
        final double much = unit(mixed(first));
        final double turn = unit(mixed(first + STEP)) * 2 * Math.PI;
        // StrictMath: the same figure on every machine
        return new Lean(MOST * much * much, StrictMath.sin(turn), -StrictMath.cos(turn));
    }

    /** The one of the four ways it leans to most. */
    public Direction toward() {
        if (Math.abs(east) > Math.abs(south)) return east > 0 ? Direction.EAST : Direction.WEST;
        return south > 0 ? Direction.SOUTH : Direction.NORTH;
    }

    /** Which of the eight compass points it leans to, from north (0) clockwise. */
    public int point() {
        return Math.floorMod((int) Math.round(Math.atan2(east, -south) / (Math.PI / 4)), 8);
    }

    // SplitMix64's finish: neighbouring positions give unrelated figures
    private static long mixed(final long seed) {
        long h = seed;
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return h ^ (h >>> 31);
    }

    private static double unit(final long bits) {
        return (bits >>> 11) * 0x1.0p-53;
    }
}
