package dev.acemagex.wicket.start;

import com.sun.management.OperatingSystemMXBean;
import java.lang.management.ManagementFactory;

/** Whether the computer has room for a second Java beside the game. */
public final class Memory {

    private Memory() {
    }

    /** What a new program could take now, in MB. */
    public static long freeMb() {
        if (!(ManagementFactory.getOperatingSystemMXBean() instanceof OperatingSystemMXBean os)) return Long.MAX_VALUE;
        return usable(os.getFreeMemorySize(), os.getFreeSwapSpaceSize(), System.getProperty("os.name", "").startsWith("Windows")) >> 20;
    }

    /**
     * Windows promises memory before it is used, and refuses a program once all is promised, however much of it lies idle. Java
     * calls that rest the free swap space there; elsewhere the swap space is only what lies on the disk.
     */
    static long usable(final long free, final long swap, final boolean windows) {
        return windows ? Math.min(free, swap) : free;
    }
}
