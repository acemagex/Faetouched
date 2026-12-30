package dev.acemagex.snag.look;

/**
 * Everything Snag asks the computer for: what time it is, how long a thread ran, how long Java stopped them all, and what a thread
 * is doing. In the game {@link Real} answers. A test answers itself, so that it judges Snag and not how busy the computer under it is.
 */
public interface Senses {

    /** Nanoseconds, on the clock of {@link System#nanoTime}. */
    long now();

    /** How long the thread that asks has run so far, in nanoseconds. Each beat has senses of its own for this, since only one thread at a time may ask. */
    long ran();

    /** Whether {@link #ran} is good to the microsecond. Java's own figure comes in steps of 16 ms. */
    boolean exact();

    /** Whether Java tells of its stops. When it doesn't, {@link #stopped} and {@link #stops} are 0. */
    boolean tellsStops();

    /** How long all stops of the whole program took together so far, in nanoseconds. */
    long stopped();

    /** How many there were so far. */
    long stops();

    /** The mod whose profiler asks for such stops again and again, or null. */
    String asker();

    /** What a thread is doing, and who holds the lock it waits for. */
    Look look(Thread thread, long now);

    /** The same without the lock. */
    Look glance(Thread thread, long now);

    /** The computer itself. */
    class Real implements Senses {

        private final Cycles cycles = new Cycles();

        @Override
        public long now() {
            return System.nanoTime();
        }

        @Override
        public long ran() {
            return Cycles.known() ? Cycles.nanos(cycles.now()) : Beat.THREADS.getCurrentThreadCpuTime();
        }

        @Override
        public boolean exact() {
            return Cycles.known();
        }

        @Override
        public boolean tellsStops() {
            return Beat.STOPS.known();
        }

        @Override
        public long stopped() {
            return Beat.STOPS.time();
        }

        @Override
        public long stops() {
            return Beat.STOPS.count();
        }

        @Override
        public String asker() {
            return Stops.asker();
        }

        @Override
        public Look look(final Thread thread, final long now) {
            return Watcher.look(thread, now);
        }

        @Override
        public Look glance(final Thread thread, final long now) {
            return new Look(now, thread.getState(), thread.getStackTrace(), null);
        }
    }
}
