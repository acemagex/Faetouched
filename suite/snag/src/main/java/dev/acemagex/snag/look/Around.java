package dev.acemagex.snag.look;

/**
 * What went on in the game around a hitch.
 *
 * @param loading  a loading screen was up, or no world was open
 * @param arrived  the dimension the player came into less than ten seconds before, or null
 * @param menu     a menu was open
 * @param newLand  pieces of land made in the two seconds before
 * @param land     pieces of land that reached the player in the two seconds before
 * @param busy     how busy the whole computer was in the second before, 0 to 1, or less than 0 when not known
 * @param away     another window was in front of the game
 */
public record Around(boolean loading, String arrived, boolean menu, int newLand, int land, double busy, boolean away) {

    public static final Around NOTHING = new Around(false, null, false, 0, 0, -1);

    public Around(final boolean loading, final String arrived, final boolean menu, final int newLand, final int land, final double busy) {
        this(loading, arrived, menu, newLand, land, busy, false);
    }

    /** The same, with the whole computer known to be full. */
    Around full() {
        return new Around(loading, arrived, menu, newLand, land, 1, away);
    }
}
