package dev.acemagex.wicket.flight;

/**
 * The least light of the castle's night without a shader pack, without the game. Under the open sky it is the moon's and blue, as in
 * the painted picture: there the game's own night is grey, and stone and clouds looked like another place. Where no sky is seen it is
 * faint and has hardly a colour, so that the rooms stay warm.
 */
public final class Moonlight {

    private static final double[] OUTSIDE = {0.29, 0.55, 1.7}, INSIDE = {0.1, 0.11, 0.16};

    private Moonlight() {
    }

    /**
     * It lifts the dark and leaves what is bright.
     *
     * @param had   how much red (0), green (1) or blue (2) there is already, 0 to 1
     * @param least what the castle's plan asks for, 0 to 1
     * @param sky   how much of the sky is seen, 0 to 15
     */
    public static double with(final double had, final int colour, final double least, final int sky) {
        final double open = Math.clamp(sky / 15.0, 0, 1), much = INSIDE[colour] + (OUTSIDE[colour] - INSIDE[colour]) * open;
        return had + Math.min(1, much * least) * (1 - Math.min(1, had));
    }
}
