package dev.acemagex.anneal.rules;

/**
 * A lit charge: the charge and the fire it is in. It is stepped a tick at a time, and the same steps give the same flame on a server, on
 * a client and after a long absence. A charge nobody works at comes to rest: from then on a step changes nothing. Pure; no game.
 *
 * @param extra how far the flame is above what the fire comes to alone; below 0 for a while after a layer sank
 * @param stroke the ticks left of the last pull: until they are over, another does nothing
 * @param idle  the ticks the flame was too dull since the last pull, up to where the charge rests
 * @param burnt how far the metal is into its burning, in ticks: it recovers as fast as it burns
 * @param told  the ticks since the smith was told that a layer can be lost; {@link #UNTOLD} before that, and again once the flame has left white
 * @param fuel  the ticks its fire can still burn for
 * @param drift the degrees the flame drifts up and down on the fuel that burns, at most
 */
public record Burn(Charge charge, double extra, int stroke, int idle, int burnt, int told, int fuel, double drift) {

    public static final int UNTOLD = -1;
    /** Closer than this to what the fire comes to alone, the flame is there. */
    private static final double THERE = 0.5;

    /** What a pull of the bellows came to. */
    public enum Pull {
        /** The last stroke is not over, or nothing is left to smelt. */
        NOTHING,
        /** The fire has no fuel. */
        STARVED,
        PULLED,
        /** The metal burns at its limit, and its smith has now been told so. */
        TOLD,
        /** The layer in the flame burnt away, as the smith had been told it would. */
        BURNT_AWAY
    }

    /** What the flame's colour does. */
    public enum Zone {
        /** Too dull: nothing forms. */
        DULL,
        RIGHT,
        /** So hot that the metal burns. */
        WHITE
    }

    /** A pull and the burn after it. */
    public record Pulled(Burn burn, Pull pull) { }

    /** Just lit. */
    public static Burn lit(final Charge charge, final int fuel, final double drift) {
        return new Burn(charge, 0, 0, 0, 0, UNTOLD, fuel, drift);
    }

    public double flame(final Bloomery furnace, final Smelt smelt) {
        return furnace.alone(smelt, charge.draught(), drift * charge.drift()) + extra;
    }

    public Zone zone(final Bloomery furnace, final Smelt smelt) {
        final double flame = flame(furnace, smelt);
        return flame >= smelt.white() ? Zone.WHITE : flame >= smelt.from() ? Zone.RIGHT : Zone.DULL;
    }

    /** Whether it needs more fuel before anything goes on. */
    public boolean starved() {
        return fuel <= 0 && !charge.over();
    }

    /** Whether nobody has worked at it for so long that nothing counts and no fuel is used. */
    public boolean resting(final Bloomery furnace, final Smelt smelt) {
        return idle >= furnace.rest() && zone(furnace, smelt) == Zone.DULL;
    }

    /** Whether the smith is to be shown that the metal burns. */
    public boolean burning(final Smelt smelt) {
        return burnt >= smelt.burn().warn();
    }

    /** The next fuel caught. */
    public Burn fuelled(final int ticks, final double drift) {
        return new Burn(charge, extra, stroke, idle, burnt, told, fuel + ticks, drift);
    }

    /** One tick on. */
    public Burn step(final Bloomery furnace, final Smelt smelt) {
        if (charge.over()) return this;
        final double left = extra * StrictMath.exp(-1 / furnace.fade());
        final Burn next = new Burn(charge, Math.abs(left) < THERE ? 0 : left, Math.max(0, stroke - 1), idle, burnt, told, fuel, drift);
        final int recovered = Math.max(0, burnt - 1);
        if (starved()) return next.with(charge, idle, recovered, UNTOLD, fuel);
        return switch (next.zone(furnace, smelt)) {
            case WHITE -> next.with(charge.burning(), idle, Math.min(smelt.burn().most(), burnt + 1), told == UNTOLD ? UNTOLD : told + 1, fuel - 1);
            case RIGHT -> {
                final Charge formed = charge.forming(smelt.forms());
                final Burn on = next.with(formed, idle, recovered, UNTOLD, fuel - 1);
                yield formed.gone() == charge.gone() ? on : on.sunk(furnace);
            }
            case DULL -> idle < furnace.rest() ? next.with(charge.dulled(), idle + 1, recovered, UNTOLD, fuel - 1) : next.with(charge, idle, recovered, UNTOLD, fuel);
        };
    }

    /**
     * A pull of the bellows. Only here can metal be lost: with the flame white already, the metal burnt to its limit, and its smith told
     * so long enough before in this same burning ({@link Smelt#grace}).
     *
     * @param heard whether whoever pulls was there for that word: if not they hear it now, and the time after it begins again
     */
    public Pulled pulled(final Bloomery furnace, final Smelt smelt, final boolean heard) {
        if (charge.over() || stroke > 0) return new Pulled(this, Pull.NOTHING);
        if (starved()) return new Pulled(this, Pull.STARVED);
        final boolean white = zone(furnace, smelt) == Zone.WHITE;
        // it may have drifted out of white since the last tick counted, and the word goes with that
        final Burn next = new Burn(charge, Math.min(furnace.most(), extra + furnace.pull()), furnace.stroke(), 0, burnt, white ? told : UNTOLD, fuel, drift);
        if (!white || burnt < smelt.burn().most()) return new Pulled(next, Pull.PULLED);
        if (told == UNTOLD || !heard) return new Pulled(next.with(charge, 0, burnt, 0, fuel), Pull.TOLD);
        if (told < smelt.grace()) return new Pulled(next, Pull.PULLED);
        return new Pulled(next.with(charge.burnt(), 0, 0, UNTOLD, fuel).sunk(furnace), Pull.BURNT_AWAY);
    }

    private Burn with(final Charge charge, final int idle, final int burnt, final int told, final int fuel) {
        return new Burn(charge, extra, stroke, idle, burnt, told, fuel, drift);
    }

    /** A layer has gone: the charge sinks, and the flame with it. The last one leaves the flame as it was, and its metal is as hot. */
    private Burn sunk(final Bloomery furnace) {
        return charge.over() ? this : new Burn(charge, extra - furnace.sink(), stroke, idle, burnt, told, fuel, drift);
    }
}
