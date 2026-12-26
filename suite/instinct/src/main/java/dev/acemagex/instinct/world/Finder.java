package dev.acemagex.instinct.world;

import com.mojang.logging.LogUtils;
import dev.acemagex.instinct.way.Body;
import dev.acemagex.instinct.way.Budget;
import dev.acemagex.instinct.way.Route;
import dev.acemagex.instinct.way.Search;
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

    private final Map<ServerLevel, Land> lands = new IdentityHashMap<>();
    private final LongSupplier clock;
    private final Budget budget;
    /** Faults that were told already: one block that throws would be told of by every look that comes near it. */
    private final Set<String> told = new HashSet<>();

    Finder() {
        this(System::nanoTime);
    }

    /** @param clock nanoseconds */
    Finder(final LongSupplier clock) {
        this.clock = clock;
        budget = new Budget(clock, TURN);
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
        final Seek s = new Seek(land(level).view(ask), body, ask, weight, far);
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
        lands.values().forEach(Land::tick);
        return budget.waiting() > 0 ? budget.tick(Math.min(MOMENT, left)) : 0;
    }

    int waiting() {
        return budget.waiting();
    }

    /** That level is no more, and nobody looks for a way in it. */
    void gone(final ServerLevel level) {
        final Land land = lands.remove(level);
        budget.remove(l -> l instanceof Seek s && s.view.land() == land);
    }

    void clear() {
        budget.clear();
        lands.clear();
        told.clear();
    }

    String say() {
        final int cubes = lands.values().stream().mapToInt(Land::kept).sum();
        final long bytes = lands.values().stream().mapToLong(Land::size).sum();
        return String.format(Locale.ROOT, "%d look for a way now; %d cubes of land are kept, %.1f MB", waiting(), cubes, bytes / 1e6);
    }

    /** A look for a way that goes on in each tick. */
    final class Seek implements Budget.Looks {
        final Land.View view;
        private final Search search;
        private final double weight;
        private final BooleanSupplier far;
        private Search.Now now = Search.Now.LOOKS;
        private boolean broken;

        private Seek(final Land.View view, final Body body, final Search.Ask ask, final double weight, final BooleanSupplier far) {
            this.view = view;
            this.weight = weight;
            this.far = far;
            search = new Search(view.map, body, ask);
        }

        @Override
        public boolean go(final long nanos) {
            if (broken) return true;
            final long until = clock.getAsLong() + nanos;
            try {
                view.renew(() -> clock.getAsLong() >= until);
                do {
                    if (now == Search.Now.WANTS) {
                        view.give(search.wants());
                        now = Search.Now.LOOKS;
                    } else now = search.work(BIT);
                } while (now != Search.Now.DONE && clock.getAsLong() < until);
            } catch (final RuntimeException | LinkageError ex) { // another mod's block may throw as it is asked for its shape
                broke(ex);
            }
            return done();
        }

        /** It alone comes to nothing: the others' looks and the server go on. */
        private void broke(final Throwable ex) {
            if (told.add(ex.toString())) LOG.error("Instinct: a look for a way broke off; told once", ex);
            broken = true;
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

        boolean done() {
            return broken || now == Search.Now.DONE;
        }

        /** What it found; before it is done the first steps toward the nearest place so far, which costs as much as a turn. Null where it broke off. */
        @Nullable
        Route route() {
            return broken ? null : search.route();
        }

        int looked() {
            return search.looked();
        }

        void stop() {
            budget.remove(l -> l == this);
        }
    }
}
