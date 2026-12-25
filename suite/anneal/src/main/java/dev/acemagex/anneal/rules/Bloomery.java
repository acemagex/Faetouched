package dev.acemagex.anneal.rules;

/**
 * A furnace that turns ore into metal: how its fire burns and what its bellows do. Pure; no game.
 *
 * @param steady the heat its fire comes to alone
 * @param wander how far each layer of a charge draws above or below that, at most
 * @param drift  how far the flame drifts up and down on a fuel that no fuel file names, at most, in degrees
 * @param pull   the degrees one pull of the bellows adds
 * @param most   the most the pulls can add together
 * @param fade   how slowly what the pulls added sinks again, in ticks
 * @param stroke the ticks one pull takes: another before it is over does nothing
 * @param sink   the degrees the flame loses as a layer sinks or burns away
 * @param layers how many layers of ore it holds
 * @param rest   the ticks below the colour that forms metal after which a charge nobody works at rests
 * @param fuel   the ticks a fuel burns here for each tick it burns in the game's furnace
 */
public record Bloomery(double steady, double wander, double drift, double pull, double most, double fade, int stroke, double sink, int layers, int rest, double fuel) {

    /** How far below the colour that forms metal the fire alone stays, however hot a file makes it: metal forms only by hand. */
    public static final double SHORT_OF_FORMING = 20;
    /** The degrees {@link #low} lies above its bare sum, which rounds. */
    private static final double TO_SPARE = 1;
    /** The game presses a use key that is held down again every so many ticks. */
    private static final int KEY = 4;

    /**
     * What the fire comes to alone. Its fuel lets it drift no lower than {@link #low}, or a key held down would be safe on bad fuel.
     *
     * @param draught how the layer in the flame draws, from -1 to 1
     * @param drifted the degrees its fuel would let the flame drift
     */
    public double alone(final Smelt smelt, final double draught, final double drifted) {
        final double draws = steady + wander * draught;
        return Math.min(Math.max(draws + drifted, Math.min(draws, low(smelt))), smelt.from() - SHORT_OF_FORMING);
    }

    /**
     * Whether a key held down at these bellows loses this metal, even in the layer that draws worst. Where it does not, nobody would
     * have to watch the flame.
     */
    public boolean suits(final Smelt smelt) {
        return alone(smelt, -1, 0) >= low(smelt);
    }

    /**
     * The least that the fire may come to alone for a key held down to form no metal: from there up, its pulls have driven the flame
     * white for good before a layer has had the time to form, and white takes one layer after the other. What a sunk layer took from the
     * flame only makes it dull for longer first: nothing forms before the pulls have added {@link #SHORT_OF_FORMING}.
     */
    private double low(final Smelt smelt) {
        // the ticks between two pulls of such a key, and what is left of the first by the second
        final int beat = Math.max(1, Math.ceilDiv(stroke, KEY)) * KEY;
        final double left = StrictMath.exp(-beat / fade);
        if (Math.min(most, pull) * left < Burn.THERE) return Double.POSITIVE_INFINITY;
        final double together = Math.min(most, pull * (1 - StrictMath.pow(left, (smelt.forms() - 1) / beat)) / (1 - left));
        return smelt.white() - together * left + TO_SPARE;
    }

    /** How long a fuel burns here that burns this long in the game's furnace; 0 for what does not burn. */
    public int worth(final int furnaceTicks) {
        return furnaceTicks <= 0 ? 0 : (int) Math.max(1, Math.floor(furnaceTicks * fuel));
    }
}
