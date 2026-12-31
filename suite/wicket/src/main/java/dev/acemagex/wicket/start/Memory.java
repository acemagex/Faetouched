package dev.acemagex.wicket.start;

import com.sun.management.OperatingSystemMXBean;
import java.lang.management.ManagementFactory;

/** Whether the computer has room for a second Java beside the game. */
public final class Memory {

    /** What a game with a big pack takes beside its heap, in MB: measured with this pack at its title. */
    private static final long BESIDE_THE_HEAP_MB = 3500;
    /** What of its heap it fills until the player stands in the castle, however much it may take. It fills the rest in a world, and by then the castle is gone. */
    private static final long HEAP_UNTIL_THE_CASTLE_MB = 4000;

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

    /**
     * Windows promises memory before it is used, and refuses a program once all is promised, however much of it lies idle. Java
     * calls that rest the free swap space there; elsewhere the swap space is only what lies on the disk.
     */
    static long usable(final long free, final long swap, final boolean windows) {
        return windows ? Math.min(free, swap) : free;
    }
}
