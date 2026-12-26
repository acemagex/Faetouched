package dev.acemagex.instinct.way;

/**
 * One who was thrown, watched from tick to tick until a wall stops them or they come to rest. A player's own game moves them, and
 * learns of the throw only once word of it is there: until then they are where they were let go, and count as on the ground they
 * last stood on. In between, a tick may bring no word of them, and the next one that of two: so one such tick alone is no stop.
 *
 * <p>A wall takes only the speed that goes into it, and leaves what goes along it. So a stop is looked for along x and along z.
 */
public final class Flight {
    /** Ticks for which one is watched at the most. */
    public static final int LASTS = 40;
    /** Ticks in which they are still being set down. */
    private static final int SET_DOWN = 2;
    /** Blocks a tick they must have gone, and the share of it that is left, for a stop to be a blow. */
    private static final double FAST = 0.5;
    private static final double LEFT = 0.3;
    /** The same against the tick before the last: a wall may cut a step short, and leave nothing only of the next. */
    private static final double LEFT_OF_TWO = 0.2;
    /** Up to so many blocks a tick may be their own step, until they have flown. */
    private static final double OWN = 0.15;
    /** Blocks that nobody flies in one tick: they were put elsewhere. The game itself believes no longer step of a player. */
    private static final double TORN = 10;

    /** How it goes with them. */
    public enum Now {
        FLIES, RESTS, STRUCK
    }

    /** Whether something solid is close before them on their way along x, or else along z; asked only where they stop. */
    public interface Walls {
        boolean before(boolean alongX);
    }

    /** What they went along one axis in the last two ticks that brought word of them; at first, what they were thrown with. */
    private static final class Along {
        private final double most;
        private double went;
        private double before;

        Along(final double thrown) {
            most = Math.abs(thrown);
            went = most;
        }

        boolean stops(final double gone) {
            return went > FAST && gone < went * LEFT || before > FAST && gone < before * LEFT_OF_TWO;
        }

        void goes(final double gone) {
            before = went;
            went = Math.min(gone, most); // the first word of them may bring several ticks at once
        }
    }

    private final Along x;
    private final Along z;
    private int age;
    /** Ticks without word of them, since the last that brought some. */
    private int silent;
    private double went;
    private boolean flew;

    /** The throw: blocks a tick along x and z. */
    public Flight(final double x, final double z) {
        this.x = new Along(x);
        this.z = new Along(z);
    }

    /** How many ticks it has been watched for. */
    public int age() {
        return age;
    }

    /** A tick: how far they went in it along x and z, either way; whether they count as on the ground; and the walls before them. */
    public Now tick(final double goneX, final double goneZ, final boolean grounded, final Walls walls) {
        if (++age > LASTS) return Now.RESTS;
        final double all = Math.hypot(goneX, goneZ);
        if (all > TORN) return Now.RESTS;
        if (age <= SET_DOWN) return Now.FLIES;
        final boolean word = all > (flew ? 0.01 : OWN);
        if (!word && (!flew || ++silent < 2)) return Now.FLIES;
        final int ticks = word ? silent + 1 : 1; // that this step took
        final double gone = all / ticks;
        final double alongX = Math.abs(goneX) / ticks;
        final double alongZ = Math.abs(goneZ) / ticks;
        final double last = went;
        final boolean stopsX = x.stops(alongX);
        final boolean stopsZ = z.stops(alongZ);
        if (word) {
            silent = 0;
            went = gone;
            x.goes(alongX);
            z.goes(alongZ);
        }
        if (stopsX && walls.before(true) || stopsZ && walls.before(false)) return Now.STRUCK;
        flew |= gone >= FAST;
        return flew && grounded && gone < FAST && last < FAST ? Now.RESTS : Now.FLIES;
    }
}
