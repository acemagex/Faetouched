package dev.acemagex.nock.rules;

/**
 * What a finished bow does to a shot, beside the game's own bow. A heavy bow sends the arrow faster and takes longer to draw;
 * a true one strays less. Settled when the bow is finished and never changed by shooting. No game class.
 *
 * @param weight the force at a full draw ({@link Limbs#weight})
 * @param trueness how alike the limbs bend, from 0 to 1 ({@link Bow#trueness})
 */
public record Shot(double weight, double trueness) {

    /** The weights and the truenesses between which a bow's shot changes: about the worst and the best that tillering leaves. Placeholders. */
    private static final double LIGHT = 0.5;
    private static final double HEAVY = 1.15;
    static final double CROOKED = 0.4;
    static final double TRUE = 0.9;
    /** The game's own bow takes this long to a full draw. */
    private static final int GAMES_DRAW = 20;

    public Shot {
        if (!(weight > 0 && weight <= 100)) throw new IllegalArgumentException("a bow's weight is above 0 and at most 100, not " + weight);
        if (!(trueness >= 0 && trueness <= 1)) throw new IllegalArgumentException("a bow's trueness is from 0 to 1, not " + trueness);
    }

    public static Shot of(final Bow bow, final Figures f) {
        return new Shot(bow.limbs().weight(), bow.trueness(f));
    }

    /** The same bow after it was bent too far. */
    public Shot strained(final double by) {
        return by == 0 ? this : new Shot(weight, Math.max(0, trueness - by));
    }

    /** The arrow's speed as a share of the game's own: from 0.8 to 1.1. */
    public double speed() {
        return between(0.8, 1.1, share(weight, LIGHT, HEAVY));
    }

    /** Ticks to a full draw: from 16 to 26. */
    public int drawTicks() {
        return (int) Math.round(between(16, 26, share(weight, LIGHT, HEAVY)));
    }

    /** How far the arrow strays as a share of the game's own: from double, for a crooked bow, to a quarter. */
    public double spread() {
        return between(2, 0.25, share(trueness, CROOKED, TRUE));
    }

    /** The ticks the game's own bow would have been drawn for, to be as far drawn as this one is after so many. */
    public int asTheGamesOwn(final int ticks) {
        return (int) Math.min(Integer.MAX_VALUE, (long) ticks * GAMES_DRAW / drawTicks());
    }

    /** How far back the hand is that draws it, after so many ticks: from 0 to 1, and slowly at first, as the game's own bow is held. */
    public double back(final double ticks) {
        final double drawn = Math.max(0, ticks) / drawTicks();
        return Math.min(1, (drawn * drawn + drawn * 2) / 3);
    }

    private static double share(final double value, final double least, final double most) {
        return Math.clamp((value - least) / (most - least), 0, 1);
    }

    private static double between(final double from, final double to, final double share) {
        return from + (to - from) * share;
    }
}
