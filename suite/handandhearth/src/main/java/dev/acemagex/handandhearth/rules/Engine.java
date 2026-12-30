package dev.acemagex.handandhearth.rules;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.BooleanSupplier;
import java.util.function.IntPredicate;

/**
 * Works out what a station's slots have come to over any stretch of time. Between two events every number moves in a
 * straight line, so the engine jumps from event to event; the answer is the one the six steps of a tick would give, one
 * by one (docs/core.md). Holds no state of its own: one engine serves every station of its kind, on any thread.
 */
public final class Engine<R> {

    /** A block looks at least this often, in ticks of the game, while its chunk ticks. A stretch of more than twice that had nobody there. */
    public static final long LOOK = 100;
    /** The most ticks one run counts, a thousand days: a clock can be set any way ahead, and nobody waits for that to be worked out. */
    public static final long LONGEST = 1000 * Reading.DAY;

    private static final int NONE = -1;

    /** The names of readings, levels and pools, as places in one row of numbers: readings first, then levels, then pools. */
    private final Map<String, Integer> places = new HashMap<>();
    private final Reading[] readings;
    private final String[] readingNames;
    private final LevelPlan[] levels;
    private final Pool[] pools;
    private final String[] poolNames;
    private final Map<String, ProcessPlan<R>> processes = new HashMap<>();
    /** What an empty slot starts by itself. */
    private final Optional<Work> first;

    /** What becomes of a slot next: in so many ticks it is in this stage, and stands like this. */
    public record Next(long after, String stage, Fit fit) { }

    private record Watch(int place, Span in) { }

    private record AimPlan(long to, int reading, Watch[] when) { }

    private record LevelPlan(String name, Level level, AimPlan[] towards) { }

    private record GainPlan(long add, Watch[] when, int shortOf) { }

    private record DosePlan(Dose dose, GainPlan[] gains, int eats) { }

    private record StagePlan<R>(Stage<R> stage, DosePlan[] doses) { }

    private record ProcessPlan<R>(Process<R> process, Map<String, StagePlan<R>> stages) { }

    public Engine(final Station station, final Map<String, Process<R>> processes) {
        this.readingNames = station.readings().keySet().stream().sorted().toArray(String[]::new);
        final String[] levelNames = station.levels().keySet().stream().sorted().toArray(String[]::new);
        this.poolNames = station.pools().keySet().stream().sorted().toArray(String[]::new);
        for (final String[] names : new String[][] {readingNames, levelNames, poolNames}) {
            for (final String name : names) places.put(name, places.size());
        }
        this.readings = new Reading[readingNames.length];
        for (int i = 0; i < readings.length; i++) readings[i] = station.readings().get(readingNames[i]);
        this.levels = new LevelPlan[levelNames.length];
        for (int i = 0; i < levels.length; i++) {
            final Level level = station.levels().get(levelNames[i]);
            levels[i] = new LevelPlan(levelNames[i], level, level.towards().stream()
                    .map(a -> new AimPlan(a.to(), a.reading().map(places::get).orElse(NONE), watches(a.when()))).toArray(AimPlan[]::new));
        }
        this.pools = new Pool[poolNames.length];
        for (int i = 0; i < pools.length; i++) pools[i] = station.pools().get(poolNames[i]);
        processes.forEach((id, p) -> {
            final Map<String, StagePlan<R>> stages = new HashMap<>();
            for (final Stage<R> s : p.stages()) stages.put(s.name(), new StagePlan<>(s, s.doses().stream().map(this::plan).toArray(DosePlan[]::new)));
            this.processes.put(id, new ProcessPlan<>(p, stages));
        });
        this.first = processes.entrySet().stream().filter(e -> e.getValue().byItself()).findFirst()
                .map(e -> new Work(e.getKey(), e.getValue().stages().getFirst().name(), Map.of()));
    }

    private Watch[] watches(final List<When> when) {
        return when.stream().map(w -> new Watch(places.get(w.of()), w.in())).toArray(Watch[]::new);
    }

