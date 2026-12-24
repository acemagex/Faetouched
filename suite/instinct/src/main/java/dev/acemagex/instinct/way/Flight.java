package dev.acemagex.instinct.way;

/**
 * One who was thrown, watched from tick to tick until a wall stops them or they come to rest. A player's own game moves them, and
 * learns of the throw only once word of it is there: until then they are where they were let go, and count as on the ground they
 * last stood on. In between, a tick may bring no word of them, and the next one that of two.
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

    /** What they went along one axis in the last two ticks that brought word of them. */
    private static final class Along {
        private double went;
        private double before;

        boolean stops(final double gone) {
            return went > FAST && gone < went * LEFT || before > FAST && gone < before * LEFT_OF_TWO;
        }

        void goes(final double gone) {
            before = went;
            went = gone;
        }
    }

    private final Along x = new Along();
    private final Along z = new Along();
    private int age;
    private double went;
    private boolean flew;

    /** How many ticks it has been watched for. */
    public int age() {
        return age;
    }

    /** A tick: how far they went in it along x and z, either way; whether they count as on the ground; and the walls before them. */
    public Now tick(final double goneX, final double goneZ, final boolean grounded, final Walls walls) {
        if (++age > LASTS) return Now.RESTS;
        final double gone = Math.hypot(goneX, goneZ);
        if (gone > TORN) return Now.RESTS;
        final double last = went;
        final boolean stopsX = x.stops(Math.abs(goneX));
        final boolean stopsZ = z.stops(Math.abs(goneZ));
        if (gone > 0.01) {
            went = gone;
            x.goes(Math.abs(goneX));
            z.goes(Math.abs(goneZ));
        }
        if (age <= SET_DOWN) return Now.FLIES;
        if (stopsX && walls.before(true) || stopsZ && walls.before(false)) return Now.STRUCK;
        flew |= gone >= FAST;
        return flew && grounded && gone < FAST && last < FAST ? Now.RESTS : Now.FLIES;
    }
}
