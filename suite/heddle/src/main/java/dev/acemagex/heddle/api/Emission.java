package dev.acemagex.heddle.api;

/**
 * The medium's reply to an emission ({@link Medium#emit}).
 *
 * @param accepted how much the medium took, in the stack's unit (millibuckets for fluids): the emitter removes that
 *        much, and the rest stays with it
 * @param vented the part of {@code accepted} that was lost rather than stored (all of it when no engine answers)
 */
public record Emission(int accepted, int vented) {

    /** Nothing accepted: the emitter keeps everything. */
    public static final Emission NONE = new Emission(0, 0);

    /** @throws IllegalArgumentException unless {@code 0 <= vented <= accepted} */
    public Emission {
        if (vented < 0 || accepted < vented) throw new IllegalArgumentException("an emission needs 0 <= vented <= accepted, not accepted " + accepted + ", vented " + vented);
    }

    /** All of it accepted and lost: the reply when no engine answers. */
    public static Emission ventedAll(final int amount) {
        return new Emission(amount, amount);
    }

    /** All of it accepted and kept by the medium. */
    public static Emission stored(final int amount) {
        return new Emission(amount, 0);
    }
}
