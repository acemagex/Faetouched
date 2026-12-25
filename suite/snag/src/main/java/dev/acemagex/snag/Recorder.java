package dev.acemagex.snag;

import dev.acemagex.snag.judge.Costs;
import dev.acemagex.snag.judge.Diary;
import dev.acemagex.snag.judge.Hitch;
import dev.acemagex.snag.judge.Judge;
import dev.acemagex.snag.judge.Known;
import dev.acemagex.snag.judge.Names;
import dev.acemagex.snag.judge.Split;
import dev.acemagex.snag.judge.Stutter;
import dev.acemagex.snag.judge.Verdict;
import dev.acemagex.snag.look.Around;
import dev.acemagex.snag.look.Beat;
import dev.acemagex.snag.look.Look;
import dev.acemagex.snag.look.Pace;
import dev.acemagex.snag.look.Pauses;
import dev.acemagex.snag.look.Sampler;
import dev.acemagex.snag.look.Senses;
import dev.acemagex.snag.look.Span;
import dev.acemagex.snag.look.Watcher;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Everything together: two beats, the watcher that looks at them when they are late, and a clerk that judges a hitch
 * some time after it. It knows nothing of the game, so a test can run it on threads of its own, or on none: with made-up
 * {@link Senses} it calls the turns of both itself.
 */
public final class Recorder {

    /** Java reports a stop shortly after it, from another thread. The clerk waits this long before it judges. */
    private static final long PATIENCE = 1_000_000_000L;

    /** How often the clerk asks for something new. */
    private static final long LISTENS = 200_000_000L;

    private record Case(long clock, Beat.Late late) {
    }

    /** Hears of each hitch once it is judged, on the clerk's thread. {@code clock} is the time at which it began. */
    public interface Listener {
        /** The picture or the world stood still. */
        void hitch(long clock, Hitch hitch, Verdict verdict);

        /** A picture came late, whether that was long enough for a hitch or not. */
        default void late(final long clock, final Hitch hitch, final Split split) {
        }

        default void second(final long clock, final Pace.Second second) {
        }

        /** Nothing more comes. */
        default void over() {
        }
    }

    private final Pile<Case> cases = new Pile<>(1_000);
    private final Beat picture;
    private final Beat world;
    private final Senses senses;
    private final Watcher watcher;
    private final Pauses pauses = new Pauses();
    private final Judge judge;
    private final Diary diary = new Diary();
    private final Stutter stutter = new Stutter();
    /** Where the clock of {@link System#nanoTime} stood at midnight of 1970, in milliseconds. */
    private final long clock;
    private final Pile<Pace.Second> seconds = new Pile<>(100);
    private final Runnable everySecond;
    private final Listener listener;
    private final Consumer<Throwable> trouble;
    /** Looks for the table of costs. The clerk counts them; when it falls behind, some are lost, which only makes the table coarser. */
    private final Pile<Runnable> counting = new Pile<>(5_000);
    private volatile Runnable counted;
    private volatile String broken;
    private Thread clerk;
    /** Only the clerk touches these two: when it last did the work of every second, and the hitch it waits to judge. */
    private long second;
    private Case open;
    private volatile boolean stopped;
    private volatile boolean resting;

    /** @param everySecond small work of the owner's that may not run on a game thread */
    public Recorder(final Names names, final Supplier<Around> asked, final Runnable everySecond, final Listener listener, final Consumer<Throwable> trouble) {
        this(names, asked, everySecond, listener, trouble, Senses.Real::new);
    }

    /** @param own gives each beat and the watcher senses of their own */
    Recorder(final Names names, final Supplier<Around> asked, final Runnable everySecond, final Listener listener, final Consumer<Throwable> trouble, final Supplier<Senses> own) {
        final Supplier<Around> around = () -> around(asked);
        picture = Beat.picture(own.get(), around, this::late, seconds::add);
        world = Beat.world(own.get(), around, this::late);
        senses = own.get();
        clock = System.currentTimeMillis() - senses.now() / 1_000_000L;
        watcher = new Watcher(List.of(picture, world), senses, this::broke);
        judge = new Judge(names, Known.read());
        this.everySecond = everySecond;
        this.listener = listener;
        this.trouble = trouble;
    }

    /** Takes some milliseconds. */
    public void start() {
        Beat.prepare();
        pauses.start();
        watcher.start();
        clerk = new Thread(this::judgeAll, "Snag clerk");
        clerk.setDaemon(true);
        // Not a low priority: it writes to the game's log, which has a lock that every thread of the game takes too.
        clerk.setPriority(Thread.NORM_PRIORITY);
        clerk.start();
    }

    public void stop() {
        stopped = true;
        pauses.stop();
        watcher.stop();
        // The clerk sees the mark soon. It may be writing the page, which an interruption would break off.
    }