    private DosePlan plan(final Dose d) {
        return new DosePlan(d, d.gains().stream().map(g -> new GainPlan(g.add(), watches(g.when()), g.shortOf().map(this::pool).orElse(NONE))).toArray(GainPlan[]::new),
                d.eats().map(this::pool).orElse(NONE));
    }

    private int pool(final String name) {
        return places.get(name) - readings.length - levels.length;
    }

    public Optional<Process<R>> process(final String id) {
        return Optional.ofNullable(processes.get(id)).map(ProcessPlan::process);
    }

    /** The stage a piece of work is in, if this station's data knows it. */
    public Optional<Stage<R>> stage(final Work work) {
        return process(work.process()).flatMap(p -> p.stage(work.stage()));
    }

    /** The station so many ticks later, {@link #LONGEST} at most; {@code alone} says that nobody was there. */
    public Ran run(final State state, final long ticks, final boolean alone) {
        return run(state, ticks, alone, k -> false);
    }

    private Ran run(final State state, final long ticks, final boolean alone, final IntPredicate taken) {
        final Run run = new Run(state, alone, taken);
        run.go(Math.min(ticks, LONGEST), () -> false);
        return run.ran();
    }

    /**
     * The station as its clock has it now. A clock that was set back took no time, nor did one of another name, and either is
     * gone on with from where it stands.
     *
     * @param game the game's own ticks, which say whether anybody was there
     */
    public Ran run(final State state, final Clock clock, final long game) {
        return run(state, clock, game, k -> false);
    }

    /**
     * The same for a station that holds things.
     *
     * @param taken the slots where something may lie that is no work: nothing begins there by itself
     */
    public Ran run(final State state, final Clock clock, final long game, final IntPredicate taken) {
        return upTo(state, clock, game, game - state.looked() > 2 * LOOK, taken);
    }

    /**
     * The same for a client, which has only what it was sent. It is there itself, however long ago that was: a look that
     * changed nothing was not sent.
     *
     * @param state as it was sent, never what this gave back: a client's clock is put back now and then, and time would count twice
     */
    public Ran ahead(final State state, final Clock clock) {
        return upTo(state, clock, state.looked(), false, k -> false);
    }

    private Ran upTo(final State state, final Clock clock, final long game, final boolean alone, final IntPredicate taken) {
        final long passed = clock.name().equals(state.clock()) ? clock.since(state.at()) : 0;
        final Ran ran = run(state, passed, alone, taken);
        return new Ran(ran.state().at(clock, game), ran.turns(), ran.looks());
    }

    /** In how many ticks a slot next goes on by itself, if it does within so many, with somebody there. */
    public OptionalLong firstTurn(final State state, final long within) {
        final Run run = new Run(state, false, k -> false);
        run.go(Math.min(within, LONGEST), () -> !run.turns.isEmpty());
        return run.turns.isEmpty() ? OptionalLong.empty() : OptionalLong.of(run.turns.getFirst().after());
    }

    /**
     * When a slot next goes on or comes to stand otherwise, if all around the station stays as it is and somebody is there. What
     * is given off and has found its way out goes on finding it, and what is stuck stays so.
     *
     * @param within in so many ticks at most
     * @param looks  how far ahead it is worked out at most: a station full of other work takes more looks to get anywhere
     */
    public Optional<Next> next(final State state, final int slot, final long within, final int looks) {
        final Run run = new Run(state, false, k -> state.slots().get(k).isPresent());
        final Slot s = run.slots.get(slot);
        if (s.stage == null) return Optional.empty();
        run.watched = s;
        run.airs = true;
        final StagePlan<R> stage = s.stage;
        final Fit fit = s.fit();
        final BooleanSupplier other = () -> s.stage != stage || s.fit() != fit;
        run.go(Math.min(within, LONGEST), () -> other.getAsBoolean() || run.looks >= looks);
        return other.getAsBoolean() ? Optional.of(new Next(run.gone, s.stage.stage().name(), s.fit())) : Optional.empty();
    }

