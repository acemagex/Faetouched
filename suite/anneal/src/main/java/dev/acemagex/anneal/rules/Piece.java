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
 * @param told    when its smith was first told that it is burnt to its limit; {@link #UNTOLD} before that
 * @param quenched what the quench and tempering have made of it
 */
public record Piece(double degrees, long at, int burnt, int heats, boolean fresh, int blows, int cracks, long told, Quenched quenched) {

    /** Its smith was not told yet that it is at its limit, or it is not. */
    public static final long UNTOLD = -1;

    /** A piece nothing has been done to. */
    public static Piece blank(final double degrees, final long now) {
        return new Piece(degrees, now, 0, 0, true, 0, 0, UNTOLD, Quenched.NEVER);
    }

    /** A piece that comes hot from the furnace its metal was made in. That heat is a gift: only the first one from a hearth counts. */
    public static Piece smelted(final double degrees, final long now) {
        return new Piece(degrees, now, 0, 0, false, 0, 0, UNTOLD, Quenched.NEVER);
    }

    /**
     * The same metal, hammered into the blank of its next work: as hot as it is, with its cracks and all it has burnt. That heat is a
     * gift, as {@link #smelted}'s is. The word that it is at its limit goes on only where that is the limit still: where the next work
     * lets it burn for longer, its smith is told anew.
     */
    public Piece goingOn(final Shaping next) {
        final int burnt = Math.min(this.burnt, next.burn().most());
        return new Piece(degrees, at, burnt, 0, false, 0, cracks, burnt < next.burn().most() ? UNTOLD : told, Quenched.NEVER);
    }

    /** Whether nothing has been done to it yet but warming. A blow astray gives a plate no blow, but it was a heat. */
    public boolean untouched() {
        return blows == 0 && heats == 0 && cracks == 0 && burnt == 0;
    }

    /** It has taken every blow it needs, and wants the quench: another blow would do nothing for it. */
    public boolean forged(final Shaping shaping) {
        return shaping.quench().isPresent() && blows >= shaping.blows();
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
        return new Piece(is, now, all, heats, fresh, blows, cracks, told <= now ? told : UNTOLD,
                quenched.heated(degrees, metal).heated(is, metal));
    }

    /** Burnt as far as it can be: its next burning is its last, once its smith has been told ({@link #taken}). */
    public boolean spent(final Shaping shaping) {
        return burnt >= shaping.burn().most();
    }

    /** The same on a clock that reads {@code now}: one last read in a world whose clock is ahead goes on from here, and its smith is told of a danger again. */
    public Piece on(final long now) {
        return at <= now ? this : new Piece(degrees, now, burnt, heats, fresh, blows, cracks, UNTOLD, quenched);
    }

    /** Taken from the fire: the next good blow begins a new heat. */
    public Piece fromFire() {
        return new Piece(degrees, at, burnt, heats, true, blows, cracks, told, quenched);
    }

    /** {@link #spent} and burning still: a pull or a blow destroys it, once its smith has been told in time ({@link #taken}). */
    public boolean doomed(final Metal metal, final Shaping shaping) {
        return spent(shaping) && metal.band(degrees).burns();
    }

    /** Its smith is told, at its reading, what danger it is in. The first word that it is at its limit counts, and goes with the piece from hand to hand for good. */
    public Piece warned(final Shaping shaping) {
        if (told != UNTOLD || !spent(shaping)) return this;
        return new Piece(degrees, at, burnt, heats, fresh, blows, cracks, at, quenched);
    }

    /**
     * Whether a pull or a blow at its reading takes it: doomed, and since its smith was told of the limit the ticks have passed that
     * the work puts between its warning and that limit. Whoever let it burn unseen, or holds a key down, has that long to let go.
     */
    public boolean taken(final Metal metal, final Shaping shaping) {
        return doomed(metal, shaping) && told != UNTOLD && at - told >= shaping.burn().most() - shaping.burn().warn();
    }

    /** What a blow did. */
    public enum Blow {
        /** It took shape. */
        SHAPED,
        /** That was the last blow it needed, and it is done. */
        FINISHED,
        /** That was the last blow it needed; it wants the quench now. */
        FORGED,
        /** It was hot, and the blow did nothing for its shape: beside a plate's marks, or on one whose turn it wasn't. */
        ASTRAY,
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
            return this == SHAPED || this == FINISHED || this == FORGED;
        }
    }

    /** A blow and the piece after it. */
    public record Struck(Piece piece, Blow blow) { }

    /** Struck now: read it again first ({@link #settled}). */
    public Struck struck(final Metal metal, final Shaping shaping) {
        return struck(metal, shaping, true, blows + 1 >= shaping.blows());
    }

    /**
     * The same where the place counts too, as on a plate.
     *
     * @param well the blow fell where it does some good
     * @param last and with it nothing is left to do
     */
    public Struck struck(final Metal metal, final Shaping shaping, final boolean well, final boolean last) {
        if (taken(metal, shaping)) return new Struck(this, Blow.CRUMBLED);
        final double cooler = Math.max(Math.min(degrees, metal.air()), degrees - shaping.chill());
        if (metal.band(degrees).works()) {
            final Piece next = new Piece(cooler, at, burnt, fresh ? heats + 1 : heats, false,
                    well ? Math.min(shaping.blows(), blows + 1) : blows, cracks, told, quenched);
            return new Struck(next, !well ? Blow.ASTRAY : !last ? Blow.SHAPED : shaping.quench().isPresent() ? Blow.FORGED : Blow.FINISHED);
        }
        final Piece next = new Piece(cooler, at, burnt, heats, fresh, blows, cracks + 1, told, quenched);
        return new Struck(next, next.cracks() >= shaping.crack().most() ? Blow.BROKEN : Blow.CRACKED);
    }

    /** What a plunge did. */
    public enum Plunge {
        /** It is hard now. */
        HARDENED,
        /** Too dull: it is as it was, and cold. */
        SOFT,
        /** Too bright: it is hard, and has a crack more. */
        CRACKED,
        /** Too bright, and one crack too many. */
        BROKEN
    }

    /** A plunge and the piece after it. */
    public record Plunged(Piece piece, Plunge plunge) { }

    /**
     * Plunged into a bath now: read it again first ({@link #settled}). Its colour sets how hard it gets, how straight it went in
     * how crooked it comes out.
     *
     * @param straight how true it was drawn down the line, 0 to 1
     */
    public Plunged plunged(final Metal metal, final Shaping shaping, final Bath bath, final double straight) {
        final Bath.Fit fit = bath.fit(metal, degrees);
        final double is = Math.min(degrees, bath.to());
        final double warp = Math.clamp(quenched.warp() + 1 - straight, 0, 1);
        final boolean cracks = fit == Bath.Fit.TOO_BRIGHT;
        final Quenched made = fit == Bath.Fit.TOO_DULL ? new Quenched(warp, quenched.hardness(), quenched.peak()) : new Quenched(warp, bath.hardness(), is);
        final Piece next = new Piece(is, at, burnt, heats, fresh, blows, this.cracks + (cracks ? 1 : 0), told, made);
        return new Plunged(next, switch (fit) {
            case TOO_DULL -> Plunge.SOFT;
            case RIGHT -> Plunge.HARDENED;
            case TOO_BRIGHT -> next.cracks() >= shaping.crack().most() ? Plunge.BROKEN : Plunge.CRACKED;
        });
    }
}
