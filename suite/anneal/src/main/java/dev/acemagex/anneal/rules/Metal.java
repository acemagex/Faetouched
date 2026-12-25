package dev.acemagex.anneal.rules;

import java.util.List;
import java.util.Objects;

/**
 * How one metal behaves: how it cools in air, and the bands of colour it shows, coldest first. A band says itself whether the
 * metal can be worked in it and whether it burns there, so what a player reads is always what happens. Pure; no game.
 *
 * @param air   the temperature it cools to
 * @param slow  how slowly it cools: the ticks in which it loses about two thirds of its heat
 * @param blend  the degrees on each side of a band's edge over which one colour turns into the next, for the drawing only
 * @param temper the colours a hardened piece of it runs through
 * @param best   the Forging a smith can bring it to
 */
public record Metal(double air, double slow, double blend, List<Band> bands, Temper temper, Best best) {

    /**
     * One band of colour.
     *
     * @param from   the temperature it starts at; the first band also holds everything below it
     * @param colour what the piece is tinted with, as 0xRRGGBB
     * @param glow   how much light of its own the piece is drawn with, 0 to 1
     * @param works  whether a blow shapes the metal here; elsewhere it leaves a crack
     * @param burns  whether the metal burns here
     * @param hardens whether a quench from here hardens it; from a duller band it stays soft, from a brighter one it cracks
     */
    public record Band(String name, double from, int colour, double glow, boolean works, boolean burns, boolean hardens) {
        public Band {
            Objects.requireNonNull(name, "name");
        }
    }

    /**
     * One temper colour: thin, on the cold metal, and nothing to do with its glow.
     *
     * @param from the heat of the edge from which it shows
     */
    public record Tint(String name, double from, int colour) {
        public Tint {
            Objects.requireNonNull(name, "name");
        }
    }

    /**
     * The temper colours, palest first.
     *
     * @param gone the heat of the edge from which the hardness is gone; infinite for a metal that is never hardened
     */
    public record Temper(List<Tint> colours, double gone) {
        /** A metal no quench hardens. */
        public static final Temper NONE = new Temper(List.of(), Double.POSITIVE_INFINITY);

        public Temper {
            colours = List.copyOf(colours);
        }

        /** The degrees before a colour over which the one below turns into it, for the drawing only. */
        private static final double TURNS = 8;

        /** The place in {@link #colours} of what an edge heated so far shows; -1 before the first. */
        public int index(final double peak) {
            int i = -1;
            while (i + 1 < colours.size() && peak >= colours.get(i + 1).from()) i++;
            return i;
        }

        /** What metal heated so far is tinted with, {@code plain} before the first colour. */
        public int colour(final double peak, final int plain) {
            final int i = index(peak);
            final int is = i < 0 ? plain : colours.get(i).colour();
            if (i + 1 == colours.size()) return is;
            final Tint next = colours.get(i + 1);
            return mix(is, next.colour(), Math.clamp(1 - (next.from() - peak) / TURNS, 0, 1));
        }
    }

    /**
     * The best Forging it can be brought to, 0 to 1, by a smith without a fault. Metal that no bloomery made has no Purity, and
     * is as good as the dirtiest one did.
     *
     * @param poor with no Purity at all
     * @param pure with a Purity of 100
     */
    public record Best(double poor, double pure) {
        /** A metal that holds no smith back. */
        public static final Best ANY = new Best(1, 1);

        /** The purest gives {@link #pure} itself. The sum can miss it by a little, and a score over 1 is refused, and with it the finished work. */
        public double at(final int purity) {
            return purity == 100 ? pure : poor + (pure - poor) * purity / 100;
        }
    }

    public Metal {
        bands = List.copyOf(bands);
        if (bands.isEmpty()) throw new IllegalArgumentException("a metal needs a band");
    }

