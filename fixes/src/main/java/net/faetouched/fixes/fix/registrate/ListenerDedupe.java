package net.faetouched.fixes.fix.registrate;

import java.util.HashSet;
import java.util.Set;

/**
 * Fix {@code registrate_listener_dedupe}. Azimuth's {@code RegistrateOTERFix} flushes Registrate's
 * queued mod listeners once per registrate, tracked in an unlocked set, and never empties the
 * queue; when a queue is flushed twice, every listener in it reaches
 * {@code OneTimeEventReceiver.addListener} twice, and Create's client extensions are registered
 * twice (the intermittent "Duplicate client extensions registration for create:cardboard_helmet"
 * launch crash). This remembers each (event bus, event class, priority, listener) by identity and reports a
 * repeat, so the mixin can drop it.
 */
public final class ListenerDedupe {

    private static final Set<Key> SEEN = new HashSet<>();
    private static int dropped;

    private ListenerDedupe() {
    }

    /** True the first time this exact listener is added to this bus for this event class at this priority. */
    public static synchronized boolean firstTime(Object bus, Class<?> eventClass, Object priority, Object listener) {
        if (SEEN.add(new Key(bus, eventClass, priority, listener))) {
            return true;
        }
        dropped++;
        return false;
    }

    /** How many repeats have been dropped since launch. */
    public static synchronized int dropped() {
        return dropped;
    }

    /** Forgets everything; for tests only. */
    static synchronized void reset() {
        SEEN.clear();
        dropped = 0;
    }

    /** Identity on all four parts: two equal-but-distinct listeners are two listeners. */
    private static final class Key {
        private final Object bus;
        private final Class<?> eventClass;
        private final Object priority;
        private final Object listener;

        Key(Object bus, Class<?> eventClass, Object priority, Object listener) {
            this.bus = bus;
            this.eventClass = eventClass;
            this.priority = priority;
            this.listener = listener;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Key)) {
                return false;
            }
            Key k = (Key) o;
            return k.bus == bus && k.eventClass == eventClass && k.priority == priority && k.listener == listener;
        }

        @Override
        public int hashCode() {
            return 31 * (31 * (31 * System.identityHashCode(bus) + System.identityHashCode(eventClass))
                    + System.identityHashCode(priority)) + System.identityHashCode(listener);
        }
    }
}
