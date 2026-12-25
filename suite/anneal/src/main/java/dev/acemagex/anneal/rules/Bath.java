package dev.acemagex.anneal.rules;

/**
 * What a hot piece is quenched in. Pure; no game.
 *
 * @param hardness how hard it makes a piece of the right colour, above 0 and up to 1
 * @param forgives the degrees by which a piece may be too dull or too bright for its metal and still count as right
 * @param to       the temperature a piece comes out of it at
 */
public record Bath(double hardness, double forgives, double to) {

    /** What a colour is to this bath. */
    public enum Fit {
        /** It stays soft. */
        TOO_DULL,
        RIGHT,
        /** It hardens, and cracks. */
        TOO_BRIGHT
    }

    public Fit fit(final Metal metal, final double degrees) {
        if (degrees < metal.hardensFrom() - forgives) return Fit.TOO_DULL;
        return degrees < metal.hardensTo() + forgives ? Fit.RIGHT : Fit.TOO_BRIGHT;
    }
}
