package dev.acemagex.snag.look;

import com.sun.management.GarbageCollectionNotificationInfo;
import com.sun.management.GcInfo;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicLong;
import javax.management.ListenerNotFoundException;
import javax.management.NotificationEmitter;
import javax.management.NotificationListener;
import javax.management.openmbean.CompositeData;

/** When Java stopped every thread to clear its memory. Java reports each time by itself, shortly afterwards. */
public final class Pauses {

    private static final long KEEP = 60_000_000_000L;

    /** On the reports' own clock, in nanoseconds. */
    private final ConcurrentLinkedDeque<Span> pauses = new ConcurrentLinkedDeque<>();
    /**
     * Where the reports' clock began on {@link System#nanoTime}'s. They count from a moment some 20 to 55 ms after the start of
     * the program that Java doesn't tell. But no report comes before the pause is over, so the one that came soonest after its
     * pause shows it best.
     */
    private final AtomicLong zero = new AtomicLong(Long.MAX_VALUE);
    private final NotificationListener listener = (note, from) -> {
        if (GarbageCollectionNotificationInfo.GARBAGE_COLLECTION_NOTIFICATION.equals(note.getType())) heard(GarbageCollectionNotificationInfo.from((CompositeData) note.getUserData()));
    };

    public void start() {
        for (final GarbageCollectorMXBean collector : ManagementFactory.getGarbageCollectorMXBeans()) {
            if (stopsEverything(collector.getName()) && collector instanceof NotificationEmitter emitter) emitter.addNotificationListener(listener, null, null);
        }
    }

    public void stop() {
        for (final GarbageCollectorMXBean collector : ManagementFactory.getGarbageCollectorMXBeans()) {
            if (!(collector instanceof NotificationEmitter emitter)) continue;
            try {
                emitter.removeNotificationListener(listener);
            } catch (final ListenerNotFoundException e) {
                // it was never added to this one
            }
        }
    }

    /**
     * ZGC and Shenandoah also report work done beside the running game ("ZGC Major Cycles"). "G1 Concurrent GC" is no such
     * report, whatever its name says: it stands for the two short stops that G1 needs for that work.
     */
    static boolean stopsEverything(final String collector) {
        return !collector.contains("Cycles");
    }

    private void heard(final GarbageCollectionNotificationInfo info) {
        final GcInfo gc = info.getGcInfo();
        heard(System.nanoTime(), gc.getStartTime(), gc.getStartTime() + gc.getDuration(), info.getGcCause());
    }

    /** A report that came at {@code now}, on {@link System#nanoTime}'s clock. The other two are milliseconds on the reports' own. */
    public void heard(final long now, final long start, final long end, final String cause) {
        zero.accumulateAndGet(now - end * 1_000_000L, Math::min);
        pauses.add(new Span(start * 1_000_000L, end * 1_000_000L, cause));
        final long old = end * 1_000_000L - KEEP;
        while (!pauses.isEmpty() && pauses.peekFirst().to() < old) pauses.pollFirst();
    }

    public List<Span> during(final long start, final long end) {
        final long began = zero.get();
        return pauses.stream().map(p -> new Span(began + p.from(), began + p.to(), p.what())).filter(p -> p.touches(start, end)).toList();
    }
}
