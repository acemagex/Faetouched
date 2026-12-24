package dev.acemagex.anneal.rules;

/**
 * A furnace that turns ore into metal: how its fire burns and what its bellows do. Pure; no game.
 *
 * @param steady the heat its fire comes to alone
 * @param wander how far each layer of a charge draws above or below that, at most
 * @param pull   the degrees one pull of the bellows adds
 * @param most   the most the pulls can add together
 * @param fade   how slowly what the pulls added sinks again, in ticks
 * @param stroke the ticks one pull takes: another before it is over does nothing
 * @param sink   the degrees the flame loses as a layer sinks or burns away
 * @param layers how many layers of ore it holds
 * @param rest   the ticks below the colour that forms metal after which a charge nobody works at rests
 * @param fuel   the ticks a fuel burns here for each tick it burns in the game's furnace
 */
public record Bloomery(double steady, double wander, double pull, double most, double fade, int stroke, double sink, int layers, int rest, double fuel) {

    /** How far below the colour that forms metal the fire alone stays, however hot a file makes it: metal forms only by hand. */
    public static final double SHORT_OF_FORMING = 20;

    /** What the fire comes to alone in a layer that draws like this, from -1 to 1. */
    public double alone(final Smelt smelt, final double draught) {
        return Math.min(steady + wander * draught, smelt.from() - SHORT_OF_FORMING);
    }

    /**
     * Whether the bellows can burn this metal in the layer that draws worst. A furnace that cannot does not suit it: there a key held
     * down would bring a perfect charge.
     */
    public boolean suits(final Smelt smelt) {
        return alone(smelt, -1) + most > smelt.white();
    }

    /** How long a fuel burns here that burns this long in the game's furnace; 0 for what does not burn. */
    public int worth(final int furnaceTicks) {
        return furnaceTicks <= 0 ? 0 : (int) Math.max(1, Math.floor(furnaceTicks * fuel));
    }
}
