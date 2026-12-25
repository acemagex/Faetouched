package dev.acemagex.nock.rules;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * The wood of a bow's two limbs: eight parts, four a limb from the grip out, first the limb at the right of a bowyer before the stick. Each has a stiffness, 1 for
 * wood that is right where it stands (a limb thins towards its tip, and that is already taken out). Wood only ever comes off.
 *
 * <p>One string pulls both limbs, so the same force bends every part, and each part bends by its share: a stiff one little, a
 * weak one much. No game class.
 */
public record Limbs(List<Double> stiffness) {

    public static final int A_LIMB = 4;
    public static final int PARTS = 2 * A_LIMB;

    public Limbs {
        stiffness = List.copyOf(stiffness);
        if (stiffness.size() != PARTS) throw new IllegalArgumentException("a bow has " + PARTS + " parts, not " + stiffness.size());
        for (final double s : stiffness) if (!(s > 0 && s <= 100)) throw new IllegalArgumentException("a part's stiffness is above 0 and at most 100, not " + s);
    }

    /** Limbs as an axe leaves them: some parts near right, the rest too stiff, by the figures; which ones is the wood's own. */
    public static Limbs rough(final RandomGenerator random, final Figures f) {
        final List<Integer> order = new ArrayList<>();
        for (int i = 0; i < PARTS; i++) order.add(i);
        for (int i = PARTS - 1; i > 0; i--) Collections.swap(order, i, random.nextInt(i + 1));
        final Double[] out = new Double[PARTS];
        for (int k = 0; k < PARTS; k++) {
            final boolean stiff = k < f.stiffPlaces();
            out[order.get(k)] = stiff ? f.stiffLeast() + (f.stiffMost() - f.stiffLeast()) * random.nextDouble() : 1 + f.uneven() * random.nextDouble();
        }
        return new Limbs(List.of(out));
    }

    /** Limbs that bend alike everywhere and ask for this much force at a full draw. */
    public static Limbs even(final double weight) {
        return new Limbs(Collections.nCopies(PARTS, weight));
    }

    /** The same wood grown closer to even: every part goes this share of the way to the limbs' mean stiffness, from 0, none of it, to 1, all of it. */
    public Limbs evened(final double share) {
        if (!(share >= 0 && share <= 1)) throw new IllegalArgumentException("limbs are evened by 0 to 1, not " + share);
        double sum = 0;
        for (final double s : stiffness) sum += s;
        final double mean = sum / PARTS;
        return new Limbs(stiffness.stream().map(s -> s + (mean - s) * share).toList());
    }

    /** How freely a part bends. */
    private double gives(final int part) {
        return 1 / stiffness.get(part);
    }

    private double mean() {
        double sum = 0;
        for (int i = 0; i < PARTS; i++) sum += gives(i);
        return sum / PARTS;
    }

    /** How much a part bends beside the bow's mean: 1 where it bends as it should, below 1 where it stays flat, above where it kinks. */
    public double bend(final int part) {
        return gives(part) / mean();
    }

    /** The force the whole bow asks for at a full draw: 1 for limbs that are right everywhere. */
    public double weight() {
        return 1 / mean();
    }

    /** The bow with one stroke off a part; the same bow where the wood is as thin as it may be. */
    public Limbs scraped(final int part, final Figures f) {
        final double next = stiffness.get(part) - f.scrape();
        if (next < f.thinnest()) return this;
        final List<Double> out = new ArrayList<>(stiffness);
        out.set(part, next);
        return new Limbs(out);
    }

    /** How uneven the bend is as the wood feels it: 1 for even limbs. A kink counts in full, a flat place by less, since it only drives the others harder. */
    public double strain(final Figures f) {
        double worst = 0;
        for (int i = 0; i < PARTS; i++) {
            final double off = Math.log(bend(i));
            worst = Math.max(worst, off > 0 ? off : -off * f.flatCounts());
        }
        return Math.exp(worst);
    }

    /** How deep these limbs can be drawn before they crack: 1 is a full draw, and more is a bow with something to spare. */
    public double limit(final Figures f) {
        return f.holds() / Math.pow(strain(f), f.gathers());
    }

    /** How far the limbs are from bending alike: 0 when even, the root of the mean square of each part's share off the mean. */
    public double unevenness() {
        double sum = 0;
        for (int i = 0; i < PARTS; i++) {
            final double off = Math.log(bend(i));
            sum += off * off;
        }
        return Math.sqrt(sum / PARTS);
    }
}
