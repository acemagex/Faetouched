package dev.acemagex.snag.judge;

import dev.acemagex.snag.judge.Verdict.Why;
import dev.acemagex.snag.look.Beat;
import dev.acemagex.snag.look.Look;
import dev.acemagex.snag.look.Span;
import dev.acemagex.snag.look.Watcher;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.IntPredicate;

/**
 * Finds the cause of a hitch in its looks, and says "unknown" when they do not carry one.
 *
 * <p>A look stands for the time until the next one, since the watcher looks less often the longer a hitch lasts. A mod is
 * named only when there are at least {@link #ENOUGH} looks, they stand for at least half of the time that was too much, and
 * at least {@link #MOST} of their time shows the same mod. Stops of the whole program are known without looks: Java counts them itself.
 */
public final class Judge {

    static final int ENOUGH = 3;
    static final double MOST = 0.6;
    /** A thread that could run and had less of a processor than this did not get one. */
    private static final double RAN = 0.35;
    /** Windows counts a thread's processor time in steps of 16 ms, too coarse for a short hitch. */
    private static final long COUNTABLE = 80_000_000L;
    /**
     * The watcher has the highest rank and wants to look every few milliseconds. When it got no turn for so long either, no processor was
     * free for anybody. A thread in a long calculation can't be looked at for a while too, but that one uses a processor.
     */
    private static final long UNWATCHED = 150_000_000L;
    /** No look stands for much more than the step to the next one: when that comes late, nobody knows what was between. */
    private static final long LEAST_REACH = 50_000_000L;
    /** Calls in which the game waits for the graphics card. Any other call into the driver is work the caller asked for. */
    private static final Set<String> CARD = Set.of("glfwSwapBuffers", "glFinish", "glClientWaitSync", "nglClientWaitSync", "glFenceSync", "nglFenceSync");
    private static final String SWAP = "glfwSwapBuffers";
    /** What the game does in that call. */
    private static final String HANDED = "handing the finished picture over";
    /** Java's own ways of waiting that a thread's state calls running, or that are about to end. */
    private static final Set<String> PAUSES = Set.of("yield0", "yield", "onSpinWait", "park", "parkNanos", "sleep", "sleep0", "sleepNanos", "sleepNanos0", "wait", "wait0");
    /** The game's loop that waits for something and runs other tasks meanwhile. */
    private static final Set<String> LOOP = Set.of("waitForTasks", "managedBlock", "waitUntilNextTick", "haveTime");
    /** The game asks for the time through these. */
    private static final Set<String> CLOCK = Set.of("getNanos", "getMillis", "lambda$_initGlfw$2");

    private static final Set<Known.Sort> WHAT = Set.of(Known.Sort.DOING, Known.Sort.ASKED);
    private static final Set<Known.Sort> WHERE = Set.of(Known.Sort.PLACE);
    private static final Set<Known.Sort> LIMITS = Set.of(Known.Sort.PURPOSE);

    private final Names names;
    private final Known known;

    public Judge(final Names names, final Known known) {
        this.names = names;
        this.known = known;
    }

    /**
     * One look, understood.
     *
     * @param line      the line that shows whose code it is; for Minecraft itself the topmost that is not Java's own, or null
     * @param holderMod whose code the thread ran that held the lock
     */
    record Sight(Why why, String mod, StackTraceElement line, String doing, String place, String holder, String holderMod) {
    }

