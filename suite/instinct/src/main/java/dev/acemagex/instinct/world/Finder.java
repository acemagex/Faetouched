package dev.acemagex.instinct.world;

import com.mojang.logging.LogUtils;
import dev.acemagex.instinct.way.AirRoute;
import dev.acemagex.instinct.way.AirSearch;
import dev.acemagex.instinct.way.Body;
import dev.acemagex.instinct.way.Budget;
import dev.acemagex.instinct.way.Floors;
import dev.acemagex.instinct.way.Journey;
import dev.acemagex.instinct.way.Route;
import dev.acemagex.instinct.way.Scout;
import dev.acemagex.instinct.way.Search;
import dev.acemagex.instinct.way.Soar;
import dev.acemagex.instinct.way.Trace;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Finds ways for the creatures of a server, over the land they share ({@link Land}) and out of the one sum of time in a tick that
 * they share too ({@link Budget}). Server thread.
 */
final class Finder {
    private static final Logger LOG = LogUtils.getLogger();
    /** What all looks for a way together may take of a tick, in nanoseconds, and a common creature's turn in it. Placeholders. */
    static final long MOMENT = 1_000_000;
    private static final long TURN = 30_000;
    /** Places looked at between two looks at the clock. */
    private static final int BIT = 10;
    /** The same in the air, where a place has more others about it. */
    private static final int AIR_BIT = 3;
    /** Places a look has seen before anybody sets out by it: in a crowd its first turn may come late, and nothing leads anywhere yet. A placeholder. */
    private static final int FEW = 20;

    private final Map<ServerLevel, Land> lands = new IdentityHashMap<>();
    private LongSupplier clock;
    private final Budget budget;
    /** Ticks so far, for what a look tells of itself. */
    private int tick;
    /** Faults that were told already: one block that throws would be told of by every look that comes near it. */
    private final Set<String> told = new HashSet<>();

    Finder() {
        this(System::nanoTime);
    }

    /** @param clock nanoseconds */
    Finder(final LongSupplier clock) {
        this.clock = clock;
        budget = new Budget(() -> this.clock.getAsLong(), TURN);
    }

    /** For a row: another clock, or null for the real one. */
    void clock(@Nullable final LongSupplier other) {
        clock = other == null ? System::nanoTime : other;
    }

    Land land(final ServerLevel level) {
        return lands.computeIfAbsent(level, Land::new);
    }

    /**
     * Begins to look for a way. Whoever asks takes {@link Seek#route} once it is {@link Seek#done}, and calls {@link Seek#stop} if it
     * wants none any more.
     *
     * @param weight how many turns of a common creature its turn is as long as
     * @param far    whether it is far from every player now: then the others come first, and it has a turn in every {@link Life#SELDOM}th tick
     */
    Seek seek(final ServerLevel level, final Body body, final Search.Ask ask, final double weight, final BooleanSupplier far) {
        return seek(level, body, ask, ask.x0(), ask.y0(), ask.z0(), weight, far);
    }

    /** The same for a body that stands elsewhere, at x, y, z, and will go over the land of this look. */
    Seek seek(final ServerLevel level, final Body body, final Search.Ask ask, final double x, final double y, final double z, final double weight, final BooleanSupplier far) {
        return seek(level, body, ask, x, y, z, weight, far, null);
    }

    /** @param trace where it notes what it does, for somebody who looks on; null where nobody does */
    Seek seek(final ServerLevel level, final Body body, final Search.Ask ask, final double x, final double y, final double z, final double weight, final BooleanSupplier far, @Nullable final Trace trace) {
        final Seek s = new Seek(land(level).view(ask, x, y, z), body, ask, weight, far, trace);
        budget.add(s);
        return s;
    }

    /** Begins to look for a way through the air, for a box so wide and high, on the terms of {@link #seek}. */
    AirSeek seek(final ServerLevel level, final double wide, final double high, final AirSearch.Ask ask, final BooleanSupplier far) {
        final AirSeek s = new AirSeek(land(level).view(ask.x0(), ask.y0(), ask.z0(), ask.x0(), ask.y0(), ask.z0(), ask.x1(), ask.y1(), ask.z1()), wide, high, ask, far);
        budget.add(s);
        return s;
    }