    /** One slot on its way; at rest where the data does not know its work. */
    private final class Slot {
        private final Work was;
        private final ProcessPlan<R> process;
        private StagePlan<R> stage;
        private long[] amounts;
        /** What each dose gains a tick from now to the next event. */
        private long[] rates;
        private boolean on;
        /** What it remembers that its stage does not know: a file may have lost a name, and find it again. */
        private Map<String, Long> unknown = Map.of();

        Slot(final Work work) {
            this.was = work;
            this.process = work == null ? null : processes.get(work.process());
            this.stage = process == null ? null : process.stages().get(work.stage());
            if (stage == null) return;
            enter(stage, work.doses(), true);
            unknown = new HashMap<>(work.doses());
            for (final DosePlan d : stage.doses()) unknown.remove(d.dose().name());
        }

        private void enter(final StagePlan<R> next, final Map<String, Long> had, final boolean same) {
            stage = next;
            amounts = new long[next.doses().length];
            rates = new long[amounts.length];
            for (int i = 0; i < amounts.length; i++) {
                final Dose d = next.doses()[i].dose();
                if (same || d.carries()) amounts[i] = Amount.held(had.getOrDefault(d.name(), 0L), 0, d.most());
            }
        }

        private Map<String, Long> doses() {
            final Map<String, Long> out = new HashMap<>(unknown);
            for (int i = 0; i < amounts.length; i++) out.put(stage.doses()[i].dose().name(), amounts[i]);
            return out;
        }

        /** The later stage its doses send it to by themselves. */
        private String due() {
            return stage.stage().goes().get(fit());
        }

        private Fit fit() {
            return stage.stage().fit(i -> amounts[i]);
        }

        private Optional<Work> work() {
            if (was == null) return Optional.empty();
            return Optional.of(stage == null ? was : new Work(was.process(), stage.stage().name(), doses()));
        }
    }

    private final class Run {
        private final State from;
        private final boolean alone;
        /** Readings, levels and pools as they stand, how each changes a tick, and where it stops. */
        private final long[] value = new long[places.size()];
        private final long[] rate = new long[value.length];
        private final long[] lo = new long[value.length];
        private final long[] hi = new long[value.length];
        private final long[] base = new long[readings.length];
        private final List<Slot> slots = new ArrayList<>();
        private final List<Turn> turns = new ArrayList<>();
        private long gone;
        private int looks;
        /** The slot whose every change of standing is an event; null for none. */
        private Slot watched;
        /** Whether what is given off is let out as it gathers. Otherwise it only gathers, and whoever keeps the station lets it out. */
        private boolean airs;

        Run(final State from, final boolean alone, final IntPredicate taken) {
            this.from = from;
            this.alone = alone;
            for (int i = 0; i < base.length; i++) base[i] = readings[i].base(from.seen().getOrDefault(readingNames[i], 0L), alone);
            for (int i = 0; i < levels.length; i++) value[level(i)] = from.levels().getOrDefault(levels[i].name(), levels[i].level().starts());
            for (int i = 0; i < pools.length; i++) value[pool(i)] = from.pools().getOrDefault(poolNames[i], 0L);
            for (int k = 0; k < from.slots().size(); k++) {
                final Optional<Work> work = from.slots().get(k);
                slots.add(new Slot((taken.test(k) || work.filter(this::goesOn).isPresent() ? work : first).orElse(null)));
            }
        }

        /** Whether this stays where nothing lies: what no file knows any more makes room for what begins by itself now. */
        private boolean goesOn(final Work work) {
            return first.isEmpty() || stage(work).isPresent();
        }

        private int level(final int i) {
            return readings.length + i;
        }

        private int pool(final int i) {
            return readings.length + levels.length + i;
        }

        Ran ran() {
            return new Ran(state(), turns, looks);
        }

