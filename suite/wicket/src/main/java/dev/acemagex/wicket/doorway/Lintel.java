package dev.acemagex.wicket.doorway;

/**
 * Where the words over the door hang: over its frame for whoever stands far enough away to see that, and otherwise so low that all
 * of them are in view for somebody who looks straight ahead.
 */
public final class Lintel {

    /** How high the eyes of whoever stands before the door are. Their own would have the words hop with every leap. */
    private static final double EYES = 1.62;

    private Lintel() {
    }

    /**
     * How far the lowest line hangs over the top of the way through.
     *
     * @param ahead how far behind the door's plane the eye is, so less than 0 in the hall
     * @param half  from the middle of what the player sees to its upper edge, in degrees
     * @param high  how high the words are, all in all
     */
    public static double up(final Doorway door, final double ahead, final double half, final double high) {
        final double seen = EYES + Math.max(0, -ahead - Feel.BEFORE_DOOR) * Math.tan(Math.toRadians(Math.min(half, 80))) - door.high();
        return Math.clamp(seen - high - Feel.OVER_DOOR_TOP, Feel.OVER_DOOR, Feel.OVER_FRAME);
    }

    /** How much of the dark plate there is behind words that hang so far {@code up}: none over the frame, all of it before its gold. */
    public static double shade(final double up) {
        return Math.clamp((Feel.OVER_FRAME - up) / Feel.SHADE_COMES, 0, 1);
    }
}
