package dev.acemagex.pollard.rules;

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

    private static int eighths(final int voxels) {
        return (int) ((long) voxels * STICKS / LOG);
    }
}
