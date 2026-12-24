package dev.acemagex.snag.look;

import com.sun.management.GarbageCollectionNotificationInfo;
import com.sun.management.GcInfo;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;
import javax.management.ListenerNotFoundException;
import javax.management.NotificationEmitter;
import javax.management.NotificationListener;
import javax.management.openmbean.CompositeData;

/** When Java stopped every thread to clear its memory. Java reports each time by itself, shortly afterwards. */
public final class Pauses {

    private static final long KEEP = 60_000_000_000L;

    private final ConcurrentLinkedDeque<Span> pauses = new ConcurrentLinkedDeque<>();
    /** The reports count in milliseconds from the start of the program; this is that start on the other clock. */
    private final long zero = System.nanoTime() - ManagementFactory.getRuntimeMXBean().getUptime() * 1_000_000L;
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

    /** Java also reports work done beside the running game; the names tell the two apart ("G1 Concurrent GC", "ZGC Major Cycles"). */
    static boolean stopsEverything(final String collector) {
        return !collector.contains("Concurrent") && !collector.contains("Cycles");
    }

    private void heard(final GarbageCollectionNotificationInfo info) {
        final GcInfo gc = info.getGcInfo();
        final long from = zero + gc.getStartTime() * 1_000_000L;
        pauses.add(new Span(from, from + gc.getDuration() * 1_000_000L, info.getGcCause()));
        final long old = System.nanoTime() - KEEP;
        while (!pauses.isEmpty() && pauses.peekFirst().to() < old) pauses.pollFirst();
    }

    public List<Span> during(final long start, final long end) {
        return pauses.stream().filter(p -> p.touches(start, end)).toList();
    }
}
