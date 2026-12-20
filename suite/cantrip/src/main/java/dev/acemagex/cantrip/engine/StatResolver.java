package dev.acemagex.cantrip.engine;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * The one rule for a stat [contract 2.3; sketch 6.1]: value = base × (100 + Σ percent) / 100 + Σ flat, rounded up to a
 * whole number for a whole stat (to 0.01 otherwise), then floored. Percent applies to the base only, before flat, so a
 * +50% and a +3 never compound; nothing multiplies anything else. Exact decimal arithmetic: every input is already
 * rounded to 0.01 when it is read ({@link #input}), so no binary noise reaches a ceiling.
 */
public final class StatResolver {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private StatResolver() {
    }

    public static BigDecimal value(final StatDef stat, final BigDecimal base, final BigDecimal percentSum, final BigDecimal flatSum) {
        final BigDecimal raw = base.multiply(HUNDRED.add(percentSum)).divide(HUNDRED, 10, RoundingMode.UNNECESSARY).add(flatSum);
        final BigDecimal rounded = stat.whole() ? raw.setScale(0, RoundingMode.CEILING) : raw.setScale(2, RoundingMode.HALF_UP);
        return stat.floor() == null || rounded.compareTo(stat.floor()) >= 0 ? rounded : stat.floor();
    }

    /** An input to the rule (a base, a percent, a flat, a quantity's value), rounded to 0.01. A non-finite double is
     *  the caller's to count; it reads as 0 here. */
    public static BigDecimal input(final double v) {
        if (!Double.isFinite(v)) return BigDecimal.ZERO;
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP);
    }
}