    /**
     * The end of a tick: the looks go on.
     *
     * @param left nanoseconds that whoever looked about before them left of this tick
     * @return those that they took
     */
    long tick(final long left) {
        tick++;
        lands.values().forEach(Land::tick);
        return budget.waiting() > 0 ? budget.tick(Math.min((long) (MOMENT * Settings.time()), left)) : 0;
    }

    /** Somebody looks about for something other than a way, out of the same sum of time. */
    void joins(final Budget.Looks who) {
        budget.add(who);
    }

    void leaves(final Budget.Looks who) {
        budget.remove(l -> l == who);
    }

    /** Ticks so far. */
    int tick() {
        return tick;
    }

    /** Nanoseconds, by the clock that all turns are measured by. */
    long now() {
        return clock.getAsLong();
    }

    int waiting() {
        return budget.waiting();
    }

    /** That level is no more, and nobody looks for a way in it. */
    void gone(final ServerLevel level) {
        final Land land = lands.remove(level);
        budget.remove(l -> l instanceof Seek s && s.view.land() == land || l instanceof AirSeek a && a.view.land() == land || l instanceof Spots.Round s && s.level() == level);
    }

    void clear() {
        budget.clear();
        lands.clear();
        told.clear();
    }

    String say() {
        final int cubes = lands.values().stream().mapToInt(Land::kept).sum();
        final long bytes = lands.values().stream().mapToLong(l -> l.size() + l.reaches.size()).sum();
        final int reaches = lands.values().stream().mapToInt(l -> l.reaches.kept()).sum();
        final long served = lands.values().stream().mapToLong(l -> l.reaches.served()).sum();
        return String.format(Locale.ROOT, "%d look for a way or a place now; %d cubes of land are kept, %.1f MB; from %d places it is known how far one comes, which was of use %d times", waiting(), cubes, bytes / 1e6, reaches, served);
    }

    void tells(final Throwable ex) {
        if (told.add(ex.toString())) LOG.error("Instinct: a look for a way or a place broke off; told once", ex);
    }

    /** A look for a way through the air. It knows nothing of others, and nobody waits for it. */
    final class AirSeek implements Budget.Looks, Soar.Look {
        final Land.View view;
        private final BooleanSupplier far;
        @Nullable private AirSearch search;
        @Nullable private AirRoute route;

        private AirSeek(final Land.View view, final double wide, final double high, final AirSearch.Ask ask, final BooleanSupplier far) {
            this.view = view;
            this.far = far;
            search = new AirSearch(view.map, wide, high, ask);
        }

        @Override
        public boolean go(final long nanos) {
            if (search == null) return true;
            final long until = clock.getAsLong() + nanos;
            try {
                view.renew(() -> clock.getAsLong() >= until);
                do {
                    final Search.Now now = search.work(AIR_BIT);
                    if (now == Search.Now.WANTS) view.give(search.wants());
                    else if (now == Search.Now.DONE) {
                        route = search.route();
                        search = null;
                    }
                } while (search != null && clock.getAsLong() < until);
            } catch (final RuntimeException | LinkageError ex) { // as with one that walks
                tells(ex);
                search = null;
            }
            return search == null;
        }

        @Override
        public int every() {
            return far.getAsBoolean() ? Life.SELDOM : 1;
        }

        @Override
        public boolean done() {
            return search == null;
        }

        @Override
        @Nullable
        public AirRoute route() {
            return route;
        }

        @Override
        public Floors land() {
            return view.map;
        }

        @Override
        public void give(final int... cube) {
            view.give(cube);
        }

        @Override
        public void renew() {
            view.renew(() -> false);
        }

        @Override
        public void stop() {
            search = null;
            budget.remove(l -> l == this);
        }
    }