    /** This runs on the game's own threads: whatever goes wrong while asking, the game goes on. */
    private static Around around(final Supplier<Around> asked) {
        try {
            return asked.get();
        } catch (final RuntimeException e) {
            return Around.NOTHING;
        }
    }

    private void broke(final Throwable e) {
        if (broken != null) return;
        broken = e.toString();
        diary.note(System.currentTimeMillis(), "Snag broke and stopped looking for hitches. Nothing after that is listed. The game's log says more: " + broken);
        trouble.accept(e);
        stop();
    }

    /** Why it stopped looking by itself, or null while it works. */
    public String broken() {
        return broken;
    }

    /** Resting, it does nothing at all. */
    public void rest(final boolean rest) {
        if (rest != resting) diary.note(System.currentTimeMillis(), rest ? "Snag was switched off." : "Snag was switched on again.");
        resting = rest;
        picture.rest(rest);
        world.rest(rest);
        watcher.rest(rest);
    }

    public boolean resting() {
        return resting;
    }

    Watcher watcher() {
        return watcher;
    }

    Pauses pauses() {
        return pauses;
    }

    public Beat picture() {
        return picture;
    }

    public Beat world() {
        return world;
    }

    public Diary diary() {
        return diary;
    }

    /** All late pictures so far, added up. */
    public Stutter stutter() {
        return stutter;
    }

    /** Hands over the table on the clerk's thread, with this name on it (null for none). Answers false when it is already looking for another one. */
    public boolean costs(final int seconds, final String place, final Consumer<Costs.Table> done) {
        if (counted != null) return false;
        final Costs costs = new Costs(judge);
        return Sampler.start(watcher, picture, world, seconds * 1_000_000_000L, new Sampler.Sink() {
            @Override
            public void look(final Beat.Kind kind, final Look look) {
                counting.add(() -> costs.add(kind, look));
            }

            @Override
            public void done(final Sampler.Result result) {
                counted = () -> done.accept(costs.table(result, place, System.currentTimeMillis(), senses.asker()));
            }
        });
    }

    private void count() {
        final Runnable last = counted; // read first: everything it counts is in the queue by now
        for (Runnable next = counting.next(); next != null; next = counting.next()) next.run();
        if (last == null) return;
        counted = null;
        last.run();
    }

    /** On the late thread itself, so it only puts the case on the pile. */
    private void late(final Beat.Late late) {
        if (resting || stopped) return;
        watcher.await(late);
        if (!cases.add(new Case(clock(late.start()), late))) watcher.take(late);
    }

    private long clock(final long nanos) {
        return clock + nanos / 1_000_000L;
    }

    private void judge(final Case next) {
        final Beat.Late late = next.late;
        final List<Span> unwoken = watcher.unwoken(late.start(), late.end());
        final Hitch hitch = new Hitch(late.crowded(unwoken), watcher.take(late), pauses.during(late.start(), late.end()), watcher.standstills(late.start(), late.end()), unwoken, late.stops() > 0 ? senses.asker() : null);
        if (late.kind() == Beat.Kind.PICTURE) {
            final Split split = judge.split(hitch);
            stutter.late(next.clock, hitch.late(), split);
            listener.late(next.clock, hitch, split);
        }
        if (!late.still()) return;
        final Verdict verdict = judge.judge(hitch);
        diary.add(next.clock, hitch, verdict);
        listener.hitch(next.clock, hitch, verdict);
    }

    /** What the clerk does each time it wakes: one late beat at most. Answers how long it wants to sleep then, in nanoseconds. */
    long turn() {
        try {
            if (senses.now() - second >= 1_000_000_000L) {
                second = senses.now();
                everySecond.run();
            }
            count();
            for (Pace.Second one = seconds.next(); one != null; one = seconds.next()) {
                stutter.second(clock(one.start()), one);
                listener.second(clock(one.start()), one);
            }
            if (open == null) open = cases.next();
            if (open == null) return LISTENS;
            final long wait = open.late.end() + PATIENCE - senses.now();
            if (wait > 0) return wait;
            final Case next = open;
            open = null;
            judge(next);
        } catch (final Throwable e) { // out of memory above all: whoever asks has to hear that nothing is judged any more
            broke(e);
        }
        return 0;
    }

    private void judgeAll() {
        while (!stopped) {
            try {
                final long wait = turn();
                if (wait > 0) TimeUnit.NANOSECONDS.sleep(wait);
            } catch (final InterruptedException e) {
                // nobody interrupts it; the loop asks for the mark anyway
            }
        }
        try {
            everySecond.run(); // the last word on the page, above all when it broke
            listener.over();
        } catch (final RuntimeException e) {
            trouble.accept(e);
        }
    }
}
