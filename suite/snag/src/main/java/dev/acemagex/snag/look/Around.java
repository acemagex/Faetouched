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
 */
public record Around(boolean loading, String arrived, boolean menu, int newLand, int land, double busy) {

    public static final Around NOTHING = new Around(false, null, false, 0, 0, -1);
}
