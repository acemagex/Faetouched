package dev.acemagex.snag;

import dev.acemagex.snag.judge.Costs;
import dev.acemagex.snag.judge.Diary;
import dev.acemagex.snag.judge.Hitch;
import dev.acemagex.snag.judge.Judge;
import dev.acemagex.snag.judge.Known;
import dev.acemagex.snag.judge.Names;
import dev.acemagex.snag.judge.Verdict;
import dev.acemagex.snag.look.Around;
import dev.acemagex.snag.look.Beat;
import dev.acemagex.snag.look.Pauses;
import dev.acemagex.snag.look.Sampler;
import dev.acemagex.snag.look.Watcher;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Everything together: two beats, the watcher that looks at them when they are late, and a clerk that judges a hitch
 * some time after it. It knows nothing of the game, so a test can run it with threads of its own.
 */
public final class Recorder {

    /** Java reports a stop shortly after it, from another thread. The clerk waits this long before it judges. */
    private static final long PATIENCE = 1_000_000_000L;

    private record Case(long clock, Beat.Late late) {
    }

    /** Hears of each hitch once it is judged, on the clerk's thread. {@code clock} is the time at which it began. */
    public interface Listener {
        void hitch(long clock, Hitch hitch, Verdict verdict);
    }

    private final BlockingQueue<Case> cases = new LinkedBlockingQueue<>(1_000);
    private final Beat picture;
    private final Beat world;
    private final Watcher watcher;
    private final Pauses pauses = new Pauses();
    private final Judge judge;
    private final Diary diary = new Diary();
    private final Runnable everySecond;
    private final Listener listener;
    private final Consumer<Throwable> trouble;
    private Thread clerk;
    private volatile boolean stopped;
    private volatile boolean resting;

    /** @param everySecond small work of the owner's that may not run on a game thread */
    public Recorder(final Names names, final Supplier<Around> around, final Runnable everySecond, final Listener listener, final Consumer<Throwable> trouble) {
        picture = Beat.picture(around, this::late);
        world = Beat.world(around, this::late);
        watcher = new Watcher(List.of(picture, world), trouble);
        judge = new Judge(names, Known.read());
        this.everySecond = everySecond;
        this.listener = listener;
        this.trouble = trouble;
    }

    public void start() {
        pauses.start();
        watcher.start();
        clerk = new Thread(this::judgeAll, "Snag clerk");
        clerk.setDaemon(true);
        clerk.setPriority(Thread.MIN_PRIORITY);
        clerk.start();
    }

    public void stop() {
        stopped = true;
        pauses.stop();
        watcher.stop();
        if (clerk != null) clerk.interrupt();
    }

    /** Resting, it notes the time of each beat and does nothing more. */
    public void rest(final boolean rest) {
        resting = rest;
        watcher.rest(rest);
    }

    public boolean resting() {
        return resting;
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

    public void costs(final int seconds, final Consumer<Costs.Table> done) {
        Sampler.start(watcher, picture, world, seconds * 1_000_000_000L, result -> done.accept(Costs.table(result, System.currentTimeMillis(), judge)));
    }

    /** On the late thread itself, so it only puts the case on the pile. */
    private void late(final Beat.Late late) {
        if (resting) return;
        watcher.await(late);
        if (!cases.offer(new Case(System.currentTimeMillis() - late.length() / 1_000_000L, late))) watcher.take(late);
    }

    private void judgeAll() {
        while (!stopped) {
            try {
                everySecond.run();
                final Case next = cases.poll(1, TimeUnit.SECONDS);
                if (next == null) continue;
                final Beat.Late late = next.late;
                final long wait = late.end() + PATIENCE - System.nanoTime();
                if (wait > 0) TimeUnit.NANOSECONDS.sleep(wait);
                final Hitch hitch = new Hitch(late, watcher.take(late), pauses.during(late.start(), late.end()), watcher.standstills(late.start(), late.end()));
                final Verdict verdict = judge.judge(hitch);
                diary.add(next.clock, hitch, verdict);
                listener.hitch(next.clock, hitch, verdict);
            } catch (final InterruptedException e) {
                // stop() has set the mark
            } catch (final RuntimeException | LinkageError e) {
                stop();
                trouble.accept(e);
            }
        }
    }
}
