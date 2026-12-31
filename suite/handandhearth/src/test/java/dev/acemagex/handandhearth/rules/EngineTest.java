package dev.acemagex.handandhearth.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.LongAdder;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** The engine gives what the six steps give, however the time is cut. The stations, their files and what is done to them are drawn at random. */
class EngineTest {

    private static final int DRAWN = 4000;
    private static final int TICKS = 1500;

    // The slow twin takes 20 to 80 seconds on one core of GitHub's, once more than the two minutes every test has. No drawn
    // station knows another, so they are shared out among the cores.
    @Timeout(value = 5, unit = TimeUnit.MINUTES)
    @Test
    void jumpingEqualsStepping() {
        final LongAdder turns = new LongAdder();
        final LongAdder looks = new LongAdder();
        IntStream.range(0, DRAWN).parallel().forEach(seed -> {
            final Drawn d = new Drawn(seed);
            final Engine<String> engine = new Engine<>(d.station, d.processes);
            final SlowTwin twin = new SlowTwin(d.station, d.processes);
            State now = d.state;
            for (int act = 0; act < 2; act++) {
                final int ticks = d.upTo(TICKS);
                final Ran fast = engine.run(now, ticks, d.alone);
                final Ran slow = twin.run(now, ticks, d.alone);
                assertEquals(slow.state(), fast.state(), "seed " + seed + ", act " + act + ", " + ticks + " ticks");
                assertEquals(slow.turns(), fast.turns(), "seed " + seed + ", act " + act + ", " + ticks + " ticks");
                turns.add(fast.turns().size());
                looks.add(fast.looks());
                now = d.disturbed(engine, fast.state());
            }
        });
        // else the drawn stations show nothing, or the engine does not jump
        assertTrue(turns.sum() > DRAWN / 2, "only " + turns + " turns in all");
        assertTrue(looks.sum() < DRAWN * (long) TICKS / 4, looks + " looks in all");
    }

    @Test
    void cutAnywhereItComesToTheSame() {
        for (int seed = 0; seed < DRAWN; seed++) {
            final Drawn d = new Drawn(seed);
            final Engine<String> engine = new Engine<>(d.station, d.processes);
            State whole = d.state;
            State cut = d.state;
            for (int act = 0; act < 4; act++) {
                final int ticks = 1 + d.upTo(TICKS);
                final Ran one = engine.run(whole, ticks, d.alone);
                final List<Turn> turns = new ArrayList<>();
                for (int gone = 0; gone < ticks;) {
                    final int next = Math.min(ticks - gone, d.upTo(d.upTo(3) == 0 ? 3 : 400));
                    final Ran part = engine.run(cut, next, d.alone);
                    for (final Turn t : part.turns()) turns.add(new Turn(gone + t.after(), t.slot(), t.process(), t.from(), t.fit(), t.to()));
                    cut = part.state();
                    gone += next;
                }
                assertEquals(one.state(), cut, "seed " + seed + ", act " + act);
                assertEquals(one.turns(), turns, "seed " + seed + ", act " + act);
                whole = d.disturbed(engine, one.state());
                cut = whole;
            }
        }
    }

    @Test
    void theFirstTurnIsKnownAhead() {
        int found = 0;
        for (int seed = 0; seed < DRAWN; seed++) {
            final Drawn d = new Drawn(seed);
            final Engine<String> engine = new Engine<>(d.station, d.processes);
            final List<Turn> turns = engine.run(d.state, TICKS, false).turns();
            final OptionalLong first = engine.firstTurn(d.state, TICKS);
            assertEquals(turns.isEmpty() ? OptionalLong.empty() : OptionalLong.of(turns.getFirst().after()), first, "seed " + seed);
            if (first.isPresent()) found++;
        }
        assertTrue(found > DRAWN / 5, "only " + found);
    }

    /** Whether a stage goes anywhere or not, a slot's next change is the one that stepping finds. */
    @Test
    void theNextChangeOfASlotIsKnownAhead() {
        int found = 0;
        for (int seed = 0; seed < DRAWN / 10; seed++) {
            final Drawn d = new Drawn(seed);
            final Engine<String> engine = new Engine<>(d.station, d.processes);
            for (int k = 0; k < d.state.slots().size(); k++) {
                // what starts by itself has started then
                final State from = engine.run(d.state, 1, false).state();
                final Optional<Engine.Next> next = engine.next(from, k, TICKS / 5, Integer.MAX_VALUE);
                assertEquals(stepped(engine, from, k), next, "seed " + seed + ", slot " + k);
                if (next.isEmpty()) continue;
                found++;
                assertEquals(Optional.empty(), engine.next(from, k, next.get().after() - 1, Integer.MAX_VALUE), "seed " + seed + ", slot " + k);
            }
        }
        assertTrue(found > DRAWN / 20, "only " + found);
    }

