package dev.acemagex.handandhearth.rules;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Random;

/** A station, its processes and what stands on it, all drawn at random: small numbers, so that a short run is full of events. */
final class Drawn {

    private static final String[] READINGS = {"sun", "rain", "below"};
    private static final String[] LEVELS = {"heat", "damp"};
    private static final String[] POOLS = {"leaves", "fuel"};
    private static final String[] DOSES = {"food", "time", "soot"};

    private final Random random;
    final Station station;
    final Map<String, Process<String>> processes = new LinkedHashMap<>();
    /** Whether nobody is there for the runs of this one. */
    final boolean alone;
    State state;

    Drawn(final long seed) {
        this.random = new Random(seed);
        final Map<String, Reading> readings = new HashMap<>();
        for (final String name : READINGS) {
            readings.put(name, new Reading(Reading.Only.values()[random.nextInt(3)], random.nextInt(3) == 0 ? OptionalLong.of(amount(9)) : OptionalLong.empty()));
        }
        final Map<String, Level> levels = new HashMap<>();
        for (final String name : LEVELS) {
            final List<Level.Aim> aims = new ArrayList<>();
            for (int i = random.nextInt(3); i >= 0; i--) {
                aims.add(new Level.Aim(amount(40) - amount(10), random.nextInt(3) == 0 ? Optional.of(pick(READINGS)) : Optional.empty(), when(false)));
            }
            levels.put(name, new Level(amount(40) - amount(10), rate(), rate(), aims));
        }
        final Map<String, Pool> pools = new HashMap<>();
        for (final String name : POOLS) pools.put(name, new Pool(400_000, random.nextInt(2) * random.nextInt(900)));
        this.station = new Station(readings, levels, pools);
        final boolean byItself = random.nextInt(4) == 0;
        for (final String id : new String[] {"test:one", "test:two", "test:three"}) processes.put(id, process(byItself && id.equals("test:three")));
        this.alone = random.nextInt(3) == 0;
        final Map<String, Long> stock = new HashMap<>();
        for (final String name : POOLS) stock.put(name, amount(400));
        final List<Optional<Work>> slots = new ArrayList<>();
        for (int k = random.nextInt(6); k >= 0; k--) slots.add(random.nextInt(8) == 0 ? Optional.empty() : Optional.of(work()));
        // two names no file here knows, as after a reload
        stock.put("forgotten", amount(9));
        this.state = new State("drawn", random.nextInt(60_000), random.nextInt(60_000), alone ? random.nextInt(400) : 0, readings(), Map.of("heat", amount(40), "lost", amount(9)), stock, slots);
    }

    /** Something somebody might do at it, or see change around it. */
    State disturbed(final Engine<String> engine, final State now) {
        final int slot = random.nextInt(now.slots().size());
        return switch (random.nextInt(5)) {
            case 0 -> now.seeing(readings());
            case 1 -> Hands.fill(now, "leaves", station.pools().get("leaves"), amount(200)).after();
            case 2 -> Hands.lift(engine, now, slot).after();
            case 3 -> now.slots().get(slot).isPresent() ? now : Hands.put(now, slot, "test:two", processes.get("test:two"));
            default -> Hands.add(engine, now, slot, pick(DOSES), amount(30) - amount(30));
        };
    }

    int upTo(final int most) {
        return random.nextInt(most + 1);
    }

    private Map<String, Long> readings() {
        final Map<String, Long> seen = new HashMap<>();
        for (final String name : READINGS) {
            if (random.nextInt(4) != 0) seen.put(name, amount(30));
        }
        return seen;
    }

    private Work work() {
        final String id = "test:" + pick(new String[] {"one", "two", "three", "gone"});
        final Process<String> p = processes.get(id);
        final String stage = p == null || random.nextInt(12) == 0 ? "forgotten" : p.stages().get(random.nextInt(p.stages().size())).name();
        final Map<String, Long> doses = new HashMap<>();
        for (final String name : DOSES) {
            if (random.nextInt(3) == 0) doses.put(name, amount(60));
        }
        if (random.nextInt(6) == 0) doses.put("mislaid", amount(60));
        return new Work(id, stage, doses);
    }

