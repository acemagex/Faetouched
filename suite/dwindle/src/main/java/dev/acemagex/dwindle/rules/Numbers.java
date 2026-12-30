package dev.acemagex.dwindle.rules;

import dev.acemagex.heddle.api.BodySize;
import java.util.Arrays;

/**
 * All numbers of taste at one moment, and what they make of a body of some size. Never changed in place. Every answer is 1, or the game's
 * own number, for a body of normal size or larger.
 */
public final class Numbers {

    public static final Numbers SHIPPED = new Numbers(Arrays.stream(Num.values()).mapToDouble(Num::shipped).toArray(), false);

    /** The game's own: a player's reach, the hop out of water and the gravity it is made for. */
    private static final double REACH = 4.5;
    private static final double REACH_CREATURES = 3;
    private static final double HOP = 0.3;
    private static final double GRAVITY = 0.08;
    /** How high the game's own hop lifts a normal body. */
    private static final double HOP_LIFTS = lift(HOP, GRAVITY);

    private final double[] of;
    private final boolean staysAfterDeath;

    private Numbers(final double[] of, final boolean staysAfterDeath) {
        this.of = of;
        this.staysAfterDeath = staysAfterDeath;
    }

    /** From values in the order of {@link Num}; one that isn't allowed is the shipped one. */
    public static Numbers of(final double[] values, final boolean staysAfterDeath) {
        final double[] kept = SHIPPED.of.clone();
        for (final Num n : Num.values()) if (n.ordinal() < values.length && n.allows(values[n.ordinal()])) kept[n.ordinal()] = values[n.ordinal()];
        return new Numbers(kept, staysAfterDeath);
    }

    public double get(final Num n) {
        return of[n.ordinal()];
    }

    /** Whether one who dies small wakes small. */
    public boolean staysAfterDeath() {
        return staysAfterDeath;
    }

    /** With another value, which must be allowed. */
    public Numbers with(final Num n, final double value) {
        if (!n.allows(value)) throw new IllegalArgumentException(n.key() + " can't be " + value);
        final double[] next = of.clone();
        next[n.ordinal()] = value;
        return new Numbers(next, staysAfterDeath);
    }

    public Numbers with(final boolean stays) {
        return new Numbers(of, stays);
    }

    public double[] values() {
        return of.clone();
    }

    // ---- what they make of a body ----------------------------------------------------------------------------------

    /** Below a sixteenth nothing becomes slower or shorter still: at 1/32 a stroll takes as long, and a hand reaches as far, as at 1/16. */
    private static double factor(final double atSixteenth, final double size) {
        return BodySize.factor(atSixteenth, size > 0 ? Math.max(size, BodySize.SIXTEENTH) : size);
    }

    /** The factor on walking, on a push, and on the slowest pace that counts as one. */
    public double walk(final double size) {
        return factor(get(Num.WALK), size);
    }

    public double pace(final double size, final boolean sprinting) {
        return sprinting ? factor(get(Num.SPRINT), size) : walk(size);
    }

    public double jump(final double size) {
        return factor(get(Num.JUMP), size);
    }

    public double gravity(final double size) {
        return factor(get(Num.GRAVITY), size);
    }

    /** What takes the place of {@link #gravity} on open wings: a glide is made of speed and gravity alone, so its speeds follow by the same factor. */
    public double glide(final double size) {
        return factor(get(Num.GLIDE), size);
    }

    public double fly(final double size) {
        return factor(get(Num.FLY), size);
    }

    public double climb(final double size) {
        return factor(get(Num.CLIMB), size);
    }

    /**
     * The speed a climber is given upward. Gravity takes its part of it in the same tick, and what is left follows {@link #climb}.
     *
     * @param own what the game gives a normal body
     * @param gravity what pulls at this body now
     */
    public double climbs(final double size, final double own, final double gravity) {
        return size > 0 && size < 1 ? (own - GRAVITY) * climb(size) + gravity : own;
    }

    /**
     * What the speed of dust is multiplied by. It falls by {@link #gravity} too, so it flies as many of their heights high as a full-size
     * player's does of theirs: a height is the speed's square over the gravity.
     */
    public double toss(final double size) {
        return size > 0 && size < 1 ? Math.sqrt(size * gravity(size)) : 1;
    }