    private static Optional<Engine.Next> stepped(final Engine<String> engine, final State from, final int slot) {
        final Optional<Engine.Next> was = stands(engine, from, slot, 0);
        State s = from;
        for (int t = 1; t <= TICKS / 5 && was.isPresent(); t++) {
            s = engine.run(s, 1, false).state();
            final Engine.Next now = stands(engine, s, slot, t).orElseThrow();
            if (!now.stage().equals(was.get().stage()) || now.fit() != was.get().fit()) return Optional.of(now);
        }
        return Optional.empty();
    }

    private static Optional<Engine.Next> stands(final Engine<String> engine, final State s, final int slot, final long after) {
        return s.slots().get(slot).flatMap(w -> engine.stage(w).map(stage -> new Engine.Next(after, w.stage(), stage.fit(w))));
    }

    /** It looks no further than it is told to. */
    @Test
    void theNextChangeIsNotSoughtForEver() {
        final Process<String> grows = new Process<>(Amount.NEVER, true, false, List.of(new Stage<>("on", List.of(new Dose("t", List.of(new Gain(1000, List.of(new When("sun", Span.ANY)), Optional.empty())),
                Optional.empty(), new Span(100 * Reading.LIGHT * Amount.ONE, Long.MAX_VALUE), Amount.MOST, false)), Map.of(), Map.of())));
        final Engine<String> engine = new Engine<>(new Station(Map.of("sun", new Reading(Reading.Only.DAY, OptionalLong.empty())), Map.of(), Map.of()), Map.of("test:p", grows));
        final State s = Hands.put(State.empty(new Set("day", 0), 0, 1).seeing(Map.of("sun", Amount.ONE)), 0, "test:p", grows);
        assertEquals(Fit.RIGHT, engine.next(s, 0, Engine.LONGEST, 1000).orElseThrow().fit());
        assertEquals(Optional.empty(), engine.next(s, 0, Engine.LONGEST, 20));
    }

    /** Where something lies that is no work, nothing begins; in an empty slot beside it, it does. */
    @Test
    void nothingBeginsUnderAThing() {
        final Process<String> itself = new Process<>(Amount.NEVER, true, true, List.of(new Stage<>("on", List.of(), Map.of(), Map.of())));
        final Engine<String> engine = new Engine<>(new Station(Map.of(), Map.of(), Map.of()), Map.of("test:p", itself));
        final State ran = engine.run(State.empty(new Set("game", 0), 0, 3), new Set("game", 5), 5, k -> k == 1).state();
        assertEquals(List.of(true, false, true), ran.slots().stream().map(Optional::isPresent).toList());
    }

    /** Work of a file that is gone is kept under a thing, and where nothing begins by itself; elsewhere it would keep its slot for ever. */
    @Test
    void whatNoFileKnowsMakesRoomForWhatBegins() {
        final Work gone = new Work("test:gone", "on", Map.of("t", 5L));
        final State s = Hands.put(Hands.put(State.empty(new Set("game", 0), 0, 2), 0, gone), 1, gone);
        final Stage<String> on = new Stage<>("on", List.of(), Map.of(), Map.of());
        for (final boolean byItself : new boolean[] {true, false}) {
            final Engine<String> engine = new Engine<>(new Station(Map.of(), Map.of(), Map.of()), Map.of("test:p", new Process<>(Amount.NEVER, true, byItself, List.of(on))));
            final State ran = engine.run(s, new Set("game", 5), 5, k -> k == 1).state();
            assertEquals(List.of(byItself ? "test:p" : "test:gone", "test:gone"), ran.slots().stream().map(w -> w.orElseThrow().process()).toList());
        }
    }

