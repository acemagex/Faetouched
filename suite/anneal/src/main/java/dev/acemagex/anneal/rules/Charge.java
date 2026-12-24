package dev.acemagex.anneal.rules;

/**
 * A charge of ore and how far it has come: what goes with it from furnace to furnace. Pure; no game.
 *
 * @param ore    the layers still to form, the one in the flame included
 * @param made   the layers that are metal; they have sunk out of the flame, and nothing takes them any more
 * @param gone   the layers that have formed or burnt away
 * @param formed the ticks the layer in the flame has been forming
 * @param right  the ticks the flame was right, over the whole charge
 * @param dull   the ticks it was too dull since the first metal formed, while the charge did not rest
 * @param white  the ticks it was so hot that the metal burnt
 * @param seed   what its layers' draughts are worked out from: lighting it again draws nothing new
 */
public record Charge(int ore, int made, int gone, int formed, int right, int dull, int white, long seed) {

    /** The ticks in which an unsteady flame drifts from one height to the next: two seconds, long enough to answer. */
    private static final int DRIFTS = 40;

    /** Fresh ore, never lit. */
    public static Charge of(final int layers, final long seed) {
        return new Charge(layers, 0, 0, 0, 0, 0, 0, seed);
    }

    /** Whether nothing more can come of it: every layer has formed or burnt away. */
    public boolean over() {
        return ore <= 0;
    }

    public int layers() {
        return ore + made;
    }

    /** The share of the time in which the flame was right, in percent; 0 before the first metal. */
    public int purity() {
        final long all = counted();
        return all == 0 ? 0 : (int) Math.round(100.0 * right / all);
    }

    /** The ticks that counted. */
    private long counted() {
        return (long) right + dull + white;
    }

    /** How the layer in the flame draws, from -1 to 1, or the last one once none is left: the same for the same charge, wherever it burns. */
    public double draught() {
        return chance(seed, over() ? gone : gone + 1);
    }

    /**
     * Which way an unsteady flame has drifted, from -1 to 1. It goes from one chance height to the next in {@link #DRIFTS} ticks of the
     * time that counts, so it stands still while the charge rests, and is the same wherever the charge burns.
     */
    public double drift() {
        final long time = counted();
        final double part = (double) (time % DRIFTS) / DRIFTS;
        return chance(~seed, time / DRIFTS + 1) * (1 - part) + chance(~seed, time / DRIFTS + 2) * part;
    }

    private static double chance(final long seed, final long n) {
        long z = seed + n * 0x9E3779B97F4A7C15L;
        z = (z ^ z >>> 30) * 0xBF58476D1CE4E5B9L;
        z = (z ^ z >>> 27) * 0x94D049BB133111EBL;
        return ((z ^ z >>> 31) >>> 11) * 0x1.0p-52 - 1;
    }

    /** A tick in the right colour; with the last one a layer needs, it is metal. */
    Charge forming(final int forms) {
        return formed + 1 < forms ? new Charge(ore, made, gone, formed + 1, right + 1, dull, white, seed)
                : new Charge(ore - 1, made + 1, gone + 1, 0, right + 1, dull, white, seed);
    }

    /** A tick too dull: slag gets into what has formed. Before the first metal there is nothing to spoil. */
    Charge dulled() {
        return right == 0 ? this : new Charge(ore, made, gone, formed, right, dull + 1, white, seed);
    }

    Charge burning() {
        return new Charge(ore, made, gone, formed, right, dull, white + 1, seed);
    }

    /** The layer in the flame burns away. */
    Charge burnt() {
        return new Charge(ore - 1, made, gone + 1, 0, right, dull, white, seed);
    }
}
