package dev.acemagex.heddle.client.effect;

/**
 * How many sprites the layered effects may have together, how many they have, and what they cost. The cost is this
 * thread's own time, moving and writing out the sprites; what the graphics card spends is not in it. Client thread only.
 * Internal.
 */
public final class EffectBudget {

    /** A clock for one thing: how long its sprites took. */
    static final class Meter {
        long tickNanos;
        long drawNanos;
        int most;

        void clear() {
            tickNanos = 0;
            drawNanos = 0;
            most = 0;
        }
    }

    /** Where thinning begins, as a share of the cap. */
    private static final float EASY = 0.75F;
    private static final double NEAR = 48;
    private static final double FAR = 96;

    private EffectBudget() {
    }

    /**
     * What each emitter of a moment may have, of the most that all may have together: its own most where that is less than an
     * equal share, and what it leaves goes to the others.
     */
    public static int[] shares(final int most, final int[] own) {
        final int[] out = new int[own.length];
        final Integer[] smallestFirst = java.util.stream.IntStream.range(0, own.length).boxed().sorted(java.util.Comparator.comparingInt(i -> own[i])).toArray(Integer[]::new);
        int left = Math.max(0, most);
        for (int k = 0; k < own.length; k++) {
            final int i = smallestFirst[k];
            out[i] = Math.min(Math.max(0, own[i]), left / (own.length - k));
            left -= out[i];
        }
        return out;
    }

    /**
     * The share of its sprites a layer may let go now, 0 to 1: fewer as the cap comes near, for the game's own particle
     * setting, and far away.
     *
     * @param setting 0 all, 1 decreased, 2 minimal
     */
    static float share(final int live, final int cap, final int setting, final double distance) {
        if (cap <= 0 || live >= cap || distance > FAR) return 0;
        final float full = live / (float) cap;
        final float room = full <= EASY ? 1 : (1 - full) / (1 - EASY);
        final float asked = setting <= 0 ? 1 : setting == 1 ? 0.5F : 0.2F;
        return room * asked * (distance > NEAR ? 0.5F : 1);
    }
}
