package dev.acemagex.snag.look;

import java.lang.management.ThreadInfo;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.ConcurrentSkipListSet;
import java.util.function.Consumer;
import java.util.function.LongUnaryOperator;

/**
 * Sleeps until a beat is old enough to be late, and only then looks at its thread, every millisecond at first. While
 * nothing is late it wakes once in a few pictures, two hundred times a second at most, and reads two numbers.
 *
 * <p>A look stops only the thread that is looked at. Java's own report with a stack ({@code getThreadInfo(id, depth)})
 * would stop all of them, so the watcher asks for the lock's holder without a stack and then looks at that thread.
 */
public final class Watcher {

    static final long EVERY = 5_000_000L;
    /** A picture that is only a little late is over soon, so its first looks come close together. */
    private static final long SOON = 500_000L; // Windows wakes it after one or two milliseconds then
    private static final int FIRST = 20;
    /** Windows wakes a thread about so much later than it asked for. */
    private static final long EARLY = 1_000_000L;
    /** A hitch that lasts is looked at less and less often: a minute of standing still needs no more than some 440 looks. */
    private static final int OFTEN = 60;
    private static final int SELDOM = 200;
    private static final int RARELY = 400;
    private static final int MOST = 1_000;
    private static final long LONGEST_SLEEP = 50_000_000L;
    /** Stops shorter than this don't matter to anybody, and there can be a hundred of them in a second. */
    private static final long WORTH_NOTING = 500_000L;
    /** Where Java doesn't count its stops: the watcher asked for a few milliseconds and got this much more. Then all threads stood still, not only one. */
    private static final long OVERSLEPT = 40_000_000L;
    /** The watcher was woken so much later than it asked for. Windows alone is late by up to 16 ms. */
    private static final long UNWOKEN = 20_000_000L;
    private static final long KEEP = 5_000_000_000L;
    /**
     * What the looks at pictures that are only a little late may cost: one hundredth of the time, saved up for a tenth of a second at most. Where all
     * pictures come unevenly the watcher would otherwise become a part of what it watches. Real standstills are always looked at.
     */
    private static final int PRICE = 100;
    private static final long PURSE = 100_000_000L;
    private static final long ALWAYS = 50_000_000L;
    /** On a full computer a look can last long because the watcher itself is held up. That is no work it did. */
    private static final long DEAREST = 200_000L;
    private static final long DEBT = 10_000_000L;

    private record Key(Beat.Kind kind, long since) {
    }

    private final List<Beat> beats;
    private final Senses senses;
    private final Consumer<Throwable> trouble;
    private final Map<Key, List<Look>> looks = new ConcurrentHashMap<>();
    /** Starts of late beats that nobody has judged yet. The late thread itself writes here, so it is a set without any lock. */
    private final Set<Long> awaited = new ConcurrentSkipListSet<>();
    private final ConcurrentLinkedDeque<Span> standstills = new ConcurrentLinkedDeque<>();
    private final ConcurrentLinkedDeque<Span> unwoken = new ConcurrentLinkedDeque<>();
    private volatile boolean stopped;
    private volatile boolean resting;
    /** Something else that wants to run on this thread: it gets the time and answers when it wants to run again. */
    private volatile LongUnaryOperator beside;
    private Thread thread;
    private long tidied;
    private long stood;
    private long purse = PURSE;
    private long filled;
    /** When it fell asleep, and for how long it wanted to. */
    private long slept;
    private long wanted;

    public Watcher(final List<Beat> beats, final Senses senses, final Consumer<Throwable> trouble) {
        this.beats = List.copyOf(beats);
        this.senses = senses;
        this.trouble = trouble;
        filled = senses.now();
    }

    public void start() {
        thread = new Thread(this::run, "Snag watcher");
        thread.setDaemon(true);
        thread.setPriority(Thread.MAX_PRIORITY); // it has to run just when the processors are full
        thread.start();
    }

    public void stop() {
        stopped = true;
        if (thread != null) thread.interrupt();
    }

    /** Looks at nothing until it is woken again, so that the watcher's own cost can be measured. */
    public void rest(final boolean rest) {
        resting = rest;
    }

    void beside(final LongUnaryOperator work) {
        beside = work;
    }

    boolean isBeside() {
        return beside != null;
    }

    Senses senses() {
        return senses;
    }

    /** How long the watcher waits after a look, by how many there were before it in the same hitch. */
    public static long step(final Beat.Kind kind, final int seen) {
        return seen < FIRST && kind == Beat.Kind.PICTURE ? SOON : seen < OFTEN ? EVERY : seen < SELDOM ? 4 * EVERY : seen < RARELY ? 20 * EVERY : 200 * EVERY;
    }

    private void run() {
        begin();
        while (!stopped) {
            try {
                final long next = turn();
                Thread.sleep(next / 1_000_000L, (int) (next % 1_000_000L));
            } catch (final InterruptedException e) {
                // stop() has set the mark
            } catch (final Throwable e) { // out of memory above all: whoever asks has to hear that nothing is watched any more
                stopped = true;
                trouble.accept(e);
            }
        }
    }

    /** Before the first {@link #turn}: what was before is nobody's sleep and no stop. */
    public void begin() {
        slept = senses.now();
        wanted = 0;
        stood = senses.stopped();
    }