        void go(final long ticks, final BooleanSupplier enough) {
            while (gone < ticks && !enough.getAsBoolean()) {
                looks++;
                look();
                final long[] rest = drain();
                final boolean[][] shortOf = eat(rest);
                gain(shortOf);
                final long jump = Math.min(ticks - gone, nextEvent());
                move(jump);
                gone += jump;
                turn();
            }
        }

        // ---- the steps of a tick, as rates that hold until the next event ----------------------------------------------

        private void look() {
            final long clock = from.at() + gone;
            for (int i = 0; i < readings.length; i++) value[i] = readings[i].only().counts(clock) ? base[i] : 0;
            for (int i = 0; i < levels.length; i++) {
                final int at = level(i);
                final Level l = levels[i].level();
                final long aim = aim(levels[i], value[at]);
                rate[at] = aim > value[at] ? l.rises() : aim < value[at] ? -l.falls() : 0;
                lo[at] = Math.min(aim, value[at]);
                hi[at] = Math.max(aim, value[at]);
            }
            for (final Slot s : slots) s.on = s.stage != null && (!alone || from.alone() + gone < s.process.process().away());
        }

        /** Where a dose of a slot stops. */
        private long stops(final Slot s, final int dose) {
            return s.stage.doses()[dose].dose().stops(s.amounts[dose], alone && !s.process.process().spoils());
        }

        private long aim(final LevelPlan level, final long now) {
            for (final AimPlan a : level.towards()) {
                if (holds(a.when())) return a.reading() == NONE ? a.to() : value[a.reading()];
            }
            return now;
        }

        private boolean holds(final Watch[] when) {
            for (final Watch w : when) {
                if (!w.in().has(value[w.place()])) return false;
            }
            return true;
        }

        /** What is left in each pool once it has drained. */
        private long[] drain() {
            final long[] rest = new long[pools.length];
            for (int i = 0; i < pools.length; i++) {
                rest[i] = Math.max(0, value[pool(i)] - pools[i].drains());
                rate[pool(i)] = -pools[i].drains();
                lo[pool(i)] = 0;
                hi[pool(i)] = value[pool(i)];
            }
            return rest;
        }

        /** Serves the doses that eat, slot by slot, all or nothing; says which slot went short of which pool. */
        private boolean[][] eat(final long[] rest) {
            final boolean[][] shortOf = new boolean[slots.size()][pools.length];
            for (int k = 0; k < slots.size(); k++) {
                final Slot s = slots.get(k);
                for (int i = 0; s.on && i < s.amounts.length; i++) {
                    final DosePlan d = s.stage.doses()[i];
                    if (d.eats() == NONE) continue;
                    final long wants = Math.min(Math.max(0, sum(d, null)), stops(s, i) - s.amounts[i]);
                    final boolean fed = wants <= rest[d.eats()];
                    if (fed) {
                        rest[d.eats()] -= wants;
                        rate[pool(d.eats())] -= wants;
                    } else {
                        shortOf[k][d.eats()] = true;
                    }
                    s.rates[i] = fed ? wants : 0;
                }
            }
            return shortOf;
        }

        private void gain(final boolean[][] shortOf) {
            for (int k = 0; k < slots.size(); k++) {
                final Slot s = slots.get(k);
                for (int i = 0; s.on && i < s.amounts.length; i++) {
                    if (s.stage.doses()[i].eats() == NONE) s.rates[i] = sum(s.stage.doses()[i], shortOf[k]);
                    if (airs && s.stage.doses()[i].dose().airs().isPresent() && !s.stage.doses()[i].dose().stuck(s.amounts[i])) s.rates[i] = 0;
                }
            }
        }

        /** Its lines that hold; those for being short of a pool only once it is known who is. */
        private long sum(final DosePlan d, final boolean[] shortOf) {
            long sum = 0;
            for (final GainPlan g : d.gains()) {
                if ((g.shortOf() == NONE || shortOf != null && shortOf[g.shortOf()]) && holds(g.when())) sum += g.add();
            }
            return sum;
        }