    /** A look for a way that goes on in each tick. */
    final class Seek implements Budget.Looks, Journey.Look {
        final Land.View view;
        private final Scout scout;
        private final double weight;
        private final BooleanSupplier far;
        private Search.Now now = Search.Now.LOOKS;
        private boolean broken;
        /** Whether somebody asked for the best way so far, and that. */
        private boolean asked;
        @Nullable private Route soFar;
        /** For somebody who looks on, else null; the ticks in which it began and in which it was over; and whether nobody wanted it any more. */
        @Nullable Trace trace;
        private final int began = tick;
        private int over = -1;
        private boolean stopped;

        private Seek(final Land.View view, final Body body, final Search.Ask ask, final double weight, final BooleanSupplier far, @Nullable final Trace trace) {
            this.view = view;
            this.weight = weight;
            this.far = far;
            scout = new Scout(view.land().reaches, view.map, body, ask);
            this.trace = trace;
            if (trace != null) scout.notes(trace);
        }

        @Override
        public boolean go(final long nanos) {
            if (trace == null) return goes(nanos);
            final long from = System.nanoTime(); // not the clock that its turns are measured by: a row has one that goes on whenever it is asked
            final boolean done = goes(nanos);
            trace.took(System.nanoTime() - from);
            if (done) over = tick;
            return done;
        }

        /** Nobody looks on at it any more: what it noted is gone, though a way that it found may be followed for long, and it notes nothing more. */
        void forgets() {
            if (trace == null) return;
            trace = null;
            scout.notes(null);
        }

        private boolean goes(final long nanos) {
            if (done()) return true;
            final long until = clock.getAsLong() + nanos;
            try {
                if (setsOut()) { // as dear as a turn, so it is one
                    soFar = scout.route();
                    return false;
                }
                view.renew(() -> clock.getAsLong() >= until);
                do {
                    if (now == Search.Now.WANTS) {
                        view.give(scout.wants());
                        now = Search.Now.LOOKS;
                    } else now = scout.work(BIT);
                } while (now != Search.Now.DONE && clock.getAsLong() < until);
            } catch (final RuntimeException | LinkageError ex) { // another mod's block may throw as it is asked for its shape
                broke(ex);
            }
            return done();
        }

        /** It alone comes to nothing: the others' looks and the server go on. */
        private void broke(final Throwable ex) {
            tells(ex);
            broken = true;
            scout.stop();
        }

        /** Whether somebody waits for the best way so far, and there is one. */
        private boolean setsOut() {
            return asked && soFar == null && scout.looked() >= FEW;
        }

        @Override
        public boolean waits() {
            return scout.waits() && !setsOut();
        }

        @Override
        public double weight() {
            return weight;
        }

        @Override
        public int every() {
            try {
                return far.getAsBoolean() ? Life.SELDOM : 1;
            } catch (final RuntimeException | LinkageError ex) {
                broke(ex);
                return 1; // to be done with it
            }
        }

        @Override
        public boolean done() {
            return broken || now == Search.Now.DONE;
        }

        /** What it found; null before it is done, and where it broke off. */
        @Override
        @Nullable
        public Route route() {
            return done() ? scout.route() : null;
        }

        /** The first steps toward the nearest place so far. The first call asks for them, and they are there after its next turn. */
        @Override
        @Nullable
        public Route soFar() {
            asked = true;
            return soFar;
        }

        @Override
        public Floors land() {
            return view.map;
        }

        @Override
        public void give(final int... cube) {
            view.give(cube);
        }

        @Override
        public void renew() {
            view.renew(() -> false);
        }

        int looked() {
            return scout.looked();
        }

        /** Ticks from where it began until it was over, or until now: 1 for one that had its answer in the tick that it was asked in. */
        int ticks() {
            return Math.max(1, (over < 0 ? tick : over) - began);
        }

        /** How it stands, in a word: why it ended, as {@link Route.Why} has it, or "looking", "stopped" or "broken". */
        String said() {
            final Route r = route();
            return r != null ? r.why().name().toLowerCase(Locale.ROOT) : done() ? "broken" : stopped ? "stopped" : "looking";
        }

        @Override
        public void stop() {
            if (!stopped && over < 0) over = tick;
            stopped = true;
            scout.stop();
            budget.remove(l -> l == this);
        }
    }
}