    /** What the watcher's thread does each time it wakes. Answers how long it wants to sleep then, in nanoseconds. */
    public long turn() {
        final long now = senses.now();
        if (senses.tellsStops()) {
            final long all = senses.stopped();
            final Span late = overslept(now, slept, wanted, all - stood);
            if (late != null) unwoken.add(late);
            if (all - stood > WORTH_NOTING) standstills.add(new Span(now - (all - stood), now, "stop"));
            stood = all;
        } else if (now - slept - wanted > OVERSLEPT) {
            standstills.add(new Span(slept, now, "standstill"));
        }
        purse = Math.min(PURSE, purse + (now - filled) / PRICE);
        filled = now;
        long next = LONGEST_SLEEP;
        if (!resting) {
            for (final Beat beat : beats) next = Math.min(next, watch(beat, now));
        }
        final LongUnaryOperator work = beside;
        if (work != null) next = Math.min(next, work.applyAsLong(now));
        tidy(now);
        next = Math.max(SOON, next);
        slept = senses.now();
        wanted = next;
        return next;
    }

    /** Looks at the beat's thread if it is late, and answers how long the watcher may sleep. */
    private long watch(final Beat beat, final long now) {
        final long since = beat.since();
        final Thread watched = beat.thread();
        if (since == 0 || watched == null) return beat.lookAfter();
        final long age = now - since;
        if (age < beat.lookAfter()) return beat.lookAfter() - age - EARLY;
        final List<Look> seen = looks.computeIfAbsent(new Key(beat.kind(), since), k -> new ArrayList<>());
        if (seen.size() >= MOST) return LONGEST_SLEEP;
        final boolean young = beat.kind() == Beat.Kind.PICTURE && age < ALWAYS;
        if (young && purse <= 0) return SOON;
        final long before = senses.now();
        final Look look = senses.look(watched, before);
        if (young) purse = Math.max(-DEBT, purse - Math.min(DEAREST, senses.now() - before));
        if (beat.since() == since && look.stack().length > 0) {
            synchronized (seen) {
                seen.add(look);
            }
        }
        return step(beat.kind(), seen.size() - 1);
    }

    static Look look(final Thread thread, final long now) {
        final Thread.State state = thread.getState();
        final StackTraceElement[] stack = thread.getStackTrace();
        Look.Holder holder = null;
        if (state == Thread.State.BLOCKED || state == Thread.State.WAITING || state == Thread.State.TIMED_WAITING) {
            final ThreadInfo info = Beat.THREADS.getThreadInfo(thread.threadId());
            if (info != null && info.getLockOwnerId() >= 0) {
                final Thread owner = find(info.getLockOwnerId());
                holder = owner == null ? new Look.Holder(info.getLockOwnerName(), null, new StackTraceElement[0])
                        : new Look.Holder(info.getLockOwnerName(), owner.getState(), owner.getStackTrace());
            }
        }
        return new Look(now, state, stack, holder);
    }

    private static Thread find(final long id) {
        for (final Thread thread : all()) if (thread != null && thread.threadId() == id) return thread;
        return null;
    }

    /** All threads that run now, and nulls. Unlike a question for their stacks, this stops nobody. */
    static Thread[] all() {
        ThreadGroup root = Thread.currentThread().getThreadGroup();
        while (root.getParent() != null) root = root.getParent();
        final Thread[] all = new Thread[root.activeCount() + 64];
        root.enumerate(all);
        return all;
    }

    /** Most beats that were looked at end in time and never become a hitch: their looks go. */
    private void tidy(final long now) {
        if (now - tidied < 1_000_000_000L) return;
        tidied = now;
        looks.keySet().removeIf(k -> now - k.since > KEEP && !awaited.contains(k.since) && beats.stream().noneMatch(b -> b.kind() == k.kind && b.since() == k.since));
        while (!standstills.isEmpty() && now - standstills.peekFirst().to() > 2 * KEEP) standstills.pollFirst();
        while (!unwoken.isEmpty() && now - unwoken.peekFirst().to() > 2 * KEEP) unwoken.pollFirst();
    }

    /** A late beat is on its way to the judge: its looks stay until {@link #take}. */
    public void await(final Beat.Late late) {
        awaited.add(late.start());
    }

    /** The looks at a late beat, handed out once. */
    public List<Look> take(final Beat.Late late) {
        final Key key = new Key(late.kind(), late.start());
        awaited.remove(late.start());
        final List<Look> seen = looks.remove(key);
        if (seen == null) return List.of();
        synchronized (seen) {
            return List.copyOf(seen);
        }
    }

    public List<Span> standstills(final long start, final long end) {
        return standstills.stream().filter(s -> s.touches(start, end)).toList();
    }

    /** When the watcher itself wanted to run and got no processor. */
    public List<Span> unwoken(final long start, final long end) {
        return unwoken.stream().filter(s -> s.touches(start, end)).toList();
    }

    /** A sleep much longer than was asked for, without the time in which everything was stopped, or null. Then no processor was free even for the highest rank. */
    static Span overslept(final long now, final long slept, final long wanted, final long stopped) {
        final long over = now - slept - wanted - stopped;
        return over > UNWOKEN ? new Span(now - over, now, "not woken") : null;
    }
}