    /** The game counts a step for each 1.7 blocks. This is how many more a small player takes on the same way. */
    public double strides(final double size, final boolean sprinting) {
        return factor(get(Num.TEMPO), size) / pace(size, sprinting);
    }

    public double loud(final double size) {
        return factor(get(Num.LOUD), size);
    }

    public double pitch(final double size) {
        return factor(get(Num.PITCH), size);
    }

    public double step(final double size) {
        return factor(get(Num.STEP), size);
    }

    public double swim(final double size) {
        return factor(get(Num.SWIM), size);
    }

    public double reach(final double size) {
        return factor(get(Num.REACH) / REACH, size);
    }

    public double reachCreatures(final double size) {
        return factor(get(Num.REACH_CREATURES) / REACH_CREATURES, size);
    }

    /** The share of a fall's harm: a straight line up to a normal body, since no power leads from nothing to 1. */
    public double falls(final double size) {
        if (!(size > 0 && size < 1)) return 1;
        final double falls = get(Num.FALLS);
        return falls + (1 - falls) * Math.max(0, size - BodySize.SIXTEENTH) / (1 - BodySize.SIXTEENTH);
    }

    /** How high the hop out of water lifts a body of this size, in blocks. */
    public double hopLifts(final double size) {
        return HOP_LIFTS * factor(get(Num.HOP) / HOP_LIFTS, size);
    }

    /** The push that lifts it so high, under the gravity that pulls at it now. */
    public double hop(final double size, final double gravity) {
        if (!(size > 0 && size < 1)) return HOP;
        final double wanted = hopLifts(size);
        double low = 0;
        double high = 1;
        for (int i = 0; i < 30; i++) {
            final double mid = (low + high) / 2;
            if (lift(mid, gravity) < wanted) low = mid;
            else high = mid;
        }
        return high;
    }

    /** How high a push carries, as the game moves a body: up by its speed, then the speed less gravity, less a fiftieth. */
    static double lift(final double push, final double gravity) {
        double height = 0;
        double speed = push;
        // without gravity the fiftieth alone would take for ever
        for (int i = 0; i < 400 && speed > 0; i++) {
            height += speed;
            speed = (speed - gravity) * 0.98;
        }
        return height;
    }

    /**
     * How close to the eye the game starts to draw: a share of the way to a wall or a ceiling that the body touches, as it is seen in the
     * picture's corner. Never more than the game's own.
     *
     * @param view how much is seen from top to bottom, in degrees
     * @param aspect the picture's width over its height
     */
    public double near(final double size, final double view, final double aspect, final double own) {
        if (!(size > 0 && size < 1)) return own;
        return Math.min(own, get(Num.NEAR) * TO_CEILING * size / corner(view, aspect));
    }

    /**
     * The same for a camera behind the body. It feels its way with eight feelers, and the picture's corners must not reach
     * farther than those: at a wide view they would, even for a full-size player.
     */
    public double behind(final double size, final double view, final double aspect, final double own) {
        if (!(size > 0 && size < 1)) return own;
        return size * Math.min(own, get(Num.NEAR) * FEELER / corner(view, aspect));
    }

    /** How much farther away the picture's corner is than its middle. */
    private static double corner(final double view, final double aspect) {
        final double t = Math.tan(Math.toRadians(view) / 2);
        return Math.sqrt(1 + t * t + t * aspect * t * aspect);
    }

    /** From a standing player's eyes to the top of the head: 1.8 less 1.62. The walls are farther, at 0.3. */
    private static final double TO_CEILING = 0.18;

    /** How far to each side the game's camera behind the player feels for blocks. */
    private static final double FEELER = 0.1;

    @Override
    public boolean equals(final Object o) {
        return o instanceof Numbers n && Arrays.equals(of, n.of) && staysAfterDeath == n.staysAfterDeath;
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(of) * 31 + Boolean.hashCode(staysAfterDeath);
    }

    @Override
    public String toString() {
        return "Numbers" + Arrays.toString(of) + (staysAfterDeath ? " after death too" : "");
    }
}
