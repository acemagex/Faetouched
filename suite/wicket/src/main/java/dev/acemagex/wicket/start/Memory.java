package dev.acemagex.wicket.start;

import com.sun.management.OperatingSystemMXBean;
import java.lang.management.ManagementFactory;

/** Whether the computer has room for a second Java beside the game. */
public final class Memory {

    /** What a game with a big pack takes beside its heap, in MB: measured with this pack at its title. */
    private static final long BESIDE_THE_HEAP_MB = 3500;
    /** What of its heap it fills until the player stands in the castle, however much it may take. It fills the rest in a world, and by then the castle is gone. */
    private static final long HEAP_UNTIL_THE_CASTLE_MB = 4000;

    /** What of its heap a game takes with a world open beside the castle, as measured with a heap of just this size. How much more a larger one takes is not measured yet. */
    private static final long HEAP_WITH_A_WORLD_MB = 6000;
    /** And what such a world takes outside the heap. */
    private static final long A_WORLD_BESIDE_THE_HEAP_MB = 1000;

    /** So much must stay free beside a game and a castle that rests, or the castle ends. */
    private static final long BESIDE_A_RESTING_CASTLE_MB = 1500;

    private Memory() {
    }

    /** What a new program could take now, in MB. */
    public static long freeMb() {
        if (!(ManagementFactory.getOperatingSystemMXBean() instanceof OperatingSystemMXBean os)) return Long.MAX_VALUE;
        return usable(os.getFreeMemorySize(), os.getFreeSwapSpaceSize(), System.getProperty("os.name", "").startsWith("Windows")) >> 20;
    }

    /** What this game, still loading, will yet take for itself until the player stands in the castle, in MB. */
    public static long toComeMb() {
        final Runtime r = Runtime.getRuntime();
        final long used = r.totalMemory() - r.freeMemory() + ManagementFactory.getMemoryMXBean().getNonHeapMemoryUsage().getUsed();
        return toCome(r.maxMemory() >> 20, used >> 20);
    }

    static long toCome(final long heapMb, final long usedMb) {
        return Math.max(0, Math.min(heapMb, HEAP_UNTIL_THE_CASTLE_MB) + BESIDE_THE_HEAP_MB - usedMb);
    }

    /** What this game will yet take for itself if a world opens beside the castle, until the player goes there, in MB. */
    public static long aWorldTakesMb() {
        final Runtime r = Runtime.getRuntime();
        return aWorldTakes(r.maxMemory() >> 20, r.totalMemory() >> 20);
    }

    /**
     * Whether a castle may go on resting. What it holds then counts as free on Windows only so far as other programs don't use it,
     * so this is asked again and again.
     *
     * @param toCome what the game is about to take, in MB
     */
    public static boolean roomForRest(final long freeMb, final long toCome) {
        return freeMb >= BESIDE_A_RESTING_CASTLE_MB + toCome;
    }

    static long aWorldTakes(final long heapMb, final long takenMb) {
        return Math.max(0, Math.min(heapMb, HEAP_WITH_A_WORLD_MB) - takenMb) + A_WORLD_BESIDE_THE_HEAP_MB;
    }

    /**
     * Windows promises memory before it is used, and refuses a program once all is promised, however much of it lies idle. Java
     * calls that rest the free swap space there; elsewhere the swap space is only what lies on the disk.
     */
    static long usable(final long free, final long swap, final boolean windows) {
        return windows ? Math.min(free, swap) : free;
    }
}
