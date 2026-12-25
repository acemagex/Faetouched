package dev.acemagex.snag.judge;

import dev.acemagex.snag.judge.Verdict.Why;
import dev.acemagex.snag.look.Around;
import dev.acemagex.snag.look.Beat;
import dev.acemagex.snag.look.Pace;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * All late pictures of one session, long and short, added up. One of them alone says little, a hundred together say what makes the
 * game stutter. Loading screens and the time in which another window was in front stay out.
 */
public final class Stutter {

    /** What went on around it, the first that fits. */
    public enum State { ARRIVED, MENU, NEW_LAND, LAND, OTHERWISE }

    /** From this many pieces of land in two seconds on, land counts as being made or loading. */
    static final int MUCH = 20;

    record Key(Why why, boolean whose, String mod, String what) {
    }

    private static final class Sum {
        private long time;
        private int pictures;
        private final Map<String, Long> lines = new HashMap<>();
    }

    /** Some seconds together. The clock is that of their first one. */
    static final class Time {
        private final long clock;
        private long nanos;
        private int pictures;
        private int late;
        private long extra;
        private long longest;
        private final int[] missed = new int[Pace.SCREENS.length];

        private Time(final long clock) {
            this.clock = clock;
        }

        private void add(final Pace.Second second) {
            nanos += second.length();
            pictures += second.pictures();
            for (int i = 0; i < missed.length; i++) missed[i] += second.missed()[i];
            longest = Math.max(longest, second.longest());
        }

        private void add(final long itsExtra) {
            late++;
            extra += itsExtra;
        }

        long clock() {
            return clock;
        }

        double seconds() {
            return nanos / 1e9;
        }

        int pictures() {
            return pictures;
        }

        int late() {
            return late;
        }

        long extra() {
            return extra;
        }

        long longest() {
            return longest;
        }

        int missed(final int screen) {
            return missed[screen];
        }
    }

    /**
     * One line of the table.
     *
     * @param pictures late pictures in which this was a part
     * @param line     the place in the code where it was seen for the longest, or null
     */
    record Row(Key key, long time, int pictures, String line) {
    }

    private final Map<Key, Sum> sums = new HashMap<>();
    private final Map<Why, Long> kinds = new EnumMap<>(Why.class);
    /** For each of {@link Pace#SCREENS}: how many of its refreshes went without a new picture for this reason. */
    private final Map<Why, double[]> lost = new EnumMap<>(Why.class);
    private final double[] lostUnseen = new double[Pace.SCREENS.length];
    private final Map<Why, Integer> mains = new EnumMap<>(Why.class);
    private final Map<State, Time> states = new EnumMap<>(State.class);
    private final TreeMap<Long, Time> minutes = new TreeMap<>();
    private final long[] parts = new long[Beat.Part.values().length];
    private final Time whole = new Time(0);
    private int several;
    private int leftOut;

    private static boolean out(final Around around) {
        return around.loading() || around.away();
    }

    static State state(final Around around) {
        return around.arrived() != null ? State.ARRIVED : around.menu() ? State.MENU : around.newLand() >= MUCH ? State.NEW_LAND : around.land() >= MUCH ? State.LAND : State.OTHERWISE;
    }

    /** @param clock the clock time at which it began, in milliseconds */
    public synchronized void second(final long clock, final Pace.Second second) {
        if (out(second.around())) return;
        whole.add(second);
        states.computeIfAbsent(state(second.around()), k -> new Time(clock)).add(second);
        minutes.computeIfAbsent(clock / 60_000L, k -> new Time(clock)).add(second);
    }

