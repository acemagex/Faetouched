package dev.acemagex.instinct.way;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * What a body says of itself to way-finding: its box at each pace, how it turns and steps, and the ways it has. Most of it has a
 * default, so the smallest that works is a width and a height with one pace. Lengths are in blocks, paces in blocks a tick.
 */
public final class Body {
    /** A pace: how fast, and how high its box is at it. */
    public record Pace(String name, double speed, double high) {
    }

    /**
     * How it swims.
     *
     * @param draft blocks of it that lie under the surface as it floats: where the water is less deep it wades
     * @param share how fast it swims, as a share of its pace
     * @param up    blocks a tick it rises in water, and {@code down}: sinks
     * @param under ticks it stays under the surface at the most; 0 for one that never goes under
     * @param out   blocks a bank may rise over the water for it to come out there
     */
    public record Swim(double draft, double share, double up, double down, double under, double out) {
        public Swim {
            if (draft <= 0 || share <= 0 || up <= 0 || down <= 0) throw new IllegalArgumentException("nobody swims so: " + draft + " " + share + " " + up + " " + down);
        }
    }

    public final String name;
    /** Its box's width: one for all poses, the widest. */
    public final double wide;
    /** Its length where that is more than its width: it turns the wider for it. */
    public final double length;
    /** From the slowest to the fastest. */
    public final List<Pace> paces;
    /** Degrees it turns in a tick. */
    public final double turn;
    /** What a turn costs it in the search, as a share of the ticks it would take to turn where it stands: so it takes the way with fewer of them. */
    public final double turns;
    /** What it takes in its stride, up and down. */
    public final double step;
    /** Ground on which it goes no faster than {@code steepPace}. */
    public final Line.Steep steep;
    public final double steepPace;
    /** Room its model fills to each side of its middle: a place without it costs a little more. 0 for none asked. */
    public final double side;
    public final List<Limb> limbs;
    public final List<Way> ways;
    /** It looks for leaps and other dear ways everywhere, and not only where the rest lead nowhere or far round. */
    public final boolean always;
    /** From 1, the best way there is, to 0, soon any that will do. */
    public final double precision;
    /** It goes through water deeper than it wades, along the bottom, and so many times as long as through shallow water that counts; 0 for one that keeps out of it. */
    public final double dives;
    /** How it swims; null for one that does not. */
    public final Swim swim;
    /** Water deeper than so many blocks has no bottom for it. */
    public static final int DEEP = 64;
    /** Places it looks at before it is content with the nearest that it came to. */
    public final int search;
    /** From 1, right after a goal that moves, to 0, which lets it go far before its way is another. */
    public final double eager;

    private Body(final Maker m) {
        name = m.name;
        wide = m.wide;
        length = Math.max(m.length, m.wide);
        final List<Pace> sorted = new ArrayList<>(m.paces);
        if (sorted.isEmpty()) throw new IllegalArgumentException(name + " has no pace");
        sorted.sort(Comparator.comparingDouble(Pace::speed));
        paces = List.copyOf(sorted);
        final double fastest = paces.get(paces.size() - 1).speed();
        if (paces.get(0).speed() <= 0) throw new IllegalArgumentException(name + " has a pace that goes nowhere");
        // thirty for a body under a block wide, less for one that is wider, longer or faster
        turn = m.turn > 0 ? m.turn : 30 / Math.pow(Math.max(1, length), 2) * Math.min(1, 0.2 / fastest);
        turns = m.turns;
        step = m.step;
        steep = m.steep;
        steepPace = m.steepPace;
        side = m.side;
        limbs = List.copyOf(m.limbs);
        always = m.always;
        precision = m.precision;
        search = m.search;
        dives = m.dives;
        swim = m.swim;
        if (swim != null && dives > 0) throw new IllegalArgumentException(name + " swims, and goes along the bottom");
        eager = m.eager;
        double high = 0;
        for (final Pace p : paces) high = Math.max(high, p.high());
        final List<Way> all = new ArrayList<>();
        all.add(new Ways.Walk());
        all.add(new Ways.Wade(m.wade < 0 ? high * WADES : m.wade, 0.5));
        if (swim != null) all.add(new Ways.Swim());
        if (m.drop > step || swim != null) all.add(new Ways.Drop(Math.max(m.drop, step))); // into water one lets itself down that never drops
        if (m.jump > step || dives > 0 || swim != null) all.add(new Ways.Jump(Math.max(m.jump, step))); // in the water one rises that does not jump
        all.addAll(m.ways);
        if (swim != null && swim.under() > 0) all.add(new Ways.Under()); // the last: whether the surface is cut short is known by then
        ways = List.copyOf(all);
    }

