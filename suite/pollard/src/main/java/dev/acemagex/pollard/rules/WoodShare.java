package dev.acemagex.pollard.rules;

import java.util.Arrays;

/**
 * What the broken branches give. Dynamic Trees gives a log for every 4096 voxels of wood and a stick for every eighth of
 * one left over, each kind of wood by itself; the sticks here make the kept wood and the broken wood come to just what the
 * whole tree would have given.
 */
public final class WoodShare {

    /** The voxels in a log. */
    public static final int LOG = 4096;
    /** The sticks a log is worth. */
    public static final int STICKS = 8;

    /** The voxels in a stick. */
    public static final int STICK = LOG / STICKS;

    private WoodShare() {
    }

    /** The voxels in one block of a branch this thick (its radius in pixels). */
    public static int voxels(final int radius) {
        return radius * radius * 64;
    }

    /** The sticks still owed once the kept wood has given its logs and sticks: both by kind of wood, in voxels. */
    public static int sticks(final int[] whole, final int[] kept) {
        int owed = 0;
        for (int i = 0; i < whole.length; i++) owed += eighths(whole[i]) - (i < kept.length ? eighths(kept[i]) : 0);
        return Math.max(owed, 0);
    }

    /**
     * The wood that was left over when some was given for its logs and sticks, by kind, in voxels.
     *
     * @param off    the wood that came off
     * @param worked what became of it by the tool's luck and the server's settings, which is what was given for
     * @param least  the voxels of the smallest thing given
     */
    public static int[] left(final int[] off, final int[] worked, final int least) {
        final int[] out = off.clone();
        for (int i = 0; i < out.length; i++) if (i < worked.length && worked[i] > 0) out[i] = (int) ((long) off[i] * (worked[i] % least) / worked[i]);
        return out;
    }

    /** The two together, by kind. */
    public static int[] sum(final int[] one, final int[] other) {
        final int[] out = Arrays.copyOf(one, Math.max(one.length, other.length));
        for (int i = 0; i < other.length; i++) out[i] += other[i];
        return out;
    }

    private static int eighths(final int voxels) {
        return (int) ((long) voxels * STICKS / LOG);
    }
}
