package dev.acemagex.nock.rules;

/**
 * What an arrow's parts and its making do to its flight, beside the game's own arrow. No game class.
 *
 * @param damage what it hits with, before its speed counts (the game's arrow: 2)
 * @param speed its speed as a share of the game's own
 * @param spread how far it strays as a share of the game's own
 * @param lasts how often it is whole after a shot into a wall, from 0 to 1
 */
public record Flight(double damage, double speed, double spread, double lasts) {

    /** How an arrow was made: true, a little crooked, crooked. Whole numbers, so that arrows made alike stack. */
    public static final int TRUE = 0;
    public static final int CROOKED = 2;

    /** How the score of a truing tells in the arrow. */
    public static int grade(final double score) {
        if (score >= 0.999) return TRUE;
        return score >= 0.75 ? 1 : CROOKED;
    }

    /** The same arrow made so crookedly: it strays the more. */
    public Flight made(final int crooked) {
        return switch (crooked) {
            case TRUE -> this;
            case 1 -> new Flight(damage, speed, spread * 1.75, lasts);
            default -> new Flight(damage, speed, spread * 3, lasts);
        };
    }

    /** Whether this very arrow breaks in a wall. Its own ID decides, so it stays decided however often it hits one. */
    public boolean breaks(final long id) {
        return (id & 0xFFFF) / 65536.0 >= lasts;
    }
}