        // ---- how long they hold ------------------------------------------------------------------------------------------

        private long nextEvent() {
            long next = Amount.NEVER;
            for (int i = 0; i < readings.length; i++) {
                if (base[i] != 0) next = Math.min(next, readings[i].only().turn(from.at() + gone));
            }
            for (final LevelPlan l : levels) {
                for (final AimPlan a : l.towards()) next = Math.min(next, change(a.when()));
            }
            for (int i = 0; i < pools.length; i++) {
                // the same doses are fed while the pool holds all they take in a tick
                final long takes = -rate[pool(i)];
                if (takes > pools[i].drains()) next = Math.min(next, value[pool(i)] / takes);
            }
            for (final Slot s : slots) {
                if (!s.on) continue;
                if (alone && s.process.process().away() != Amount.NEVER) next = Math.min(next, s.process.process().away() - from.alone() - gone);
                final boolean goes = s == watched || !s.stage.stage().goes().isEmpty();
                if (goes && s.due() != null) next = 1;
                for (int i = 0; i < s.amounts.length; i++) {
                    final DosePlan d = s.stage.doses()[i];
                    for (final GainPlan g : d.gains()) next = Math.min(next, change(g.when()));
                    if (goes) next = Math.min(next, edge(d.dose(), s.amounts[i], s.rates[i], stops(s, i)));
                    // whole bites, and then what is left of one
                    if (d.eats() != NONE && s.rates[i] > 0) next = Math.min(next, (stops(s, i) - s.amounts[i]) / s.rates[i]);
                }
            }
            return Math.max(1, next);
        }

        /** When the answer to one of these conditions may change. */
        private long change(final Watch[] when) {
            long next = Amount.NEVER;
            for (final Watch w : when) next = Math.min(next, w.in().turn(value[w.place()], w.place() < readings.length ? 0 : rate[w.place()], lo[w.place()], hi[w.place()]));
            return next;
        }

        /** When a dose crosses an end of its window. */
        private long edge(final Dose d, final long amount, final long by, final long stops) {
            final Span under = new Span(Long.MIN_VALUE, d.right().min() - 1);
            final Span over = new Span(d.right().max() == Long.MAX_VALUE ? Long.MAX_VALUE : d.right().max() + 1, Long.MAX_VALUE);
            return Math.min(under.turn(amount, by, 0, stops), over.turn(amount, by, 0, stops));
        }

        // ---- and then ----------------------------------------------------------------------------------------------------

        private void move(final long ticks) {
            for (int i = readings.length; i < value.length; i++) value[i] = Amount.moved(value[i], rate[i], ticks, lo[i], hi[i]);
            for (final Slot s : slots) {
                for (int i = 0; s.on && i < s.amounts.length; i++) s.amounts[i] = Amount.moved(s.amounts[i], s.rates[i], ticks, 0, stops(s, i));
            }
        }

        private void turn() {
            for (int k = 0; k < slots.size(); k++) {
                final Slot s = slots.get(k);
                while (s.on && s.due() != null) {
                    final String now = s.stage.stage().name();
                    final Fit fit = s.fit();
                    final String next = s.due();
                    s.enter(s.process.stages().get(next), s.doses(), false);
                    s.unknown = Map.of();
                    turns.add(new Turn(gone, k, s.was.process(), now, fit, next));
                }
            }
        }

        private State state() {
            final Map<String, Long> ofLevels = new HashMap<>(from.levels());
            for (int i = 0; i < levels.length; i++) ofLevels.put(levels[i].name(), value[level(i)]);
            final Map<String, Long> ofPools = new HashMap<>(from.pools());
            for (int i = 0; i < pools.length; i++) ofPools.put(poolNames[i], value[pool(i)]);
            return new State(from.clock(), from.at() + gone, from.looked(), alone ? from.alone() + gone : 0, from.seen(), ofLevels, ofPools, slots.stream().map(Slot::work).toList());
        }
    }
}
