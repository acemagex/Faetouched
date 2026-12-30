package dev.acemagex.nock.rules;

import java.util.random.RandomGenerator;

/**
 * A bow being tillered, before it has a bowstring of its own: its limbs, the notch the stick's string was last hooked in, and
 * how often it was scraped. It holds everything that was done to it, so anyone may go on with it. No game class.
 *
 * <p>The string never stays in a notch deeper than the limbs bear.
 */
public record Bow(Limbs limbs, int notch, int strokes) {

    public Bow {
        if (notch < 0) throw new IllegalArgumentException("a notch is 0 or more, not " + notch);
        if (strokes < 0) throw new IllegalArgumentException("strokes are 0 or more, not " + strokes);
    }

    /** What a stroke of the knife did. */
    public enum Stroke {
        /** A shaving came off. */
        TAKEN,
        /** A shaving came off, and the limbs no longer bear the notch: the string slipped back. */
        SLIPPED,
        /** The wood is as thin there as it may be: nothing came off. */
        THIN
    }

    /** A stroke, and the bow after it. */
    public record Scraped(Bow bow, Stroke stroke) { }

    /** A bow as roughing out leaves it, nothing done to it yet. */
    public static Bow rough(final RandomGenerator random, final Figures f) {
        return new Bow(Limbs.rough(random, f), 0, 0);
    }

    /** A bow of better wood, its limbs {@link Limbs#evened closer to even} from the start. */
    public Bow evened(final double share) {
        return new Bow(limbs.evened(share), notch, strokes);
    }

    /** How deep the string holds it. */
    public double draw(final Figures f) {
        return f.at(notch);
    }

    public Scraped scraped(final int part, final Figures f) {
        final Limbs next = limbs.scraped(part, f);
        if (next == limbs) return new Scraped(this, Stroke.THIN);
        int bears = notch;
        while (bears > 0 && f.at(bears) > next.limit(f)) bears--;
        return new Scraped(new Bow(next, bears, strokes + 1), bears < notch ? Stroke.SLIPPED : Stroke.TAKEN);
    }

    /** The string hooked in another notch. */
    public Bow hooked(final int at) {
        return at == notch ? this : new Bow(limbs, at, strokes);
    }

    /** The string lifted off: how a bow is carried. */
    public Bow slack() {
        return hooked(0);
    }

    /** Whether the limbs bear a full draw: all that tillering asks for. */
    public boolean tillered(final Figures f) {
        return limbs.limit(f) >= 1;
    }

    /** How true it would shoot, from 0 to 1. */
    public double trueness(final Figures f) {
        return Math.max(0, 1 - limbs.unevenness() / f.strays());
    }
}