    /** What lies there under work of a file that is gone goes nowhere, whatever begins beside it. */
    @Test
    void whatNoFileKnowsHasNoNextChange() {
        final Dose t = new Dose("t", List.of(new Gain(Amount.ONE, List.of(), Optional.empty())), Optional.empty(), new Span(10 * Amount.ONE, Long.MAX_VALUE), Amount.MOST, false);
        final Engine<String> engine = new Engine<>(new Station(Map.of(), Map.of(), Map.of()), Map.of("test:p", new Process<>(Amount.NEVER, true, true, List.of(new Stage<>("on", List.of(t), Map.of(), Map.of())))));
        final State s = Hands.put(State.empty(new Set("game", 0), 0, 1), 0, new Work("test:gone", "on", Map.of()));
        assertEquals(Optional.empty(), engine.next(s, 0, Engine.LONGEST, 100));
    }

    /** What gets out does not count towards the next change, for as long as it gets out; and what is stuck does. */
    @Test
    void aGasThatGetsOutSpoilsNothing() {
        final Dose time = new Dose("t", List.of(new Gain(Amount.ONE, List.of(), Optional.empty())), Optional.empty(), new Span(1000 * Amount.ONE, Long.MAX_VALUE), Amount.MOST, false);
        final Dose gas = new Dose("g", List.of(new Gain(Amount.ONE, List.of(), Optional.empty())), Optional.empty(), new Span(0, 400 * Amount.ONE), Amount.MOST, false, Optional.of("a:gas"));
        final Engine<String> engine = new Engine<>(new Station(Map.of(), Map.of(), Map.of()),
                Map.of("test:p", new Process<>(Amount.NEVER, true, false, List.of(new Stage<>("on", List.of(time, gas), Map.of(Fit.TOO_MUCH, "off"), Map.of()), new Stage<>("off", List.of(), Map.of(), Map.of())))));
        final State fresh = State.empty(new Set("game", 0), 0, 1);
        final State open = Hands.put(fresh, 0, new Work("test:p", "on", Map.of("g", 200 * Amount.ONE)));
        assertEquals(Optional.of(new Engine.Next(1000, "on", Fit.RIGHT)), engine.next(open, 0, Engine.LONGEST, 100));
        final State shut = Hands.put(fresh, 0, new Work("test:p", "on", Map.of("g", 200 * Amount.ONE + 1)));
        assertEquals(Optional.of(new Engine.Next(200, "off", Fit.RIGHT)), engine.next(shut, 0, Engine.LONGEST, 100));
        assertEquals("off", engine.run(open, 201, false).state().slots().getFirst().orElseThrow().stage(), "what nobody lets out gathers");
    }

    @Test
    void noTimeChangesNothing() {
        for (int seed = 0; seed < 100; seed++) {
            final Drawn d = new Drawn(seed);
            final Engine<String> engine = new Engine<>(d.station, d.processes);
            final State now = engine.run(d.state, 7, d.alone).state();
            assertEquals(now, engine.run(now, 0, d.alone).state());
        }
    }

    /** What the time away costs goes by what happens in it, not by how long it is. */
    @Test
    void yearsAwayCostLittle() {
        final Dose age = new Dose("age", List.of(new Gain(1, List.of(new When("sun", Span.ANY)), Optional.empty())), Optional.empty(), new Span(Amount.MOST, Long.MAX_VALUE), Amount.MOST, false);
        final Dose food = new Dose("food", List.of(new Gain(3, List.of(), Optional.empty())), Optional.of("leaves"), new Span(Amount.MOST, Long.MAX_VALUE), Amount.MOST, false);
        final Dose hunger = new Dose("hunger", List.of(new Gain(1, List.of(), Optional.of("leaves"))), Optional.empty(), new Span(0, Amount.MOST - 1), Amount.MOST, false);
        final Process<String> p = new Process<>(Amount.NEVER, true, false, List.of(new Stage<>("on", List.of(age, food, hunger), Map.of(Fit.RIGHT, "off"), Map.of()), new Stage<>("off", List.of(), Map.of(), Map.of())));
        final Station station = new Station(Map.of("sun", new Reading(Reading.Only.DAY, OptionalLong.empty())), Map.of(), Map.of("leaves", new Pool(Amount.MOST, 0)));
        final Engine<String> engine = new Engine<>(station, Map.of("test:p", p));
        State s = State.empty(new Set("day", 0), 0, 16).seeing(Map.of("sun", Amount.ONE));
        for (int k = 0; k < 16; k++) s = Hands.put(s, k, "test:p", p);
        s = Hands.fill(s, "leaves", station.pools().get("leaves"), 1_234_567_891L).after();

        final Ran ran = engine.run(s, Engine.LONGEST, true);
        // two a day for the sun, and a few as the leaves run out
        assertTrue(ran.looks() <= 2 * 1000 + 40, ran.looks() + " looks");
        assertEquals(1000 * Reading.LIGHT, ran.state().slots().getFirst().orElseThrow().dose("age"));
        assertEquals(1_234_567_891L - ran.state().slots().stream().mapToLong(w -> w.orElseThrow().dose("food")).sum(), ran.state().pools().get("leaves"));

        // and a clock set as far ahead as it goes takes no longer than that
        assertEquals(ran.looks(), engine.run(s, new Set("day", Long.MAX_VALUE), Long.MAX_VALUE).looks());
    }

