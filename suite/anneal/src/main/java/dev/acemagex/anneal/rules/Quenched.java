package dev.acemagex.anneal.rules;

/**
 * What the quench made of a piece, and what tempering has done to it since. Pure; no game.
 *
 * @param warp     how crooked its plunges left it, 0 to 1; it stays, also when the hardness goes
 * @param hardness how hard it is, 0 to 1; at 0 it is soft
 * @param peak     while it is hard, the most its edge was heated since: what its temper colour is read from
 */
public record Quenched(double warp, double hardness, double peak) {

    /** Never in a bath. */
    public static final Quenched NEVER = new Quenched(0, 0, 0);

    public boolean hard() {
        return hardness > 0;
    }

    /** The same once its edge has been this hot: a temper colour more, or its hardness gone. */
    Quenched heated(final double degrees, final Metal metal) {
        if (!hard()) return this;
        final double most = Math.max(peak, degrees);
        return most >= metal.temper().gone() ? new Quenched(warp, 0, 0) : new Quenched(warp, hardness, most);
    }
}
