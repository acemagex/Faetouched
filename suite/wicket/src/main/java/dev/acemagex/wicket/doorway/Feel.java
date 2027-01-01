package dev.acemagex.wicket.doorway;

/**
 * Every number by which the orbs and their wheels feel and look, to be tuned by hand. Times are in seconds, lengths in metres,
 * angles in degrees, and a wheel's speed in worlds a second.
 */
public final class Feel {

    // ---------------------------------------------------------------- how the wheel moves

    /**
     * What the hand holds stays under the crosshair up to this slant of the rim to the look. Nearer to the end of the wheel the
     * rim turns away from the eye, and the least movement would send it round: from here on it goes on as fast as it goes here.
     */
    public static final double STEEP = 60;
    /** So far beside the wheel the look may go before the wheel slips out of the hand. */
    public static final double FOLLOWS = 25;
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
    /** So far each orb's name is turned towards the middle of the room. */
    public static final double INWARD = 30;
    /** A wheel faces whoever opens it, but turns no further than this away from the wall's own way, or its words would reach into the stones. */
    public static final double FACES = 48;
    public static final double ORB = 0.27;
    /** An orb is drawn so much larger than it is, and over this outer share of that it fades into nothing. So it looks as large as it is and has no edge. */
    public static final double AROUND = 1.2, SOFT = 0.4;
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
    /** On the other side of it stands the way to the world played last. Once that world is so many places from the centre, all of it is there. */
    public static final double LAST_FAR = 0.8;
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

    /**
     * The words over the door: from the top of the way through up to their lowest line, at least, which is
     * in view from where one arrives, and at most, where they hang over the frame; how large one point of the letters is, in the name and under it;
     * what is free between two of them, and between the name and the upper edge of what is in view.
     */
    public static final double OVER_DOOR = 0.06, OVER_FRAME = 1.08, OVER_DOOR_NAME = 0.022, OVER_DOOR_WORDS = 0.014, OVER_DOOR_FREE = 0.03, OVER_DOOR_TOP = 0.12;
    /**
     * Lower than over the frame the words hang before its gold, and have a dark plate behind them: how dark it is, how far down they
     * are once it is as dark as that, and how far it stands out.
     */
    public static final double SHADE = 0.66, SHADE_COMES = 0.3, SHADE_OUT = 0.05;
    /** The bar under the name: from its middle to its end, how high it is, and how wide its edge. */
    public static final double BAR = 1.3, BAR_HIGH = 0.075, BAR_EDGE = 0.015;
    /** So far they hang before the door, out of its stones. */
    public static final double BEFORE_DOOR = 0.52;
    /** So far before the door's plane the faces of its stones lie. */
    public static final double STONES = 0.5;

    // ---------------------------------------------------------------- the gold about a world

    /** How wide the outline of the one in the centre is, that of the one the door leads to, and the glow about that. */
    public static final double GOLD = 0.018, GOLD_LIT = 0.024, GOLD_GLOW = 0.046;
    /** While a world loads a gleam runs round it, once in so many seconds, with a tail of this share of the way round. */
    public static final double GLEAM = 1.8, TAIL = 0.22;
    /** How bright the outline is meanwhile, 0 to 1: where the loading hasn't come to yet, and where it has. */
    public static final double WAITING = 0.12, FILLED = 0.62;
    /** Once the world is there all of it is this bright, and swells and sinks by so much, once in so many seconds. */
    public static final double CALM = 0.86, SWELL = 0.14, BREATH = 3.6;

    private Feel() {
    }
}