    public Verdict judge(final Hitch hitch) {
        final long excess = hitch.excess();
        final long start = hitch.late().start();
        final long end = hitch.late().end();
        final List<Look> looks = hitch.looks();
        final int n = looks.size();
        final List<Span> stops = new ArrayList<>(hitch.standstills());
        stops.addAll(hitch.pauses());
        final boolean counted = hitch.late().stopped() >= 0;
        final long stopped = stopped(hitch, stops);
        final long cleared = cleared(hitch, stopped);
        if (2 * cleared >= excess) return Verdict.plain(Why.MEMORY, 100, n);

        final Sight[] sights = looks.stream().map(this::understand).toArray(Sight[]::new);
        final long[] worth = worth(hitch.late().kind(), looks, stops, end, LEAST_REACH);
        // A stop doesn't hold up a thread that waits for the card or for its time anyway, only its return from there: then the longest one counts.
        final boolean waits = n >= ENOUGH && share(worth, i -> sights[i].why == Why.CARD || sights[i].why == Why.ON_PURPOSE) >= MOST;
        final long held = waits ? stops.stream().mapToLong(s -> Math.min(s.to(), end) - Math.max(s.from(), start)).max().orElse(0) : stopped;
        if (2 * held >= excess) {
            return 2 * cleared >= stopped ? Verdict.plain(Why.MEMORY, 100, n) : new Verdict(Why.STANDSTILL, counted ? hitch.asker() : null, null, null, null, null, 100, n, List.of());
        }
        final List<Verdict.Seen> seen = seen(sights, worth);
        final long alone = hitch.late().length() - stopped;
        final boolean ran = hitch.late().cpu() >= RAN * alone;
        final boolean unseen = 2 * (Arrays.stream(worth).sum() + (waits ? stopped : 0)) < excess;
        if (unseen && !ran && alone >= UNWATCHED && Arrays.stream(sights).allMatch(s -> s.why == Why.WORKING)) return Verdict.plain(Why.STARVED, 100, n);
        // The time it ran is measured to the microsecond here, so a shorter hitch can be told too.
        final boolean waited = share(worth, i -> sights[i].why == Why.WAITING || sights[i].why == Why.LOCK) >= 0.5;
        if ((n < ENOUGH || unseen) && hitch.late().exact() && !ran && !waited && 2 * hitch.crowded() >= alone) return Verdict.plain(Why.STARVED, 100, n);
        if (n < ENOUGH || unseen) return new Verdict(Why.UNKNOWN, null, null, null, null, null, 0, n, seen);
        for (final Why why : List.of(Why.ON_PURPOSE, Why.CARD)) {
            final double share = share(worth, i -> sights[i].why == why);
            // The world's rest ends 50 ms after its tick began at the latest. In a late tick it is a thread that was not woken in time.
            if (share >= MOST) return Verdict.plain(why == Why.ON_PURPOSE && hitch.late().kind() == Beat.Kind.WORLD ? Why.STARVED : why, percent(share), n);
        }
        final double ready = share(worth, i -> couldRun(looks.get(i)));
        if ((hitch.late().exact() || hitch.late().length() >= COUNTABLE) && ready >= MOST && !ran) return Verdict.plain(Why.STARVED, percent(ready), n);

        final Verdict.Seen first = seen.getFirst();
        final double its = share(worth, i -> Objects.equals(sights[i].mod, first.who()));
        if (its < MOST) return new Verdict(Why.UNKNOWN, null, null, null, null, null, percent(its), n, seen);
        final long[] of = worth.clone();
        for (int i = 0; i < n; i++) if (!Objects.equals(sights[i].mod, first.who())) of[i] = 0;
        return new Verdict(most(sights, of, Sight::why), first.who(), doing(sights, of), agreed(sights, of, Sight::place), agreed(sights, of, Sight::holder), agreed(sights, of, Sight::holderMod), percent(its), n, List.of());
    }

    public Split split(final Hitch hitch) {
        return Split.of(hitch, this);
    }

    /** How long Java had stopped all threads in it. */
    static long stopped(final Hitch hitch, final List<Span> stops) {
        return hitch.late().stopped() >= 0 ? hitch.late().stopped() : Span.within(stops, hitch.late().start(), hitch.late().end());
    }

    /** How much of that was for its memory. */
    static long cleared(final Hitch hitch, final long stopped) {
        final long start = hitch.late().start();
        final long end = hitch.late().end();
        final long clearings = hitch.pauses().stream().filter(p -> p.touches(start, end)).count();
        final boolean others = hitch.late().stopped() < 0 || hitch.late().stops() > clearings;
        // Java's report leaves out how long it waited until all threads had halted. Without other stops, all of that belongs to the memory.
        return others ? Math.min(stopped, Span.within(hitch.pauses(), start, end)) : stopped;
    }

    /** The time each look stands for: until the next one, without stops of the whole program, and never much more than was planned. */
    static long[] worth(final Beat.Kind kind, final List<Look> looks, final List<Span> stops, final long end, final long reach) {
        final long[] worth = new long[looks.size()];
        for (int i = 0; i < worth.length; i++) {
            final long from = looks.get(i).at();
            final long to = i + 1 < worth.length ? looks.get(i + 1).at() : end;
            worth[i] = Math.clamp(to - from - Span.within(stops, from, to), 1, Math.max(reach, 3 * Watcher.step(kind, i)));
        }
        return worth;
    }