    /** The place in {@link #bands} of the band a temperature lies in. */
    public int index(final double degrees) {
        int i = 0;
        while (i + 1 < bands.size() && degrees >= bands.get(i + 1).from()) i++;
        return i;
    }

    public Band band(final double degrees) {
        return bands.get(index(degrees));
    }

    /** Whether it has no colour of heat: it is in the air's own band or a colder one. */
    public boolean cold(final double degrees) {
        return index(degrees) <= index(air);
    }

    /** Whether a blow cracks it here because it is too hot, not too cold: a colder band works. */
    public boolean tooHot(final double degrees) {
        final int i = index(degrees);
        return !bands.get(i).works() && bands.subList(0, i).stream().anyMatch(Band::works);
    }

    /** The temperature from which it burns; infinite for a metal that never does. */
    public double burnsFrom() {
        for (final Band b : bands) if (b.burns()) return b.from();
        return Double.POSITIVE_INFINITY;
    }

    /** Whether a quench can harden it at all. */
    public boolean hardens() {
        return bands.stream().anyMatch(Band::hardens);
    }

    /** The temperature from which a quench hardens it; infinite for a metal none does. */
    public double hardensFrom() {
        for (final Band b : bands) if (b.hardens()) return b.from();
        return Double.POSITIVE_INFINITY;
    }

    /** The temperature from which a quench cracks it: the first band above those that harden. */
    public double hardensTo() {
        boolean below = false;
        for (final Band b : bands) {
            if (below && !b.hardens()) return b.from();
            below |= b.hardens();
        }
        return Double.POSITIVE_INFINITY;
    }

    public Course cooling(final double degrees) {
        return new Course.Cooling(degrees, air, slow);
    }

    /** The tint at a temperature: the band's own, running into its neighbour's near an edge. */
    public int colour(final double degrees) {
        final int i = index(degrees);
        final double up = edge(degrees, i + 1);
        if (up > 0) return mix(bands.get(i).colour(), bands.get(i + 1).colour(), up);
        final double down = edge(degrees, i);
        if (i > 0 && down < 1) return mix(bands.get(i - 1).colour(), bands.get(i).colour(), down);
        return bands.get(i).colour();
    }

    /** The glow at a temperature, blended as the tint is. */
    public double glow(final double degrees) {
        final int i = index(degrees);
        final double up = edge(degrees, i + 1);
        if (up > 0) return bands.get(i).glow() + (bands.get(i + 1).glow() - bands.get(i).glow()) * up;
        final double down = edge(degrees, i);
        if (i > 0 && down < 1) return bands.get(i - 1).glow() + (bands.get(i).glow() - bands.get(i - 1).glow()) * down;
        return bands.get(i).glow();
    }

    /**
     * How far a glowing thing goes over to white by itself, 0 to 1. A colour is laid over a picture by multiplying, so white leaves
     * the picture as it is, and dark ore at white heat looks cold. Only a colour that is near white counts, and only where it glows.
     */
    public double whiteness(final double degrees) {
        final int c = colour(degrees);
        final double least = Math.min(c >> 16 & 0xFF, Math.min(c >> 8 & 0xFF, c & 0xFF)) / 255.0;
        return glow(degrees) * least * least;
    }

    /** How far across band {@code i}'s lower edge a temperature is: 0 below the blend, one half on the edge, 1 above it. */
    private double edge(final double degrees, final int i) {
        if (i <= 0 || i >= bands.size()) return i <= 0 ? 1 : 0;
        final double from = bands.get(i).from();
        if (blend <= 0) return degrees >= from ? 1 : 0;
        return Math.clamp((degrees - from + blend) / (2 * blend), 0, 1);
    }

    /** Two colours mixed: all {@code a} at a share of 0, all {@code b} at 1. */
    public static int mix(final int a, final int b, final double share) {
        int out = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            final int x = a >> shift & 0xFF;
            final int y = b >> shift & 0xFF;
            out |= (int) Math.round(x + (y - x) * share) << shift;
        }
        return out;
    }
}
