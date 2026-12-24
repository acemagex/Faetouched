package dev.acemagex.anneal.rules;

import java.util.List;
import java.util.Objects;

/**
 * How one metal behaves: how it cools in air, and the bands of colour it shows, coldest first. A band says itself whether the
 * metal can be worked in it and whether it burns there, so what a player reads is always what happens. Pure; no game.
 *
 * @param air   the temperature it cools to
 * @param slow  how slowly it cools: the ticks in which it loses about two thirds of its heat
 * @param blend the degrees on each side of a band's edge over which one colour turns into the next, for the drawing only
 */
public record Metal(double air, double slow, double blend, List<Band> bands) {

    /**
     * One band of colour.
     *
     * @param from   the temperature it starts at; the first band also holds everything below it
     * @param colour what the piece is tinted with, as 0xRRGGBB
     * @param glow   how much light of its own the piece is drawn with, 0 to 1
     * @param works  whether a blow shapes the metal here; elsewhere it leaves a crack
     * @param burns  whether the metal burns here
     */
    public record Band(String name, double from, int colour, double glow, boolean works, boolean burns) {
        public Band {
            Objects.requireNonNull(name, "name");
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

    /** How far across band {@code i}'s lower edge a temperature is: 0 below the blend, one half on the edge, 1 above it. */
    private double edge(final double degrees, final int i) {
        if (i <= 0 || i >= bands.size()) return i <= 0 ? 1 : 0;
        final double from = bands.get(i).from();
        if (blend <= 0) return degrees >= from ? 1 : 0;
        return Math.clamp((degrees - from + blend) / (2 * blend), 0, 1);
    }

    private static int mix(final int a, final int b, final double share) {
        int out = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            final int x = a >> shift & 0xFF;
            final int y = b >> shift & 0xFF;
            out |= (int) Math.round(x + (y - x) * share) << shift;
        }
        return out;
    }
}