    /** One look as a piece of a late picture. Here every call into the graphics card's driver counts as the card's, whoever asked for it. */
    Split.Piece piece(final Look look, final long time) {
        final Sight sight = understand(look);
        final StackTraceElement[] stack = look.stack();
        final String line = sight.line == null ? null : Owners.inShort(sight.line);
        final String what = sight.doing != null ? sight.doing : sight.place;
        return switch (sight.why) {
            case ON_PURPOSE, STARVED -> Split.Piece.plain(sight.why, time);
            case CARD -> Arrays.stream(stack).limit(4).anyMatch(l -> l.getMethodName().equals(SWAP)) ? new Split.Piece(Why.CARD, true, null, HANDED, null, time) : new Split.Piece(Why.CARD, true, sight.mod, what, line, time);
            case WORKING -> new Split.Piece(inDriver(stack) ? Why.CARD : stack[0].isNativeMethod() ? Why.OUTSIDE : Why.WORKING, true, sight.mod, what, line, time);
            case WAITING -> new Split.Piece(Why.WAITING, true, sight.mod, sight.doing != null || what == null ? what : what + " and waiting for another part of the game", line, time);
            case DISK -> new Split.Piece(Why.DISK, true, sight.mod, sight.doing != null || what == null ? what : what + " and reading or writing files", line, time);
            case LOCK -> new Split.Piece(Why.LOCK, true, sight.mod, held(sight, what), line, time);
            default -> new Split.Piece(sight.why, true, sight.mod, what, line, time);
        };
    }

    private String held(final Sight sight, final String what) {
        if (sight.holderMod == null || sight.holderMod.equals(sight.mod)) return what;
        return (what == null ? "" : what + "; ") + names.nameOf(sight.holderMod) + " held it";
    }

    private static boolean inDriver(final StackTraceElement[] stack) {
        if (!stack[0].isNativeMethod()) return false;
        for (final StackTraceElement line : stack) {
            if (!line.getClassName().startsWith("org.lwjgl.system.")) return line.getClassName().startsWith("org.lwjgl.opengl.");
        }
        return false;
    }

    Sight understand(final Look look) {
        final StackTraceElement[] stack = look.stack();
        Known.Found doing = known.find(stack, WHAT);
        if (doing != null && doing.rule().sort() == Known.Sort.ASKED && !waits(look)) {
            // The game runs other tasks while it waits for this. When a mod is at work in one of them, that is what takes the time.
            final Sight inside = understand(new Look(look.at(), look.state(), Arrays.copyOf(stack, doing.first()), look.holder()));
            if (inside.mod != null) return inside;
        }
        final Known.Found place = known.find(stack, WHERE);
        final boolean asked = doing != null && doing.rule().sort() == Known.Sort.ASKED;
        final int from = asked ? doing.line() + 1 : 0;
        final int at = Owners.at(stack, from, names, known);
        final StackTraceElement line = at >= 0 ? stack[at] : Arrays.stream(stack).skip(from).filter(l -> !ofJava(l) && !l.getClassName().startsWith("org.lwjgl.system.")).findFirst().orElse(null);
        final Look.Holder holder = look.holder();
        return new Sight(why(look), Owners.of(stack, at, names), line, doing == null ? null : doing.rule().words(), place == null ? null : place.rule().words(), holder == null ? null : holder.thread(),
                holder == null ? null : Owners.of(holder.stack(), 0, names, known));
    }

    private Why why(final Look look) {
        final StackTraceElement[] stack = look.stack();
        if (onPurpose(stack)) return Why.ON_PURPOSE;
        if (look.state() == Thread.State.BLOCKED) return Why.LOCK;
        for (int i = 0; i < Math.min(4, stack.length); i++) {
            if (CARD.contains(stack[i].getMethodName())) return Why.CARD;
        }
        if (gaveItsTurn(stack)) return Why.STARVED;
        if (waits(look)) return look.holder() == null ? Why.WAITING : Why.LOCK;
        for (int i = 0; i < Math.min(3, stack.length); i++) {
            final String type = stack[i].getClassName();
            if (type.startsWith("sun.nio.fs.") || type.startsWith("sun.nio.ch.File") || type.startsWith("java.io.File") || type.equals("java.io.RandomAccessFile")) return Why.DISK;
        }
        return Why.WORKING;
    }

    /**
     * After every picture the game offers its processor to whoever waits for one. Windows comes back at once when nobody does. So whoever is
     * seen there has given it away and no other was free.
     */
    private static boolean gaveItsTurn(final StackTraceElement[] stack) {
        int i = 0;
        while (i < stack.length && stack[i].getClassName().equals("java.lang.Thread") && stack[i].getMethodName().startsWith("yield")) i++;
        return i > 0 && i < stack.length && stack[i].getClassName().equals("net.minecraft.client.Minecraft") && stack[i].getMethodName().contains("runTick");
    }

