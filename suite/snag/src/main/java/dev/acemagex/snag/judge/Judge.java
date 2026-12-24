package dev.acemagex.snag.judge;

import dev.acemagex.snag.judge.Verdict.Why;
import dev.acemagex.snag.look.Look;
import dev.acemagex.snag.look.Span;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * Finds the cause of a hitch in its looks, and says "unknown" when they do not carry one.
 *
 * <p>A mod is named only when at least {@link #ENOUGH} looks were taken, they cover at least half of the time that was too
 * much, and at least {@link #MOST} of them show the same mod. Stops of the whole program are known without looks.
 */
public final class Judge {

    static final int ENOUGH = 3;
    static final double MOST = 0.6;
    /** A thread that could run and had less of a processor than this did not get one. */
    private static final double RAN = 0.35;
    /** Windows counts a thread's processor time in steps of 16 ms, too coarse for a short hitch. */
    private static final long COUNTABLE = 80_000_000L;
    /** Calls in which the game waits for the graphics card. Any other call into the driver is work the caller asked for. */
    private static final Set<String> CARD = Set.of("glfwSwapBuffers", "glFinish", "glClientWaitSync", "nglClientWaitSync", "glFenceSync", "nglFenceSync");

    private static final Set<Known.Sort> WHAT = Set.of(Known.Sort.DOING, Known.Sort.ASKED);
    private static final Set<Known.Sort> WHERE = Set.of(Known.Sort.PLACE);
    private static final Set<Known.Sort> LIMITS = Set.of(Known.Sort.PURPOSE);

    private final Names names;
    private final Known known;

    public Judge(final Names names, final Known known) {
        this.names = names;
        this.known = known;
    }

    /** One look, understood. */
    record Sight(Why why, String mod, String doing, String place, String holder) {
    }

    public Verdict judge(final Hitch hitch) {
        final long excess = hitch.excess();
        final long start = hitch.late().start();
        final long end = hitch.late().end();
        final int n = hitch.looks().size();
        final long cleared = Span.within(hitch.pauses(), start, end);
        if (2 * cleared >= excess) return Verdict.plain(Why.MEMORY, n, n);
        final List<Span> stops = new ArrayList<>(hitch.standstills());
        stops.addAll(hitch.pauses());
        if (2 * (Span.within(stops, start, end) - cleared) >= excess) return Verdict.plain(Why.STANDSTILL, n, n);

        final List<Sight> sights = hitch.looks().stream().map(this::understand).toList();
        final List<Verdict.Seen> seen = seen(sights);
        if (n < ENOUGH || 2 * (hitch.looks().getLast().at() - hitch.looks().getFirst().at()) < excess && end - hitch.looks().getFirst().at() < excess / 2) {
            return new Verdict(Why.UNKNOWN, null, null, null, null, 0, n, seen);
        }
        for (final Why why : List.of(Why.ON_PURPOSE, Why.CARD)) {
            final int shows = (int) sights.stream().filter(s -> s.why == why).count();
            if (shows >= MOST * n) return Verdict.plain(why, shows, n);
        }
        final int ready = (int) hitch.looks().stream().filter(l -> l.state() == Thread.State.RUNNABLE).count();
        if (hitch.late().length() >= COUNTABLE && ready >= MOST * n && hitch.late().cpu() < RAN * hitch.late().length() && sights.stream().filter(s -> s.why == Why.DISK).count() * 2 < n) {
            return Verdict.plain(Why.STARVED, ready, n);
        }
        final Map.Entry<Verdict.Seen, Integer> first = most(sights, s -> new Verdict.Seen(s.mod, 0));
        if (first.getValue() < MOST * n) return new Verdict(Why.UNKNOWN, null, null, null, null, first.getValue(), n, seen);
        final String mod = first.getKey().who();
        final List<Sight> its = sights.stream().filter(s -> Objects.equals(s.mod, mod)).toList();
        return new Verdict(most(its, Sight::why).getKey(), mod, agreed(its, Sight::doing), agreed(its, Sight::place), agreed(its, Sight::holder), its.size(), n, List.of());
    }

    Sight understand(final Look look) {
        final StackTraceElement[] stack = look.stack();
        final Known.Found doing = known.find(stack, WHAT);
        final Known.Found place = known.find(stack, WHERE);
        final boolean asked = doing != null && doing.rule().sort() == Known.Sort.ASKED;
        final String mod = Owners.of(stack, asked ? doing.line() + 1 : 0, names, known);
        return new Sight(why(look), mod, doing == null ? null : doing.rule().words(), place == null ? null : place.rule().words(), look.holder() == null ? null : look.holder().thread());
    }

    private Why why(final Look look) {
        final StackTraceElement[] stack = look.stack();
        if (known.find(stack, LIMITS) != null) return Why.ON_PURPOSE;
        if (look.state() == Thread.State.BLOCKED) return Why.LOCK;
        for (int i = 0; i < Math.min(4, stack.length); i++) {
            if (CARD.contains(stack[i].getMethodName())) return Why.CARD;
        }
        if (look.state() == Thread.State.WAITING || look.state() == Thread.State.TIMED_WAITING) return look.holder() == null ? Why.WAITING : Why.LOCK;
        for (int i = 0; i < Math.min(3, stack.length); i++) {
            final String type = stack[i].getClassName();
            if (type.startsWith("sun.nio.fs.") || type.startsWith("sun.nio.ch.File") || type.startsWith("java.io.File") || type.equals("java.io.RandomAccessFile")) return Why.DISK;
        }
        return Why.WORKING;
    }

    private static <T> Map.Entry<T, Integer> most(final List<Sight> sights, final Function<Sight, T> of) {
        final Map<T, Integer> count = new HashMap<>();
        for (final Sight sight : sights) count.merge(of.apply(sight), 1, Integer::sum);
        return count.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow();
    }

    /** What at least {@link #MOST} of the looks say, or null. */
    private static String agreed(final List<Sight> sights, final Function<Sight, String> of) {
        final Map<String, Integer> count = new HashMap<>();
        for (final Sight sight : sights) {
            if (of.apply(sight) != null) count.merge(of.apply(sight), 1, Integer::sum);
        }
        return count.entrySet().stream().filter(e -> e.getValue() >= MOST * sights.size()).map(Map.Entry::getKey).findFirst().orElse(null);
    }

    private static List<Verdict.Seen> seen(final List<Sight> sights) {
        final Map<Verdict.Seen, Integer> count = new HashMap<>();
        for (final Sight sight : sights) count.merge(new Verdict.Seen(sight.mod, 0), 1, Integer::sum);
        return count.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(3)
                .map(e -> new Verdict.Seen(e.getKey().who(), Math.round(100f * e.getValue() / sights.size()))).toList();
    }
}
