package dev.acemagex.wicket.doorway;

/**
 * How far the stars in the door have turned and fallen. Both go faster the nearer the world is, so they are summed up here, beat by
 * beat: a shader that took the time by a speed that changes would leap. Each sum begins anew where the picture is the same again.
 */
public final class Whirl {

    /** Seconds from one picture to the next: the game's own beat. */
    public static final double BEAT = 0.05;
    /** After so many radians every ring of stars, each at its own share of the speed, is back at its place. */
    public static final double ROUND = 40 * Math.PI;
    /** After so many rows each ring has the same stars again. The shader counts them round in 64. */
    public static final double ROWS = 1280;

    private double waits = BEAT, seconds, turned, fallen;

    /**
     * One picture of the game later.
     *
     * @param level how far the world is
     * @param open  how far its door has opened
     * @return whether the stars have moved, and are to be painted anew
     */
    public boolean step(final double level, final double open, final double dt) {
        // after a hitch they go on from where they were
        waits += Math.clamp(dt, 0, 2 * BEAT);
        if (waits < BEAT) return false;
        for (; waits >= BEAT; waits -= BEAT) {
            seconds += BEAT;
            turned = (turned + BEAT * turning(level, open)) % ROUND;
            fallen = (fallen + BEAT * falling(level)) % ROWS;
        }
        return true;
    }

    /** Radians a second. */
    static double turning(final double level, final double open) {
        return 0.10 + 1.4 * level * level + 5.5 * open * open;
    }

    /** Rows a second. */
    static double falling(final double level) {
        return 0.07 + 0.85 * level;
    }

    public double seconds() {
        return seconds;
    }

    public double turned() {
        return turned;
    }

    public double fallen() {
        return fallen;
    }
}
