package dev.acemagex.snag.look;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import org.lwjgl.system.APIUtil;
import org.lwjgl.system.JNI;
import org.lwjgl.system.MemoryUtil;

/**
 * How long a thread really ran, to the microsecond, from Windows' own count of processor cycles. Java's figure
 * ({@code getCurrentThreadCpuTime}) grows in steps of 16 ms there, more than most late pictures take. LWJGL, which the game
 * brings along, makes the call. Where that doesn't work the answer is "not known" and Java's figure has to do.
 */
final class Cycles {

    /** Windows' word for "the thread that asks". */
    private static final long MYSELF = -2;
    private static final long ASK = find();
    /** Cycles in a nanosecond, or 0 while not known. They come at a fixed pace, whatever speed the processor runs at. */
    private static volatile double pace;

    private final ByteBuffer answer = ByteBuffer.allocateDirect(Long.BYTES).order(ByteOrder.nativeOrder());
    private final long at = ASK == 0 ? 0 : MemoryUtil.memAddress(answer);

    private static long find() {
        try {
            if (!System.getProperty("os.name", "").startsWith("Windows")) return 0;
            return APIUtil.apiCreateLibrary("kernel32").getFunctionAddress("QueryThreadCycleTime");
        } catch (final Throwable e) { // LWJGL is missing or its library doesn't load: then this is not known
            return 0;
        }
    }

    /** Works for some milliseconds to see how many cycles that takes. Not for a thread of the game. */
    static void measurePace() {
        if (ASK == 0) return;
        final Cycles mine = new Cycles();
        double most = 0;
        for (int i = 0; i < 6; i++) {
            final long began = System.nanoTime();
            final long before = mine.now();
            long now = began;
            while (now - began < 2_000_000L) now = System.nanoTime();
            most = Math.max(most, (mine.now() - before) / (double) (System.nanoTime() - began)); // less when something else got the processor meanwhile
        }
        pace = most;
    }

    static boolean known() {
        return pace > 0;
    }

    /** The cycles of the thread that asks, since it began. */
    long now() {
        return ASK != 0 && JNI.callPPI(MYSELF, at, ASK) != 0 ? answer.getLong(0) : 0;
    }

    static long nanos(final long cycles) {
        return (long) (cycles / pace);
    }
}