    /** How deep a body goes into water of itself, as a share of its height. */
    public static final double WADES = 0.55;

    public static Maker walker(final String name, final double wide) {
        return new Maker(name, wide);
    }

    /** Whether it goes down so many blocks at once of itself. */
    boolean drops(final double blocks) {
        if (blocks <= step) return true;
        for (final Way w : ways) if (w instanceof Ways.Drop d && Going.units(blocks) <= d.most) return true;
        return false;
    }

    /** Columns that its box covers in a row where it stands in the middle of them. */
    int cells() {
        return (int) Math.ceil(wide - 1e-6);
    }

    public static final class Maker {
        /** A placeholder: most ways over open country are found within so many places. */
        private static final int LEAST = 1000;

        private final String name;
        private final double wide;
        private double length;
        private final List<Pace> paces = new ArrayList<>();
        private double turn;
        private double turns = 0.25;
        private double step = 1;
        private double drop = 3;
        private double jump;
        private double wade = -1;
        private double dives;
        private Swim swim;
        private Line.Steep steep = Line.Steep.NEVER;
        private double steepPace = Double.MAX_VALUE;
        private double side;
        private final List<Limb> limbs = new ArrayList<>();
        private final List<Way> ways = new ArrayList<>();
        private boolean always;
        private double precision = 0.75;
        private int search = 20000;
        private double eager = 0.5;

        private Maker(final String name, final double wide) {
            if (wide <= 0) throw new IllegalArgumentException(name + " has no width");
            this.name = name;
            this.wide = wide;
        }

        public Maker pace(final String called, final double speed, final double high) {
            paces.add(new Pace(called, speed, high));
            return this;
        }

        public Maker length(final double blocks) {
            length = blocks;
            return this;
        }

        public Maker turn(final double degrees) {
            turn = degrees;
            return this;
        }

        /** What a turn costs it in the search, as a share of the ticks to turn where it stands. */
        public Maker turns(final double share) {
            turns = share;
            return this;
        }

        public Maker step(final double blocks) {
            step = blocks;
            return this;
        }

        /** How far it steps off an edge and falls; no more than its stride for never. */
        public Maker drop(final double blocks) {
            drop = blocks;
            return this;
        }

        /** How high it jumps up a ledge as it goes, as the game lets it; no more than its stride for never. */
        public Maker jump(final double blocks) {
            jump = blocks;
            return this;
        }

        /** How deep it goes into water; 0 for never. */
        public Maker wade(final double blocks) {
            wade = blocks;
            return this;
        }

        /** It goes through deeper water too, which counts so many times as long; 0 for never. */
        public Maker dives(final double times) {
            dives = times;
            return this;
        }

        /** It swims so; null for one that does not. */
        public Maker swim(final Swim how) {
            swim = how;
            return this;
        }

        public Maker steep(final Line.Steep ground, final double pace) {
            steep = ground;
            steepPace = pace;
            return this;
        }

        public Maker side(final double blocks) {
            side = blocks;
            return this;
        }

        public Maker limb(final double ahead, final double left, final double reach, final double up, final double down) {
            limbs.add(new Limb(ahead, left, reach, up, down));
            return this;
        }

        public Maker way(final Way way) {
            ways.add(way);
            return this;
        }

        public Maker always() {
            always = true;
            return this;
        }

        /** How good a way it asks for: from 1, the best there is, to 0, soon any that will do. */
        public Maker precision(final double share) {
            precision = Math.max(0, Math.min(1, share));
            return this;
        }

        /** How many places it looks at before it is content with the nearest that it came to. */
        public Maker search(final int places) {
            search = Math.max(1, places);
            return this;
        }

        /** How soon it goes after a goal that moves: from 1, at once, to 0, only when that is far off. */
        public Maker eager(final double share) {
            eager = Math.max(0, Math.min(1, share));
            return this;
        }

        /** It has so much of its precision, and looks at so much of its places, though not at fewer than {@link #LEAST} for that: what a server leaves it. */
        public Maker share(final double share) {
            precision(precision * share);
            return search((int) Math.max(Math.min(search, LEAST), search * share));
        }

        public Body done() {
            return new Body(this);
        }
    }
}
