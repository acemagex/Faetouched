package dev.acemagex.instinct.core.tune;

import dev.acemagex.instinct.core.json.Json;
import java.util.List;

/**
 * One number of a creature's files, as somebody turns it (suite/instinct/docs/tuning.md).
 *
 * @param file which file it stands in, by the name its loader gave
 * @param place its keys in there from the outside in, a list's entries as [n] from 1
 * @param value what the file says
 * @param unit in words, or empty
 * @param topic what it is about: a state's name, or one of {@link Dials}'s own
 * @param least where a slider for it begins, and with {@code most} where it ends: a value typed in may lie beyond
 * @param uses where the tree asks for it: doors by their place, and settings of facts, tasks and states
 * @param ring how it lies on the ground, if it is a distance: one of the rings below, or empty
 * @param against the facts that a condition holds it against, by name
 */
public record Dial(String file, List<String> place, String name, double value, String unit, String topic, String says, double least, double most, double step, List<String> uses, String ring, List<String> against) {
    /** Round the creature; round it, where it doesn't look; round its home. */
    public static final String ROUND = "round";
    public static final String BEHIND = "behind";
    public static final String HOME = "home";

    /** One number of one file. */
    public record Key(String file, List<String> place) {
        /** As a log says it: leshy.tree.json numbers.reach.value. */
        @Override
        public String toString() {
            return file.substring(file.lastIndexOf('/') + 1) + " " + Json.place(place);
        }
    }

    public Key key() {
        return new Key(file, place);
    }

    Dial with(final String ring, final List<String> against) {
        return new Dial(file, place, name, value, unit, topic, says, least, most, step, uses, ring, List.copyOf(against));
    }

    /** Whether it is the number that its tree calls so. */
    public boolean named(final String n) {
        return place.size() == 3 && place.get(0).equals("numbers") && place.get(1).equals(n);
    }

    /** The value where a slider stands at that share of its way, from 0 to 1: whole steps. */
    public double at(final double share) {
        final double v = least + Math.max(0, Math.min(1, share)) * (most - least);
        return Math.max(least, Math.min(most, tidy(Math.round(v / step) * step)));
    }

    /** Where a slider stands for a value, from 0 to 1. */
    public double share(final double of) {
        return most <= least ? 0 : Math.max(0, Math.min(1, (of - least) / (most - least)));
    }

    /** Without the crumbs that adding tenths leaves: 3.6, not 3.6000000000000001. */
    static double tidy(final double v) {
        return Math.round(v * 1e9) / 1e9;
    }

    /** A dial with ends and steps that go by its value and its unit. */
    static Dial of(final String file, final List<String> place, final String name, final double value, final String unit, final String topic, final String says, final List<String> uses) {
        final double size = Math.abs(value);
        final boolean share = unit.equals("share") && size <= 1;
        final boolean ticks = unit.equals("ticks");
        final double most = share && size >= 0.05 ? 1 : unit.equals("degrees") ? Math.max(180, size) : nice(Math.max(3 * size, ticks ? 20 : share ? 0.05 : size == 0 ? 10 : 0));
        double step = 1;
        while (step * 100 > most) step /= 10;
        while (step * 1000 <= most) step *= 10;
        if (step * 500 <= most) step *= 5;
        if (ticks || unit.isEmpty() && size > 0 && size == Math.rint(size)) step = Math.max(1, step);
        return new Dial(file, List.copyOf(place), name, value, unit, topic, says, value < 0 ? -most : 0, most, tidy(step), List.copyOf(uses), "", List.of());
    }

    /** The next round number from there up. */
    private static double nice(final double v) {
        final double ten = Math.pow(10, Math.floor(Math.log10(v)));
        for (final double n : new double[] {1, 1.5, 2, 2.5, 3, 4, 5, 6, 8}) if (n * ten >= v * (1 - 1e-9)) return tidy(n * ten);
        return tidy(10 * ten);
    }
}