    public synchronized void late(final long clock, final Beat.Late late, final Split split) {
        if (out(late.around())) {
            leftOut++;
            return;
        }
        whole.add(split.extra());
        states.computeIfAbsent(state(late.around()), k -> new Time(clock)).add(split.extra());
        minutes.computeIfAbsent(clock / 60_000L, k -> new Time(clock)).add(split.extra());
        parts[0] += late.extra().between();
        parts[1] += late.extra().moving();
        parts[2] += late.extra().drawing();
        final Why main = split.main();
        if (main == null) several++;
        else mains.merge(main, 1, Integer::sum);
        final Map<Key, Long> its = new HashMap<>();
        for (final Split.Piece piece : split.pieces()) {
            kinds.merge(piece.why(), piece.time(), Long::sum);
            for (int i = 0; i < Pace.SCREENS.length; i++) {
                final double gone = Pace.lost(late.length(), Pace.SCREENS[i]) * piece.time() / split.extra();
                lost.computeIfAbsent(piece.why(), k -> new double[Pace.SCREENS.length])[i] += gone;
                if (piece.why() == Why.WORKING && !piece.whose()) lostUnseen[i] += gone;
            }
            final Key key = new Key(piece.why(), piece.whose(), piece.mod(), piece.what());
            its.merge(key, piece.time(), Long::sum);
            final Sum sum = sums.computeIfAbsent(key, k -> new Sum());
            sum.time += piece.time();
            if (piece.line() != null) sum.lines.merge(piece.line(), piece.time(), Long::sum);
        }
        for (final Key key : its.keySet()) sums.get(key).pictures++;
    }

    /** Only to see whether there is anything new. */
    public synchronized int pictures() {
        return whole.pictures;
    }

    synchronized Time whole() {
        return whole;
    }

    public synchronized double seconds() {
        return whole.seconds();
    }

    /** Late pictures in each minute, as people say it. */
    public synchronized String aMinute() {
        return StutterPage.rate(whole.late, whole.seconds() / 60);
    }

    synchronized Map<State, Time> states() {
        return new EnumMap<>(states);
    }

    /** The minutes in which most went wrong, by the time that was too much, in the order in which they came. */
    synchronized List<Time> worst(final int most) {
        return minutes.values().stream().filter(m -> m.late > 0).sorted(Comparator.comparingLong(m -> -m.extra)).limit(most).sorted(Comparator.comparingLong(Time::clock)).toList();
    }

    synchronized long extra() {
        return kinds.values().stream().mapToLong(Long::longValue).sum();
    }

    synchronized long of(final Why... which) {
        return Arrays.stream(which).mapToLong(w -> kinds.getOrDefault(w, 0L)).sum();
    }

    /** The thread was at work then, and nobody saw with what. */
    synchronized long unseenWork() {
        return sums.entrySet().stream().filter(e -> e.getKey().why() == Why.WORKING && !e.getKey().whose()).mapToLong(e -> e.getValue().time).sum();
    }

    /** @param screen the number of one of {@link Pace#SCREENS} */
    synchronized double lost(final int screen, final Why... which) {
        return Arrays.stream(which).mapToDouble(w -> lost.containsKey(w) ? lost.get(w)[screen] : 0).sum();
    }

    synchronized double lost(final int screen) {
        return lost.values().stream().mapToDouble(l -> l[screen]).sum();
    }

    synchronized double lostUnseen(final int screen) {
        return lostUnseen[screen];
    }

    /** Late pictures of which at least half of the extra time was this. */
    synchronized int mainly(final Why... which) {
        return Arrays.stream(which).mapToInt(w -> mains.getOrDefault(w, 0)).sum();
    }

    synchronized int several() {
        return several;
    }

    synchronized int leftOut() {
        return leftOut;
    }

    synchronized long part(final Beat.Part part) {
        return parts[part.ordinal()];
    }

    /** The heaviest first. */
    synchronized List<Row> rows() {
        final List<Row> rows = new ArrayList<>();
        sums.forEach((key, sum) -> rows.add(new Row(key, sum.time, sum.pictures, sum.lines.entrySet().stream().max(Map.Entry.<String, Long>comparingByValue().thenComparing(Map.Entry.comparingByKey())).map(Map.Entry::getKey).orElse(null))));
        rows.sort(Comparator.comparingLong(r -> -r.time));
        return rows;
    }
}
