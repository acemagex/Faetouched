package dev.acemagex.wicket.doorway;

/**
 * The gold about the picture of the world that the door leads to. It goes with the light in the doorway and takes everything
 * from it: while that light rises, this outline fills as high, from the middle of its lower edge up both sides, and a gleam runs
 * round it. Once the light thins and the world is seen in the door, the outline is whole and glows calmly. With the land that the
 * player came out of it fades.
 */
public final class Gilt {

    /** So soft is the end of what is filled, as a share of the way up. */
    private static final double END = 0.12;
    /** The gleam's front, as a share of the way round. */
    private static final double FRONT = 0.03;

    private double seconds, level, there, calm;

    public void step(final Opening light, final double seconds) {
        this.seconds += seconds;
        level = light.level();
        there = light.there();
        calm = light.isLeft() ? 1 : 1 - light.veil();
    }

    /** How much of it is seen at all, 0 to 1. The rest is the plain outline, if there is one. */
    public double there() {
        return there;
    }

    /** How far the gleam and the filling have given way to the calm glow, 0 to 1. */
    public double calm() {
        return calm;
    }

    /** How bright it is, 0 to 1, so far round: from the middle of its lower edge to the right, up and on, 0 to 1. */
    public double bright(final double round) {
        final double up = 1 - Math.abs(1 - 2 * round), filled = Bloom.smooth((level * (1 + END) - up) / END);
        // 0 at the gleam's head, and more the longer ago it came by
        final double behind = turn(seconds / Feel.GLEAM - round);
        final double gleam = Math.max(Math.exp(-behind * 3 / Feel.TAIL), Bloom.smooth((behind - 1 + FRONT) / FRONT));
        final double lies = Feel.WAITING + (Feel.FILLED - Feel.WAITING) * filled, moving = lies + (1 - lies) * gleam;
        final double glowing = Feel.CALM + Feel.SWELL * Math.sin(2 * Math.PI * seconds / Feel.BREATH);
        return moving + (glowing - moving) * calm;
    }

    /** Where that is on a square that reaches from -1 to 1: to the right. */
    public static double x(final double round) {
        final double s = 8 * turn(round), k = 2 - Math.abs(s % 4 - 2);
        return Math.min(1, k) * (s < 4 ? 1 : -1);
    }

    /** And how far up. */
    public static double up(final double round) {
        return -x(round + 0.25);
    }

    private static double turn(final double x) {
        return x - Math.floor(x);
    }
}
