package dev.acemagex.handandhearth.rules;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The six steps of a tick as docs/core.md tells them, done one tick after another with no thought of speed. Written from
 * that page and not from {@link Engine}, so that a mistake in one is not in the other: it shares the engine's records and
 * none of its arithmetic.
 */
final class SlowTwin {

    private final Station station;
    private final Map<String, Process<String>> processes;

    SlowTwin(final Station station, final Map<String, Process<String>> processes) {
        this.station = station;
        this.processes = processes;
    }

    Ran run(final State from, final long ticks, final boolean alone) {
        final Map<String, Long> levels = new HashMap<>();
        station.levels().forEach((name, l) -> levels.put(name, from.levels().containsKey(name) ? from.levels().get(name) : l.starts()));
        final Map<String, Long> pools = new HashMap<>();
        station.pools().forEach((name, p) -> pools.put(name, from.pools().containsKey(name) ? from.pools().get(name) : 0));
        final List<Work> slots = new ArrayList<>();
        for (final Optional<Work> w : from.slots()) {
            // what no file knows any more counts as none where something begins by itself
            final boolean none = w.isEmpty() || stage(w.get()) == null && started() != null;
            slots.add(none ? started() : tidied(w.get()));
        }
        final List<Turn> turns = new ArrayList<>();

        for (long t = 0; t < ticks; t++) {
            // 1. look: every condition is judged by how things stand now
            final Map<String, Long> seen = new HashMap<>(levels);
            seen.putAll(pools);
            for (final String name : station.readings().keySet()) seen.put(name, reading(name, from, from.at() + t, alone));

            // 2. drain
            for (final String name : pools.keySet()) pools.put(name, Math.max(0, pools.get(name) - station.pools().get(name).drains()));

            // 3. eat, 4. gain
            for (int k = 0; k < slots.size(); k++) {
                final Work w = slots.get(k);
                final Stage<String> stage = stage(w);
                if (stage == null || alone && from.alone() + t >= processes.get(w.process()).away()) continue;
                final boolean kept = alone && !processes.get(w.process()).spoils();
                final Set<String> shortOf = new HashSet<>();
                final Map<String, Long> doses = new HashMap<>(w.doses());
                for (final Dose d : stage.doses()) {
                    if (d.eats().isEmpty()) continue;
                    long wants = 0;
                    for (final Gain g : d.gains()) {
                        if (all(g.when(), seen)) wants += g.add();
                    }
                    // no more than still fits
                    wants = Math.min(wants, end(d, doses.get(d.name()), kept) - doses.get(d.name()));
                    if (wants <= 0) continue;
                    final String pool = d.eats().get();
                    if (pools.get(pool) >= wants) {
                        pools.put(pool, pools.get(pool) - wants);
                        doses.put(d.name(), doses.get(d.name()) + wants);
                    } else {
                        shortOf.add(pool);
                    }
                }
                for (final Dose d : stage.doses()) {
                    if (d.eats().isPresent()) continue;
                    long gains = 0;
                    for (final Gain g : d.gains()) {
                        if (all(g.when(), seen) && (g.shortOf().isEmpty() || shortOf.contains(g.shortOf().get()))) gains += g.add();
                    }
                    doses.put(d.name(), Math.max(0, Math.min(end(d, doses.get(d.name()), kept), doses.get(d.name()) + gains)));
                }
                slots.set(k, new Work(w.process(), w.stage(), doses));
            }

            // 5. move
            for (final String name : levels.keySet()) levels.put(name, moved(levels.get(name), station.levels().get(name), seen));

            // 6. turn
            for (int k = 0; k < slots.size(); k++) {
                final Work was = slots.get(k);
                if (stage(was) == null || alone && from.alone() + t >= processes.get(was.process()).away()) continue;
                while (true) {
                    final Work w = slots.get(k);
                    final Stage<String> stage = stage(w);
                    final Fit fit = fit(stage, w);
                    final String next = stage.goes().get(fit);
                    if (next == null) break;
                    turns.add(new Turn(t + 1, k, w.process(), w.stage(), fit, next));
                    final Map<String, Long> kept = new HashMap<>();
                    for (final Dose d : processes.get(w.process()).stage(next).orElseThrow().doses()) {
                        kept.put(d.name(), d.carries() && w.doses().containsKey(d.name()) ? Math.min(d.most(), w.doses().get(d.name())) : 0L);
                    }
                    slots.set(k, new Work(w.process(), next, kept));
                }
            }
        }
        final List<Optional<Work>> after = new ArrayList<>();
        slots.forEach(w -> after.add(Optional.ofNullable(w)));
        // what the station's file does not know stays as it was
        from.levels().forEach(levels::putIfAbsent);
        from.pools().forEach(pools::putIfAbsent);
        return new Ran(new State(from.clock(), from.at() + ticks, from.looked(), alone ? from.alone() + ticks : 0, from.seen(), levels, pools, after), turns, 0);
    }

