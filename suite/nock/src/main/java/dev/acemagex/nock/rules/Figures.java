package dev.acemagex.nock.rules;

/**
 * Every number of bow making in one place; what a finished bow does with its shot is in {@link Shot}. All are placeholders until the author has
 * played it. No game class.
 *
 * @param stiffPlaces how many of the eight parts a rough bow has too stiff
 * @param stiffLeast the least stiffness of such a part
 * @param stiffMost the most
 * @param uneven how far above 1 the other parts lie at most
 * @param scrape the stiffness one stroke of the knife takes
 * @param thinnest no part is scraped below this
 * @param holds how deep even limbs could be drawn, 1 being a full draw
 * @param gathers how sharply strain gathers at an uneven place
 * @param flatCounts how much a flat place strains the bow beside a kink as far off
 * @param creak how much draw lies between the first creak and the crack
 * @param notches the notches of the tillering stick; the last is a full draw
 * @param drawTicks the ticks it takes to pull from one notch to the next
 * @param strays the unevenness at which a bow shoots as badly as a bow can
 * @param brace how deep a bow is bent for its own string, as a draw
 * @param meetTicks the ticks it takes to bend it so far
 * @param meetSpare how many ticks sooner or later than that still count as right
 * @param strain the trueness each tick beyond that costs
 * @param mostStrain and the most it can cost
 */
public record Figures(int stiffPlaces, double stiffLeast, double stiffMost, double uneven, double scrape, double thinnest, double holds, double gathers,
                      double flatCounts, double creak, int notches, int drawTicks, double strays, double brace, int meetTicks, int meetSpare, double strain,
                      double mostStrain) {

    public static final Figures PLACEHOLDER = new Figures(4, 1.4, 2.4, 0.2, 0.15, 0.4, 1.35, 4, 0.35, 0.08, 5, 60, 0.15, 0.5, 40, 5, 0.01, 0.15);

    /** The draw at a notch: 0 with the string slack, 1 at the last. */
    public double at(final int notch) {
        return (double) notch / notches;
    }

    /** The last notch the string has passed at a draw. */
    public int notch(final double draw) {
        return Math.min(notches, (int) Math.floor(draw * notches + 1e-6));
    }

    /** How much deeper one tick of pulling draws. */
    public double speed() {
        return 1.0 / notches / drawTicks;
    }
}
