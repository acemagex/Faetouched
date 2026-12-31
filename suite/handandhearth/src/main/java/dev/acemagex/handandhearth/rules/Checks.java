package dev.acemagex.handandhearth.rules;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** What is wrong with a station or a process that reads well: the engine is only made of what passes here. Each answer is the first fault, and where it is. */
public final class Checks {

    private Checks() {
    }

    /** @param byDay whether its clock is the one that knows day from night */
    public static Optional<String> station(final Station s, final boolean byDay) {
        final Set<String> names = new HashSet<>();
        for (final Set<String> kind : List.of(s.readings().keySet(), s.levels().keySet(), s.pools().keySet())) {
            for (final String name : sorted(kind)) {
                if (!names.add(name)) return Optional.of("\"" + name + "\" names two things: a reading, a level and a pool each need a name of their own");
            }
        }
        for (final String name : sorted(s.readings().keySet())) {
            if (s.readings().get(name).only() != Reading.Only.ALWAYS && !byDay) return Optional.of("readings: " + name + ": only: the clock \"game\" knows no day or night");
        }
        for (final String name : sorted(s.levels().keySet())) {
            final Optional<String> why = level(s, s.levels().get(name));
            if (why.isPresent()) return why.map(w -> "levels: " + name + ": " + w);
        }
        return Optional.empty();
    }

    private static Optional<String> level(final Station s, final Level l) {
        if (l.rises() == 0 && l.falls() == 0) return Optional.of("it neither rises nor falls");
        for (int i = 0; i < l.towards().size(); i++) {
            final Level.Aim aim = l.towards().get(i);
            final String at = "towards: [" + i + "] ";
            if (i > 0 && l.towards().get(i - 1).when().isEmpty()) return Optional.of(at + "is never reached: the line before it always holds");
            if (aim.reading().isPresent() && !s.readings().containsKey(aim.reading().get())) return Optional.of(at + "to: there is no reading \"" + aim.reading().get() + "\"");
            for (final When w : aim.when()) {
                // two levels that went by each other could turn about every tick
                if (s.levels().containsKey(w.of())) return Optional.of(at + "when: \"" + w.of() + "\" is a level, and a level goes by readings and pools only");
                if (!s.readings().containsKey(w.of()) && !s.pools().containsKey(w.of())) return Optional.of(at + "when: there is no reading or pool \"" + w.of() + "\"");
            }
        }
        return Optional.empty();
    }

    /** What is wrong with a process wherever it runs. */
    public static <R> Optional<String> process(final Process<R> p) {
        final List<String> names = p.stages().stream().map(Stage::name).toList();
        for (int i = 0; i < names.size(); i++) {
            final Stage<R> stage = p.stages().get(i);
            Optional<String> why = names.indexOf(stage.name()) < i ? Optional.of("there are two stages of this name") : doses(stage);
            if (why.isEmpty()) why = ways(p, stage, names, i);
            if (why.isPresent()) return why.map(w -> "stage " + stage.name() + ": " + w);
        }
        return Optional.empty();
    }

    private static Optional<String> doses(final Stage<?> stage) {
        final Set<String> names = new HashSet<>();
        final Set<String> eaten = new HashSet<>();
        for (final Dose d : stage.doses()) d.eats().ifPresent(eaten::add);
        for (final Dose d : stage.doses()) {
            final String at = "dose " + d.name() + ": ";
            if (!names.add(d.name())) return Optional.of(at + "there are two doses of this name");
            if (d.right().max() < 0) return Optional.of(at + "right: a dose is never less than 0");
            if (d.right().min() > d.most()) return Optional.of(at + "right: it stops at its most before it is right");
            for (final Gain g : d.gains()) {
                if (d.eats().isPresent() && g.add() < 0) return Optional.of(at + "gains: a dose that eats cannot give back");
                if (d.eats().isPresent() && g.shortOf().isPresent()) return Optional.of(at + "gains: a dose that eats cannot gain by going short");
                if (d.airs().isPresent() && d.eats().isPresent()) return Optional.of(at + "gives_off: a dose that eats from a pool gives nothing off");
                if (d.airs().isPresent() && g.add() < 0) return Optional.of(at + "gains: what is given off is not taken back");
                if (g.shortOf().isPresent() && !eaten.contains(g.shortOf().get())) return Optional.of(at + "gains: no dose of this stage eats \"" + g.shortOf().get() + "\", so it is never short of it");
            }
        }
        return Optional.empty();
    }

