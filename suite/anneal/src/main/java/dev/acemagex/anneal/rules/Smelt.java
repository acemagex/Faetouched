package dev.acemagex.anneal.rules;

import java.util.List;

/**
 * What one kind of ore needs of the flame. Pure; no game.
 *
 * @param from  the heat from which its metal forms: where the last colour before burning begins
 * @param white the heat from which its metal burns
 * @param forms the ticks in the right colour a layer needs
 * @param burn  how long the metal bears burning, in ticks
 */
public record Smelt(double from, double white, int forms, Shaping.Limit burn) {

    /** For a metal that {@link #smeltable} says yes to. */
    public static Smelt of(final Metal metal, final int forms, final Shaping.Limit burn) {
        final int burns = burns(metal);
        return new Smelt(metal.bands().get(burns - 1).from(), metal.bands().get(burns).from(), forms, burn);
    }

    /** Whether a metal burns, and shows a colour above its coldest before it does: that is the one to hold. */
    public static boolean smeltable(final Metal metal) {
        return burns(metal) >= 2;
    }

    /** The place of the first colour it burns in; -1 for a metal that never does. */
    private static int burns(final Metal metal) {
        final List<Metal.Band> bands = metal.bands();
        for (int i = 0; i < bands.size(); i++) if (bands.get(i).burns()) return i;
        return -1;
    }

    /** A heat kept inside the colour that forms metal, a degree short of burning. */
    public double kept(final double degrees) {
        return Math.max(from, Math.min(degrees, white - 1));
    }

    /** From the word that a layer can be lost to the first pull that can take it. */
    public int grace() {
        return burn.most() - burn.warn();
    }
}