    /** The clock says how long it was; one that was set back says no time at all, and the station goes on from there. */
    @Test
    void aClockSetBackTakesNoTime() {
        final Process<String> p = new Process<>(Amount.NEVER, false, false, List.of(new Stage<>("on", List.of(
                new Dose("time", List.of(new Gain(Amount.ONE, List.of(), Optional.empty())), Optional.empty(), Span.ALL, Amount.MOST, false)), Map.of(), Map.of())));
        final Engine<String> engine = new Engine<>(new Station(Map.of(), Map.of(), Map.of()), Map.of("test:p", p));
        State s = Hands.put(State.empty(new Set("day", 5000), 0, 1), 0, "test:p", p);
        s = engine.run(s, new Set("day", 5300), 10).state();
        assertEquals(300 * Amount.ONE, s.slots().getFirst().orElseThrow().dose("time"));
        s = engine.run(s, new Set("day", 100), 20).state();
        assertEquals(300 * Amount.ONE, s.slots().getFirst().orElseThrow().dose("time"));
        assertEquals(100, s.at());
        s = engine.run(s, new Set("day", 140), 30).state();
        assertEquals(340 * Amount.ONE, s.slots().getFirst().orElseThrow().dose("time"));
        // nor does a file that names another clock
        s = engine.run(s, new Set("game", 9_000), 40).state();
        assertEquals(340 * Amount.ONE, s.slots().getFirst().orElseThrow().dose("time"));
        assertEquals("game", s.clock());
        s = engine.run(s, new Set("game", 9_001), 41).state();
        assertEquals(341 * Amount.ONE, s.slots().getFirst().orElseThrow().dose("time"));
    }

    /** Nobody was there if the game went on for more than two looks; what was used up of the time alone is given back by a look in time. */
    @Test
    void aloneIsToldFromTheLastLook() {
        final Process<String> p = new Process<>(1000, false, false, List.of(new Stage<>("on", List.of(
                new Dose("time", List.of(new Gain(Amount.ONE, List.of(), Optional.empty())), Optional.empty(), Span.ALL, Amount.MOST, false)), Map.of(), Map.of())));
        final Engine<String> engine = new Engine<>(new Station(Map.of(), Map.of(), Map.of()), Map.of("test:p", p));
        State s = Hands.put(State.empty(new Set("game", 0), 0, 1), 0, "test:p", p);
        s = at(engine, s, 200);
        assertEquals(0, s.alone());
        s = at(engine, s, 401);
        assertEquals(201, s.alone());
        s = at(engine, s, 5_000);
        assertEquals(4_800, s.alone());
        assertEquals((200 + 1000) * Amount.ONE, s.slots().getFirst().orElseThrow().dose("time"));
        s = at(engine, s, 5_100);
        assertEquals(0, s.alone());
        s = at(engine, s, 5_900);
        assertEquals((200 + 1000 + 100 + 800) * Amount.ONE, s.slots().getFirst().orElseThrow().dose("time"));
    }

    /** Whoever lays work down is there: it has all its time alone before it, whatever was used up over the empty station. */
    @Test
    void anActAtItIsSomebodyThere() {
        final Process<String> p = counting(1000);
        final Engine<String> engine = new Engine<>(new Station(Map.of(), Map.of(), Map.of("leaves", new Pool(100, 0))), Map.of("test:p", p));
        final State empty = at(engine, State.empty(new Set("game", 0), 0, 1), 5_000);
        assertEquals(5_000, empty.alone());
        assertEquals(0, Hands.fill(empty, "leaves", new Pool(100, 0), 5).after().alone());
        final State laid = Hands.put(empty, 0, "test:p", p);
        assertEquals(0, laid.alone());
        assertEquals(1000 * Amount.ONE, at(engine, laid, 9_000).slots().getFirst().orElseThrow().dose("time"));
    }

