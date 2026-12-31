package dev.acemagex.wicket.doorway;

/**
 * Every number by which the orbs and their wheels feel and look, to be tuned by hand. Times are in seconds, lengths in metres,
 * angles in degrees, and a wheel's speed in worlds a second.
 */
public final class Feel {

    // ---------------------------------------------------------------- how the wheel moves

    /** How much further the wheel turns than the hand that holds it. 1: a world stays under the crosshair exactly. */
    public static final double GRIP = 1.25;
    /** The last so many seconds of the hand decide how fast the wheel flies when it is let go. Longer is calmer, shorter is livelier. */
    public static final double HAND = 0.05;
    /** No flick is faster. */
    public static final double FASTEST = 45;
    /** How strongly a free wheel is braked: after 1 / so many seconds about a third of its speed is left. */
    public static final double DAMPING = 1.9;
    /** Below this speed a free wheel goes to the nearest world. */
    public static final double SLOW = 1.1;
    /** How quickly it settles there, and how quickly it turns to a world that was clicked: about 5 / so many seconds. */
    public static final double SNAP = 9, TURN = 11;
    /** The wheel has at least so many places. With fewer worlds the rest are empty, and no world is seen twice. */
    public static final int PLACES = 7;

    // ---------------------------------------------------------------- how things come and go

    /** An orb shrinks away in this time, and then its wheel grows in that. Closing is the same way back. */
    public static final double ORB_GOES = 0.16, WHEEL_COMES = 0.34;
    /** How quickly something turns green and grows under the crosshair: nearly all of it in three times this. */
    public static final double HOVER = 0.06;
    /** How much it grows then. */
    public static final double GROWS = 0.14;

    // ---------------------------------------------------------------- where things are

    /** From the middle of the door to the middle of an orb, along the wall; over the floor; and out from the wall. */
    public static final double ASIDE = 2.75, OVER_FLOOR = 1.6, FROM_WALL = 0.55;
    /** So far each wheel is turned towards the middle of the room. */
    public static final double INWARD = 30;
    public static final double ORB = 0.27;
    /** So close to its middle an eye sees nothing of it, and from so far on all of it: it hangs where people walk. */
    public static final double INSIDE = 0.4, BEFORE = 0.9;
    /** The middle of an orb's name, over the orb's middle. */
    public static final double ORB_NAME = 0.5;
    /** From the wheel's axis to a thumbnail, from one thumbnail to the next, and the side of one. */
    public static final double RADIUS = 0.98, STEP = 30, SIDE = 0.47;
    /** The one in the centre is so much larger. */
    public static final double CENTRED = 0.18;
    /** Up to this angle a thumbnail is seen in full, and from that one on not at all. */
    public static final double FULL = 40, GONE = 82;
    /** The arrows over and under the wheel's axis, and how far they stand out from it. */
    public static final double ARROW_UP = 1.17, ARROW_OUT = 0.45, ARROW = 0.1;
    /** Plus and minus: beside the axis on the side away from the door, over and under it, and out from it. */
    public static final double BUTTON_ASIDE = 0.52, BUTTON_UP = 0.15, BUTTON_OUT = 0.9, BUTTON = 0.095;
    /** The lowest line of the words over the wheel. They are as wide as this at most. */
    public static final double WORDS_UP = 1.36, WORDS_WIDE = 2.1;
    /** How far a world's words go up or down while its place goes by one, and how close to the centre it must be for them. */
    public static final double WORDS_GO = 0.3, WORDS_NEAR = 0.5;
    /** So high they are at most, but for the longest. Whoever looks at the wheel from so close that this is out of view has them lower. */
    public static final double WORDS_HIGH = 0.4;
    /** There their lowest line is so far over the axis, just over the one in the centre, and so far out from it, before every thumbnail. */
    public static final double LOW_UP = 0.3, LOW_OUT = 1.03;
    /** How large they are there, and how far up they reach at most, both by half of the height that is in view. So they look the same from any place. */
    public static final double LOW_SIZE = 0.6, LOW_TOP = 0.94;
    /** They go up again only so much farther away than they came down, and either way takes them this time. */
    public static final double LOW_BACK = 0.25, LOW_COMES = 0.25;

    private Feel() {
    }
}