    private Process<String> process(final boolean byItself) {
        final int count = 2 + random.nextInt(3);
        final List<Stage<String>> stages = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            final List<Dose> doses = new ArrayList<>();
            for (final String name : DOSES) {
                if (random.nextInt(5) > 1) doses.add(dose(name, random.nextInt(9) < (name.equals("food") ? 6 : 2) ? Optional.of(pick(POOLS)) : Optional.empty()));
            }
            final Map<Fit, String> goes = new HashMap<>();
            for (final Fit fit : new Fit[] {Fit.RIGHT, Fit.TOO_MUCH}) {
                if (i + 1 < count && random.nextInt(4) != 0) goes.put(fit, "s" + (i + 1 + random.nextInt(count - i - 1)));
            }
            final Map<Fit, Lift<String>> lift = new HashMap<>();
            for (final Fit fit : Fit.values()) {
                switch (random.nextInt(4)) {
                    case 0 -> lift.put(fit, new Lift.Refused<>());
                    case 1 -> lift.put(fit, new Lift.Gives<>("thing", random.nextBoolean() ? Optional.of("s0") : Optional.empty()));
                    default -> { }
                }
            }
            stages.add(new Stage<>("s" + i, doses, goes, lift));
        }
        return new Process<>(switch (random.nextInt(3)) {
            case 0 -> 0;
            case 1 -> random.nextInt(900);
            default -> Amount.NEVER;
        }, random.nextBoolean(), byItself, stages);
    }

    private Dose dose(final String name, final Optional<String> eats) {
        final List<Gain> gains = new ArrayList<>();
        for (int i = random.nextInt(3); i >= 0; i--) {
            final long add = eats.isPresent() || random.nextInt(3) != 0 ? rate() : -rate();
            gains.add(new Gain(add, when(true), eats.isEmpty() && random.nextInt(3) == 0 ? Optional.of(pick(POOLS)) : Optional.empty()));
        }
        final long min = random.nextInt(2) == 0 ? 0 : amount(80);
        final long max = random.nextInt(3) == 0 ? Long.MAX_VALUE : min + amount(40);
        final long most = random.nextInt(3) == 0 ? Math.max(min, amount(120)) : Amount.MOST;
        return new Dose(name, gains, eats, new Span(min, max), most, random.nextInt(3) == 0);
    }

    private List<When> when(final boolean levels) {
        final List<When> out = new ArrayList<>();
        for (int i = random.nextInt(3); i > 0; i--) {
            final String of = pick(random.nextInt(3) == 0 ? POOLS : levels && random.nextBoolean() ? LEVELS : READINGS);
            final long from = amount(30);
            out.add(new When(of, switch (random.nextInt(5)) {
                case 0 -> Span.ANY;
                case 1 -> Span.NONE;
                case 2 -> new Span(from, Long.MAX_VALUE);
                case 3 -> new Span(Long.MIN_VALUE, from);
                default -> new Span(from, from + amount(8));
            }));
        }
        return out;
    }

    /** Up to so many, in thousandths; often a round number, so that edges are met exactly. */
    private long amount(final int most) {
        return random.nextBoolean() ? random.nextInt(most + 1) * Amount.ONE : random.nextInt((int) (most * Amount.ONE) + 1);
    }

    private long rate() {
        return switch (random.nextInt(8)) {
            case 0, 1 -> Amount.ONE;
            case 2 -> 0;
            case 3, 4 -> 1 + random.nextInt(50);
            default -> 1 + random.nextInt(3000);
        };
    }

    private String pick(final String[] of) {
        return of[random.nextInt(of.length)];
    }
}