    /** A client was sent the station once: it goes on as the server's does, which looks at it all the while. */
    @Test
    void aClientIsThereItself() {
        final Process<String> p = counting(0);
        final Engine<String> engine = new Engine<>(new Station(Map.of(), Map.of(), Map.of()), Map.of("test:p", p));
        final State sent = Hands.put(State.empty(new Set("game", 0), 0, 1), 0, "test:p", p);
        State looked = sent;
        for (long tick = Engine.LOOK; tick <= 5_000; tick += Engine.LOOK) looked = at(engine, looked, tick);
        final State ahead = engine.ahead(sent, new Set("game", 5_000)).state();
        assertEquals(5_000 * Amount.ONE, ahead.slots().getFirst().orElseThrow().dose("time"));
        assertEquals(looked.slots(), ahead.slots());
        assertEquals(looked.at(), ahead.at());
        // its clock is put back now and then, and it starts from what it was sent each time
        assertEquals(4_995 * Amount.ONE, engine.ahead(sent, new Set("game", 4_995)).state().slots().getFirst().orElseThrow().dose("time"));
        assertEquals(sent.looked(), ahead.looked());
    }

    /** Nobody waits for ever to hear when a thing turns: what lies beyond the longest look is not found. */
    @Test
    void theFirstTurnIsLookedForNoLongerThanTheLongestLook() {
        for (final long late : new long[] {0, 1}) {
            final Dose slow = new Dose("time", List.of(new Gain(Amount.ONE, List.of(), Optional.empty())), Optional.empty(), new Span((Engine.LONGEST + late) * Amount.ONE, Amount.MOST), Amount.MOST, false);
            final Process<String> p = new Process<>(Amount.NEVER, false, false, List.of(new Stage<>("on", List.of(slow), Map.of(Fit.RIGHT, "done"), Map.of()), new Stage<>("done", List.of(), Map.of(), Map.of())));
            final Engine<String> engine = new Engine<>(new Station(Map.of(), Map.of(), Map.of()), Map.of("test:p", p));
            final State s = Hands.put(State.empty(new Set("game", 0), 0, 1), 0, "test:p", p);
            assertEquals(late == 0 ? OptionalLong.of(Engine.LONGEST) : OptionalLong.empty(), engine.firstTurn(s, Long.MAX_VALUE));
        }
    }

    /** Two that eat in one slot do so in the file's order; short of one pool is not short of the other. */
    @Test
    void theFirstInTheFileEatsFirst() {
        final List<Dose> doses = List.of(eats("a"), eats("b"), hungry("dry", "leaves"), hungry("cold", "fuel"));
        final Process<String> p = new Process<>(Amount.NEVER, false, false, List.of(new Stage<>("on", doses, Map.of(), Map.of())));
        final Pool pool = new Pool(100, 0);
        final Engine<String> engine = new Engine<>(new Station(Map.of(), Map.of(), Map.of("leaves", pool, "fuel", pool)), Map.of("test:p", p));
        final State s = Hands.fill(Hands.put(State.empty(new Set("game", 0), 0, 1), 0, "test:p", p), "leaves", pool, 5).after();
        assertEquals(Map.of("a", 4L, "b", 0L, "dry", 1L, "cold", 0L), engine.run(s, 1, false).state().slots().getFirst().orElseThrow().doses());
    }

    private static Dose eats(final String name) {
        return new Dose(name, List.of(new Gain(4, List.of(), Optional.empty())), Optional.of("leaves"), Span.ALL, Amount.MOST, false);
    }

    private static Dose hungry(final String name, final String pool) {
        return new Dose(name, List.of(new Gain(1, List.of(), Optional.of(pool))), Optional.empty(), Span.ALL, Amount.MOST, false);
    }

    private static Process<String> counting(final long away) {
        return new Process<>(away, false, false, List.of(new Stage<>("on", List.of(
                new Dose("time", List.of(new Gain(Amount.ONE, List.of(), Optional.empty())), Optional.empty(), Span.ALL, Amount.MOST, false)), Map.of(), Map.of())));
    }

    private static State at(final Engine<String> engine, final State s, final long tick) {
        return engine.run(s, new Set("game", tick), tick).state();
    }

    private record Set(String name, long now) implements Clock {
        @Override
        public long since(final long then) {
            return Math.max(0, now - then);
        }
    }
}
