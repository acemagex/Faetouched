package dev.acemagex.anneal.rules;

/**
 * What the smith at a station has been told of a piece that burns. A piece at its limit is taken only once they have had, since
 * the first word, the ticks the work puts between its warning and its limit: whoever let it burn unseen, or holds a key down, has
 * that long to let go. A station keeps it for the piece that lies there and never saves it, so after a restart they are told
 * again. Pure; no game.
 */
public final class Warning {

    private boolean given;
    private long since;

    /** Another piece lies there: nothing has been said of it. */
    public void clear() {
        given = false;
    }

    /**
     * A pull or a blow on the piece as it is now: whether it takes the piece. From the warning on the smith is told at each one
     * that does not, so asking counts as the word being given.
     */
    public boolean takes(final Piece piece, final Metal metal, final Shaping shaping, final long now) {
        if (piece.burnt() < shaping.burn().warn()) return false;
        if (!given) {
            given = true;
            since = now;
        }
        return piece.doomed(metal, shaping) && now - since >= shaping.burn().most() - shaping.burn().warn();
    }
}
