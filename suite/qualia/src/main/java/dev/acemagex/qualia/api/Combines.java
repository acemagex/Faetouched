package dev.acemagex.qualia.api;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The built-in combine rules on stored numbers, for any ordered shape to reuse, and the one comparison a minimum share
 * is judged by. Each lands on stored numbers, rounding toward the lower number, in exact whole-number arithmetic.
 */
public final class Combines {

    public static final String WEIGHTED = "weighted";
    public static final String LOWEST = "lowest";
    public static final String HIGHEST = "highest";
    public static final String UNION = "union";
    public static final String SHARED = "shared";

    private Combines() {
    }

    /**
     * Whether {@code amount} is at least {@code minShare} percent of {@code total}: {@code amount * 100 >= minShare *
     * total}, exact past a {@code long}. A share of 0, or a total of 0, is always met.
     */
    public static boolean meetsShare(final long amount, final long total, final int minShare) {
        if (minShare <= 0 || total <= 0) return true;
        return BigInteger.valueOf(amount).multiply(BigInteger.valueOf(100)).compareTo(BigInteger.valueOf(minShare).multiply(BigInteger.valueOf(total))) >= 0;
    }

    /** The sum of the portions' amounts, exact (as a BigInteger when it would pass a long). */
    public static BigInteger total(final List<Portion> portions) {
        BigInteger t = BigInteger.ZERO;
        for (final Portion p : portions) t = t.add(BigInteger.valueOf(p.amount()));
        return t;
    }

    /** {@link #meetsShare(long, long, int)} on exact sums. */
    public static boolean meetsShare(final BigInteger amount, final BigInteger total, final int minShare) {
        if (minShare <= 0 || total.signum() <= 0) return true;
        return amount.multiply(BigInteger.valueOf(100)).compareTo(BigInteger.valueOf(minShare).multiply(total)) >= 0;
    }

    /**
     * The amount-weighted mean of the portions' values, rounded down once (toward the lower number, also below zero).
     * With every amount 0, the plain mean, rounded down.
     */
    public static int weighted(final List<Portion> portions) {
        requireSome(portions);
        BigInteger sum = BigInteger.ZERO;
        final BigInteger total = total(portions);
        if (total.signum() == 0) {
            for (final Portion p : portions) sum = sum.add(BigInteger.valueOf(p.value()));
            return floorDiv(sum, BigInteger.valueOf(portions.size()));
        }
        for (final Portion p : portions) sum = sum.add(BigInteger.valueOf(p.value()).multiply(BigInteger.valueOf(p.amount())));
        return floorDiv(sum, total);
    }

    /**
     * The lowest value, passing over values from the bottom while the amount at or below them is still under the
     * share of the total. So small low sides that together reach the share count, and there is always an answer.
     */
    public static int lowest(final List<Portion> portions, final int minShare) {
        return edge(portions, minShare, Comparator.comparingInt(Portion::value));
    }

    /** The highest value, as {@link #lowest} from the top. */
    public static int highest(final List<Portion> portions, final int minShare) {
        return edge(portions, minShare, Comparator.comparingInt(Portion::value).reversed());
    }

    private static int edge(final List<Portion> portions, final int minShare, final Comparator<Portion> order) {
        requireSome(portions);
        final List<Portion> sorted = new ArrayList<>(portions);
        sorted.sort(order);
        final BigInteger total = total(portions);
        BigInteger passed = BigInteger.ZERO;
        for (int i = 0; i < sorted.size(); i++) {
            passed = passed.add(BigInteger.valueOf(sorted.get(i).amount()));
            final boolean lastOfValue = i + 1 == sorted.size() || sorted.get(i + 1).value() != sorted.get(i).value();
            if (lastOfValue && meetsShare(passed, total, minShare)) return sorted.get(i).value();
        }
        return sorted.get(sorted.size() - 1).value();
    }

    private static int floorDiv(final BigInteger a, final BigInteger b) {
        final BigInteger[] qr = a.divideAndRemainder(b);
        BigInteger q = qr[0];
        if (qr[1].signum() != 0 && (qr[1].signum() != b.signum())) q = q.subtract(BigInteger.ONE);
        return q.intValueExact();
    }

    private static void requireSome(final List<Portion> portions) {
        if (portions.isEmpty()) throw new IllegalArgumentException("a combine needs at least one portion");
    }
}
