package dev.acemagex.nock.rules;

import java.util.List;

/**
 * What a part of an arrow does beside the game's own arrow, ready to be said: a text of the language file and the whole percentage that goes into it. No game class.
 *
 * @param key the text
 * @param percent how much more or less, or how often of a hundred
 * @param plain it is no more and no less than the game's own arrow does
 */
public record Effect(String key, int percent, boolean plain) {

    /** The game's arrow hits with this before its speed counts. */
    public static final double PLAIN_DAMAGE = 2;

    public static List<Effect> head(final double damage) {
        return List.of(beside(damage / PLAIN_DAMAGE, "nock.part.hits_harder", "nock.part.hits_weaker", "nock.part.hits_plain"));
    }

    /** @param speed a share of the game's own
     *  @param lasts how often the arrow is whole after a wall, from 0 to 1 */
    public static List<Effect> wood(final double speed, final double lasts) {
        // the game's own never breaks, so a wood that now and then does is never told as one that does not
        final int survives = lasts < 1 ? Math.min(99, (int) Math.round(lasts * 100)) : 100;
        return List.of(beside(speed, "nock.part.flies_faster", "nock.part.flies_slower", "nock.part.flies_plain"), new Effect("nock.part.survives", survives, survives == 100));
    }

    public static List<Effect> feathers(final double spread) {
        return List.of(beside(spread, "nock.part.strays_more", "nock.part.strays_less", "nock.part.strays_plain"));
    }

    private static Effect beside(final double share, final String more, final String less, final String plain) {
        final int percent = (int) Math.round(Math.abs(share - 1) * 100);
        return new Effect(percent == 0 ? plain : share > 1 ? more : less, percent, percent == 0);
    }
}
