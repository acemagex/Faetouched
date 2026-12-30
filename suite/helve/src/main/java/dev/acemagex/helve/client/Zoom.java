package dev.acemagex.helve.client;

/** How many times nearer the player sees things; 1 is the usual view. Numbers only. */
final class Zoom {

    /** Seconds in which about two thirds of the way are gone. */
    private static final double EASE = 0.08;
    private static final double SAME = 0.001;

    private double now = 1;

    boolean on() {
        return now > 1 + SAME / 10;
    }

    double now() {
        return now;
    }

    /** Goes on towards that strength. Each part of a second brings it nearer by the same share, so every strength takes the same time. */
    void go(final double target, final double seconds, final boolean eased) {
        if (eased) now = Math.exp(Math.log(now) + (Math.log(target) - Math.log(now)) * (1 - Math.exp(-seconds / EASE)));
        if (!eased || Math.abs(now - target) < SAME) now = target;
    }

    /** The field of view, in degrees, in which everything is so many times larger. */
    double fov(final double usual) {
        return on() ? fov(usual, now) : usual;
    }

    static double fov(final double usual, final double strength) {
        return Math.toDegrees(2 * Math.atan(Math.tan(Math.toRadians(usual) / 2) / strength));
    }

    /** The mouse setting with which the crosshair crosses what is seen as fast as before: the game turns by (0.6 s + 0.2)³ for a setting of s. */
    double sensitivity(final double usual) {
        return on() ? (Math.cbrt(1 / now) * (usual * 0.6 + 0.2) - 0.2) / 0.6 : usual;
    }
}