    /** Where a dose stops: at its most; or, when nobody is there and nothing may spoil, halfway from 0 or its min to its max, or where it is if that is further. */
    private static long end(final Dose d, final long has, final boolean kept) {
        if (!kept || d.right().max() >= d.most()) return d.most();
        final long from = d.right().min() < 0 ? 0 : d.right().min();
        final long halfway = (from + d.right().max()) / 2;
        return has > halfway ? has : halfway;
    }

    /** What an empty slot starts by itself. */
    private Work started() {
        for (final Map.Entry<String, Process<String>> p : processes.entrySet()) {
            if (p.getValue().byItself()) return tidied(new Work(p.getKey(), p.getValue().stages().get(0).name(), Map.of()));
        }
        return null;
    }

    private Stage<String> stage(final Work w) {
        return w == null || !processes.containsKey(w.process()) ? null : processes.get(w.process()).stage(w.stage()).orElse(null);
    }

    /** With every dose its stage has; one the stage does not know is kept until it turns. */
    private Work tidied(final Work w) {
        final Stage<String> stage = stage(w);
        if (stage == null) return w;
        final Map<String, Long> doses = new HashMap<>(w.doses());
        for (final Dose d : stage.doses()) doses.put(d.name(), Math.min(d.most(), w.doses().getOrDefault(d.name(), 0L)));
        return new Work(w.process(), w.stage(), doses);
    }

    private long reading(final String name, final State from, final long clock, final boolean alone) {
        final Reading r = station.readings().get(name);
        final long hour = Math.floorMod(clock, 24_000);
        if (r.only() == Reading.Only.DAY && hour >= 13_000 || r.only() == Reading.Only.NIGHT && hour < 13_000) return 0;
        return alone && r.away().isPresent() ? r.away().getAsLong() : from.seen().getOrDefault(name, 0L);
    }

    private static boolean all(final List<When> when, final Map<String, Long> seen) {
        for (final When w : when) {
            final long v = seen.get(w.of());
            if (v < w.in().min() || v > w.in().max()) return false;
        }
        return true;
    }

    private static long moved(final long now, final Level level, final Map<String, Long> seen) {
        for (final Level.Aim aim : level.towards()) {
            if (!all(aim.when(), seen)) continue;
            final long to = aim.reading().map(seen::get).orElse(aim.to());
            return to > now ? Math.min(to, now + level.rises()) : Math.max(to, now - level.falls());
        }
        return now;
    }

    private static Fit fit(final Stage<String> stage, final Work w) {
        boolean under = false;
        for (final Dose d : stage.doses()) {
            final long has = w.doses().get(d.name());
            if (has > d.right().max()) return Fit.TOO_MUCH;
            under |= has < d.right().min();
        }
        return under ? Fit.TOO_LITTLE : Fit.RIGHT;
    }
}