    private static <R> Optional<String> ways(final Process<R> p, final Stage<R> stage, final List<String> names, final int place) {
        if (p.byItself() && stage.falls().isPresent()) return Optional.of("falls: what starts by itself was never laid down, so nothing is left of it");
        final boolean gives = stage.lift().values().stream().anyMatch(l -> l instanceof Lift.Gives<R>);
        if (stage.drops() && !gives) return Optional.of("drops: lifting gives no finished thing in this stage, so nothing would ever fall out");
        if (!stage.machines() && !gives) return Optional.of("machines: lifting gives no finished thing in this stage, so no machine takes anything as it is");
        final boolean little = stage.doses().stream().anyMatch(d -> d.right().min() > 0);
        final boolean much = stage.doses().stream().anyMatch(d -> d.right().max() < d.most());
        // what it brings along may be too much at first, and lose it
        final boolean comes = little || stage.doses().stream().anyMatch(d -> d.carries() && d.right().max() < d.most());
        for (final Fit fit : Fit.values()) {
            final String to = stage.goes().get(fit);
            if (to != null) {
                final String at = "goes: " + word(fit) + ": ";
                if (fit == Fit.TOO_LITTLE) return Optional.of(at + "every stage starts with too little, so it would never stay");
                if (names.indexOf(to) <= place) return Optional.of(at + (names.contains(to) ? "\"" + to + "\" is not a later stage: only a hand sends work back" : "there is no stage \"" + to + "\""));
                if (fit == Fit.RIGHT && !comes) return Optional.of(at + "it is right from the start: no dose has a min above 0, and none that carries has a max");
                if (fit == Fit.TOO_MUCH && !much) return Optional.of(at + "no dose can go over its window");
            }
            final Lift<R> lift = stage.lift().get(fit);
            if (lift == null) continue;
            final String at = "lift: " + word(fit) + ": ";
            if (fit == Fit.TOO_LITTLE && !little) return Optional.of(at + "no dose can be under its window");
            if (fit == Fit.TOO_MUCH && !much) return Optional.of(at + "no dose can go over its window");
            if (p.byItself() && lift instanceof Lift.Piece<R>) return Optional.of(at + "what starts by itself cannot be laid down again, so it gives no piece");
            if (lift instanceof Lift.Gives<R> g && g.then().isPresent() && !names.contains(g.then().get())) return Optional.of(at + "then: there is no stage \"" + g.then().get() + "\"");
        }
        return Optional.empty();
    }

    private static String word(final Fit fit) {
        return fit.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** What is wrong with a process at one of its stations. */
    public static Optional<String> at(final Process<?> p, final Station s) {
        for (final Stage<?> stage : p.stages()) {
            for (final Dose d : stage.doses()) {
                final String at = "stage " + stage.name() + ": dose " + d.name() + ": ";
                if (d.eats().isPresent() && !s.pools().containsKey(d.eats().get())) return Optional.of(at + "eats: it has no pool \"" + d.eats().get() + "\"");
                for (final Gain g : d.gains()) {
                    for (final When w : g.when()) {
                        if (!s.readings().containsKey(w.of()) && !s.levels().containsKey(w.of()) && !s.pools().containsKey(w.of())) {
                            return Optional.of(at + "gains: when: it has no reading, level or pool \"" + w.of() + "\"");
                        }
                    }
                }
            }
        }
        return Optional.empty();
    }

    /**
     * What a file may mean but seldom does: a stock that goes by the day. Asleep the day races, so a night's worth is gone in
     * seconds, and whoever filled it had no chance to fill it again.
     */
    public static List<String> remarks(final Station s, final Map<String, ? extends Process<?>> processes) {
        final List<String> out = new ArrayList<>();
        for (final String name : sorted(s.pools().keySet())) {
            if (s.pools().get(name).drains() > 0) out.add("its pool \"" + name + "\" drains by the day clock: a night asleep empties it in seconds");
        }
        for (final String id : sorted(processes.keySet())) {
            if (processes.get(id).stages().stream().flatMap(stage -> stage.doses().stream()).flatMap(d -> d.gains().stream()).anyMatch(g -> g.shortOf().isPresent())) {
                out.add("its process " + id + " goes short by the day clock: a night asleep can starve it in seconds");
            }
        }
        return out;
    }

    /**
     * What is given off and spoils its own work before anybody could let it out: a station lets it out once a look, and only what has gathered.
     *
     * @param byDay whether the station's clock is the day
     */
    public static List<String> stifles(final Process<?> p, final boolean byDay) {
        final List<String> out = new ArrayList<>();
        for (final Stage<?> stage : p.stages()) {
            for (final Dose d : stage.doses()) {
                if (d.airs().isEmpty() || d.right().max() >= d.most()) continue;
                final long most = d.gains().stream().mapToLong(g -> Math.max(0, g.add())).sum() * 2 * Engine.LOOK;
                final String at = "stage " + stage.name() + ": dose " + d.name() + ": ";
                if (byDay) out.add(at + "what it gives off gathers by the day clock: a night asleep is too much of it at once");
                else if (most > d.right().max()) out.add(at + "in " + 2 * Engine.LOOK + " ticks more of what it gives off can gather than its window holds, so it may be too much though it can get out");
            }
        }
        return out;
    }

    private static List<String> sorted(final Set<String> names) {
        return names.stream().sorted().toList();
    }
}
