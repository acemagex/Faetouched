package dev.acemagex.anneal.rules;

import java.util.Optional;

/**
 * What a piece needs and what it can take: the numbers of one kind of work. Pure; no game.
 *
 * @param blows how many good blows finish it
 * @param chill the degrees a blow takes from it
 * @param burn  the ticks it can burn for
 * @param crack the cracks it can bear
 * @param quench what the quench may cost it; empty for a work that the last blow finishes
 */
public record Shaping(int blows, double chill, Limit burn, Limit crack, Forging forging, Optional<Quench> quench) {

    /**
     * @param most the limit: at this many cracks it breaks; burnt this long, the next pull or blow on it while it burns
     *             destroys it
     * @param warn from here on the player is told how close the limit is
     */
    public record Limit(int most, int warn) { }

    /**
     * What each fault takes from the finished piece's Forging, which starts at 1.
     *
     * @param heats    the heats that cost nothing
     * @param perHeat  for each heat past those
     * @param perCrack for each crack
     * @param burnt    for burning right up to the limit; less for less
     */
    public record Forging(int heats, double perHeat, double perCrack, double burnt) { }

    /**
     * What a poor quench takes from the finished piece's Forging.
     *
     * @param soft for no hardness at all; less for less
     * @param warp for a piece as crooked as can be; less for less
     */
    public record Quench(double soft, double warp) { }

    /** How well a piece was forged, 0 to 1. */
    public double score(final Piece piece) {
        final double cost = forging.perHeat() * Math.max(0, piece.heats() - forging.heats())
                + forging.perCrack() * piece.cracks()
                + forging.burnt() * piece.burnt() / burn.most()
                + quench.map(q -> q.soft() * (1 - piece.quenched().hardness()) + q.warp() * piece.quenched().warp()).orElse(0.0);
        return Math.clamp(1 - cost, 0, 1);
    }
}
