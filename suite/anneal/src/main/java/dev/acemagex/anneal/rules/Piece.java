package dev.acemagex.anneal.rules;

/**
 * A piece of hot metal: how hot it was when it was last touched, and all that has been done to it. It changes only when
 * something happens to it, never by being looked at. Pure; no game.
 *
 * @param degrees its temperature at {@code at}
 * @param at      when that was, on the world's clock
 * @param burnt   the ticks it has burnt for, never past the work's limit
 * @param heats   how many times it was brought from the fire and struck
 * @param fresh   it was in the fire since the last good blow: the next one begins a new heat
 * @param blows   the good blows it has taken
 * @param cracks  the blows it took too cold
 * @param told    when, in the burning it is in now, its smith was first told that it burns away; {@link #UNTOLD} before that, and
 *                again as soon as it burns no more, unless it was read at its limit before: then the word is for good
 */
public record Piece(double degrees, long at, int burnt, int heats, boolean fresh, int blows, int cracks, long told) {

    /** Nothing was said of the burning it is in, or it does not burn and may burn again. */
    public static final long UNTOLD = -1;

    /** A piece nothing has been done to. */
    public static Piece blank(final double degrees, final long now) {
        return new Piece(degrees, now, 0, 0, true, 0, 0, UNTOLD);
    }

    /** Whether nothing has been done to it yet but warming. */
    public boolean untouched() {
        return blows == 0 && cracks == 0 && burnt == 0;
    }

    /** Its temperature at a time, on its course; a time before the reading (another world's piece) gives the reading. */
    public double degrees(final Course course, final long now) {
        return now <= at ? degrees : course.at(now - at);
    }

    /** What it has burnt by a time, on its course. */
    public int burnt(final Course course, final Metal metal, final Shaping shaping, final long now) {
        return (int) Math.min(shaping.burn().most(), burnt + Course.above(course, metal.burnsFrom(), now - at));
    }

    /** The same piece read again at a time: what it was between is now in it. */
    public Piece settled(final Course course, final Metal metal, final Shaping shaping, final long now) {
        final double is = degrees(course, now);
        final int all = burnt(course, metal, shaping, now);
        return new Piece(is, now, all, heats, fresh, blows, cracks, told <= now ? kept(is, burnt, metal, shaping) : UNTOLD);
    }

    /**
     * The word it keeps, so hot now and so far burnt when it was last read. Burning at both ends of a gap it burnt all
     * through it, since a fire only sinks between two pulls. At its limit it keeps the word cold too: a moment under white
     * must not buy a burning more. One that came to its limit since, and burns no more, has a word to come: nobody was told
     * yet that its next burning is its last.
     */
    private long kept(final double is, final int seen, final Metal metal, final Shaping shaping) {
        return metal.band(is).burns() || seen >= shaping.burn().most() ? told : UNTOLD;
    }

    /** Burnt as far as it can be: its next burning is its last, once its smith has been told ({@link #taken}). */
    public boolean spent(final Shaping shaping) {
        return burnt >= shaping.burn().most();
    }

    /** Taken from the fire: the next good blow begins a new heat. */
    public Piece fromFire() {
        return new Piece(degrees, at, burnt, heats, true, blows, cracks, told);
    }

    /** {@link #spent} and burning still: a pull or a blow destroys it, once its smith has been told in time ({@link #taken}). */
    public boolean doomed(final Metal metal, final Shaping shaping) {
        return spent(shaping) && metal.band(degrees).burns();
    }

    /** Its smith is told, at its reading, how it burns. The first word in a burning counts, and goes with the piece from hand to hand. */
    public Piece warned(final Metal metal, final Shaping shaping) {
        if (told != UNTOLD || burnt < shaping.burn().warn() || !metal.band(degrees).burns() && !spent(shaping)) return this;
        return new Piece(degrees, at, burnt, heats, fresh, blows, cracks, at);
    }

    /**
     * Whether a pull or a blow at its reading takes it: doomed, and since the first word the ticks have passed that the work puts
     * between its warning and its limit. Whoever let it burn unseen, or holds a key down, has that long to let go.
     */
    public boolean taken(final Metal metal, final Shaping shaping) {
        return doomed(metal, shaping) && told != UNTOLD && at - told >= shaping.burn().most() - shaping.burn().warn();
    }

    /** What a blow did. */
    public enum Blow {
        /** It took shape. */
        SHAPED,
        /** That was the last blow it needed. */
        FINISHED,
        /** Too cold: it cracked. */
        CRACKED,
        /** One crack too many. */
        BROKEN,
        /** Struck while burning at its limit: it crumbled. */
        CRUMBLED;

        /** Whether the metal is lost. */
        public boolean lost() {
            return this == BROKEN || this == CRUMBLED;
        }

        public boolean good() {
            return this == SHAPED || this == FINISHED;
        }
    }

    /** A blow and the piece after it. */
    public record Struck(Piece piece, Blow blow) { }

    /** Struck now: read it again first ({@link #settled}). */
    public Struck struck(final Metal metal, final Shaping shaping) {
        if (taken(metal, shaping)) return new Struck(this, Blow.CRUMBLED);
        final double cooler = Math.max(Math.min(degrees, metal.air()), degrees - shaping.chill());
        final long word = kept(cooler, burnt, metal, shaping);
        if (metal.band(degrees).works()) {
            final Piece next = new Piece(cooler, at, burnt, fresh ? heats + 1 : heats, false, blows + 1, cracks, word);
            return new Struck(next, next.blows() >= shaping.blows() ? Blow.FINISHED : Blow.SHAPED);
        }
        final Piece next = new Piece(cooler, at, burnt, heats, fresh, blows, cracks + 1, word);
        return new Struck(next, next.cracks() >= shaping.crack().most() ? Blow.BROKEN : Blow.CRACKED);
    }
}
