package net.faetouched.fixes.core;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Counts the comparisons a fix makes in verify mode ({@link FixSwitches#verify}): how often its
 * answer was checked against the original's, and how often the two differed. The first few
 * differences are logged as errors as they happen; {@link #summary()} gives the totals, which the
 * mod logs when the server stops. Safe to call from any thread.
 */
public final class VerifyCounter {

    /** How many differences are logged in detail; the rest are only counted. */
    public static final int DETAILED = 10;

    private static final Logger LOG = LoggerFactory.getLogger("faetouched_fixes");
    private static final List<VerifyCounter> ALL = new CopyOnWriteArrayList<>();

    private final String fixId;
    private final LongAdder checks = new LongAdder();
    private final AtomicLong mismatches = new AtomicLong();
    private volatile Supplier<String> extra;

    public VerifyCounter(String fixId) {
        this.fixId = fixId;
        ALL.add(this);
    }

    /** Every counter made so far, in creation order. */
    public static List<VerifyCounter> all() {
        return List.copyOf(ALL);
    }

    /** Records one comparison of two doubles, equal only when their bits are. */
    public void check(double ours, double original, Supplier<String> where) {
        check(Double.doubleToRawLongBits(ours) == Double.doubleToRawLongBits(original),
                () -> where.get() + ": ours " + ours + ", original " + original);
    }

    /** Records one comparison; {@code detail} is only asked for when it failed. */
    public void check(boolean same, Supplier<String> detail) {
        checks.increment();
        if (!same) {
            final long n = mismatches.incrementAndGet();
            if (n <= DETAILED) {
                LOG.error("Fix {} verify MISMATCH {}: {}", fixId, n, detail.get());
            }
        }
    }

    public String fixId() {
        return fixId;
    }

    public long checks() {
        return checks.sum();
    }

    public long mismatches() {
        return mismatches.get();
    }

    /** Text the fix appends to its summary line (say, how large its worst difference was). */
    public void setExtra(Supplier<String> extra) {
        this.extra = extra;
    }

    /**
     * One line for the log: {@code Fix <id> verify: N checks, M mismatches}, then the fix's own extra text after
     * a semicolon if it set one.
     */
    public String summary() {
        final Supplier<String> more = extra;
        return "Fix " + fixId + " verify: " + checks() + " checks, " + mismatches() + " mismatches"
                + (more == null ? "" : "; " + more.get());
    }
}