    /** Clicks, keys and other tasks run inside the same calls as these waits. Only when nothing else runs above it is it a wait. */
    private boolean onPurpose(final StackTraceElement[] stack) {
        final Known.Found limit = known.find(stack, LIMITS);
        if (limit == null) return false;
        // The loop starts every other work by asking for a task. Until then it looks at the clock and gives its turn away, by whatever name a mod calls that.
        final boolean loop = ofTheLoop(stack[limit.line()]);
        for (int i = 0; i < limit.first(); i++) {
            if (loop ? Known.isTask(stack[i]) : !harmless(stack[i]) && !limit.rule().fits(stack[i])) return false;
        }
        return true;
    }

    /** Whether the thread waited for something. The game's own loop does so by giving its turn away again and again, which Java calls running. */
    private static boolean waits(final Look look) {
        if (look.state() == Thread.State.WAITING || look.state() == Thread.State.TIMED_WAITING) return true;
        for (final StackTraceElement line : look.stack()) {
            if (ofJava(line) && PAUSES.contains(line.getMethodName())) return true;
            if (!harmless(line)) return ofTheLoop(line);
        }
        return false;
    }

    /** Whether it had work to do that needed a processor: not a wait, and not a call into the driver or Windows. */
    private static boolean couldRun(final Look look) {
        return look.state() == Thread.State.RUNNABLE && !look.stack()[0].isNativeMethod() && !waits(look);
    }

    private static boolean ofJava(final StackTraceElement line) {
        final String type = line.getClassName();
        return type.startsWith("java.") || type.startsWith("jdk.") || type.startsWith("sun.");
    }

    private static boolean harmless(final StackTraceElement line) {
        return ofJava(line) || line.getClassName().startsWith("org.lwjgl.") || CLOCK.contains(line.getMethodName());
    }

    /** Also as Java and mods rename it: {@code lambda$waitUntilNextTick$10}, {@code mixinextras$bridge$managedBlock$341}. */
    private static boolean ofTheLoop(final StackTraceElement line) {
        if (!line.getClassName().startsWith("net.minecraft.")) return false;
        for (final String part : line.getMethodName().split("\\$")) if (LOOP.contains(part)) return true;
        return false;
    }

    private static double share(final long[] worth, final IntPredicate which) {
        long all = 0;
        long those = 0;
        for (int i = 0; i < worth.length; i++) {
            all += worth[i];
            if (which.test(i)) those += worth[i];
        }
        return all == 0 ? 0 : (double) those / all;
    }

    private static int percent(final double share) {
        return (int) Math.round(100 * share);
    }

    private static <T> Map<T, Long> sums(final Sight[] sights, final long[] worth, final Function<Sight, T> of) {
        final Map<T, Long> sums = new HashMap<>();
        for (int i = 0; i < sights.length; i++) if (worth[i] > 0) sums.merge(of.apply(sights[i]), worth[i], Long::sum);
        return sums;
    }

    private static <T> T most(final Sight[] sights, final long[] worth, final Function<Sight, T> of) {
        return sums(sights, worth, of).entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
    }

    /** What at least {@link #MOST} of the time says, or null. */
    private static String agreed(final Sight[] sights, final long[] worth, final Function<Sight, String> of) {
        final long all = Arrays.stream(worth).sum();
        return sums(sights, worth, of).entrySet().stream().filter(e -> e.getKey() != null && e.getValue() >= MOST * all).map(Map.Entry::getKey).findFirst().orElse(null);
    }

    /** What it was doing. One hitch can hold two things, such as waking helpers and then waiting for them: both are said when it takes both. */
    private static String doing(final Sight[] sights, final long[] worth) {
        final String one = agreed(sights, worth, Sight::doing);
        if (one != null) return one;
        final long all = Arrays.stream(worth).sum();
        final List<Map.Entry<String, Long>> two = sums(sights, worth, Sight::doing).entrySet().stream().filter(e -> e.getKey() != null).sorted((a, b) -> Long.compare(b.getValue(), a.getValue())).limit(2).toList();
        return two.size() == 2 && two.get(0).getValue() + two.get(1).getValue() >= MOST * all && two.get(1).getValue() >= all / 5 ? two.get(0).getKey() + ", and " + two.get(1).getKey() : null;
    }

    private static List<Verdict.Seen> seen(final Sight[] sights, final long[] worth) {
        final double all = Arrays.stream(worth).sum();
        return sums(sights, worth, s -> new Verdict.Seen(s.mod, 0)).entrySet().stream().sorted((a, b) -> Long.compare(b.getValue(), a.getValue())).limit(3)
                .map(e -> new Verdict.Seen(e.getKey().who(), percent(e.getValue() / all))).toList();
    }
}
