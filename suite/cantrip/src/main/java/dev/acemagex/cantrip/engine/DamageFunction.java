package dev.acemagex.cantrip.engine;

/**
 * The damage function's arithmetic [contract 2.4 steps 4 and 5], in exact integers. <b>A hit is rounded once</b> (the
 * author's standard, 2026-12-16): its resistance and every percentage on it are applied together, then the one
 * {@link Rounding} rule the settings name is used (up by default, the reference game's; the author, 2026-12-12). The steps
 * around it (spared, the ledger, redirects, wards, the game's hurt, events) are the {@link Battle}'s.
 *
 * <p><b>Past 100%, a resistance heals</b> (the author, 2026-12-12): the same formula carried through, so 150% turns a
 * hit of 10 into a heal of 5. A heal rounds toward zero in either mode (3 at 150% heals 1) and meets no percentage.
 */
public final class DamageFunction {

    private DamageFunction() {
    }

    /** What a broken creature's resistance counts as [contract 2.13]: halved above 0, toward zero, so never left higher than
     *  half; doubled below 0, with no floor ("breaking an enemy halves all resistances/doubles weaknesses", the author). */
    public static int broken(final int resistance) {
        return resistance > 0 ? resistance / 2 : 2 * resistance;
    }

    /** Clamps a summed resistance to [floor, ceiling]. */
    public static int clamp(final int resistance, final int floor, final int ceiling) {
        return Math.max(floor, Math.min(ceiling, resistance));
    }

    /** What a hit heals for at a resistance past 100: raw × (r − 100) / 100, toward zero. 0 at 100 or less. */
    public static int heals(final int raw, final int clampedResistance) {
        return clampedResistance <= 100 ? 0 : (int) ((long) raw * (clampedResistance - 100) / 100L);
    }

    /** What a hit lands: raw × (100 − r) × (100 + Σ percent) / 10000, rounded once, never below 0. {@code r} is clamped
     *  already and at most 100; past it the hit is a heal ({@link #heals}). */
    public static int lands(final int raw, final int clampedResistance, final int percentSum, final Rounding rounding) {
        final long passes = Math.max(0, 100 - clampedResistance);
        final long percent = Math.max(0, 100 + percentSum);
        return (int) rounding.divide(raw * passes * percent, 10_000L);
    }
}
