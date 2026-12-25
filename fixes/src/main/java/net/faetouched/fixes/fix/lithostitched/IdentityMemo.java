package net.faetouched.fixes.fix.lithostitched;

import java.util.Arrays;
import java.util.HashMap;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Function;

import net.faetouched.fixes.core.VerifyCounter;

/**
 * Fix {@code litho_lean_lookup}: the per-lookup memo of Lithostitched's biome injectors, keyed by
 * identity instead of by {@code hashCode} and {@code equals}.
 *
 * <p>{@code InjectorBiomeSource.getNoiseBiome} makes one {@code HashMap<DensityFunction, Double>}
 * per biome lookup and hands it to every injector's conditions, which read it only through
 * {@code computeIfAbsent(function, compute)}, so each density function is computed once per lookup.
 * The keys are record trees (a holder around the function's whole definition), and a record's
 * {@code hashCode} walks the tree on every call: with this pack's 129 force-placement injectors
 * that hashing was 18.7% of worldgen worker time in the profile of 2026-12-03, and 14.7% of all the
 * memory the game asked for over new land in the recording of 2026-12-25 (C2ME hashes a noise's
 * numbers through a fresh array).
 *
 * <p>This map finds a key in a short array by {@code ==}. The value for a key is still what the
 * function computes, so answers are the same as long as a density function is deterministic for one
 * position (which the original memo already assumes); two equal but distinct keys are each
 * computed, where the original computed one (verify mode counts how often). It is only ever used
 * through {@code computeIfAbsent} and {@link #value}: the inherited map stays empty unless verify
 * mode fills it, so no other method of it may be relied on.
 *
 * @param <K> the key type ({@code DensityFunction} in the game; generic so tests need no game classes)
 */
public final class IdentityMemo<K> extends HashMap<K, Double> {

    /** Verify mode: also run the original {@code HashMap.computeIfAbsent}, compare, and answer with the original's value. */
    public static final VerifyCounter VERIFIED = new VerifyCounter(LeanLookup.FIX_ID);

    private static final LongAdder COMPUTED = new LongAdder();
    private static final LongAdder COMPUTED_AGAIN = new LongAdder();
    private static final long serialVersionUID = 1L;
    private static final int ROOM = 4;

    static {
        VERIFIED.setExtra(() -> COMPUTED.sum() + " values computed, " + COMPUTED_AGAIN.sum()
                + " of them for a function equal to one already computed at that place");
    }

    private final boolean verify;
    // Made with the first value: most lookups are settled by climate alone and never need them.
    private transient Object[] keys;
    private transient double[] values;
    private transient int count;

    public IdentityMemo() {
        this(LeanLookup.VERIFY);
    }

    IdentityMemo(boolean verify) {
        super();
        this.verify = verify;
    }

    /** The value of {@code function} at {@code place}, read once per memo. */
    public <P> double value(K function, P place, LeanParameters.Reader<K, P> reader) {
        if (verify) {
            return computeIfAbsent(function, key -> reader.read(key, place));
        }
        final int found = find(function);
        if (found >= 0) {
            return values[found];
        }
        final double value = reader.read(function, place);
        store(function, value);
        return value;
    }

    @Override
    public Double computeIfAbsent(K key, Function<? super K, ? extends Double> compute) {
        if (!verify) {
            return identityComputeIfAbsent(key, compute);
        }
        // Verify mode: the original still decides; ours is only compared with it.
        if (find(key) < 0) {
            COMPUTED.increment();
            if (super.containsKey(key)) {
                COMPUTED_AGAIN.increment();
            }
        }
        final Double ours = identityComputeIfAbsent(key, compute);
        final Double original = super.computeIfAbsent(key, compute);
        VERIFIED.check(sameBits(ours, original), () -> "density memo for " + key + ": ours " + ours + ", original " + original);
        return original;
    }

    private Double identityComputeIfAbsent(K key, Function<? super K, ? extends Double> compute) {
        final int found = find(key);
        if (found >= 0) {
            return values[found];
        }
        final Double value = compute.apply(key);
        if (value != null) { // as HashMap.computeIfAbsent: a null isn't stored
            store(key, value);
        }
        return value;
    }

    private int find(K key) {
        for (int i = 0; i < count; i++) {
            if (keys[i] == key) {
                return i;
            }
        }
        return -1;
    }

    private void store(K key, double value) {
        if (keys == null) {
            keys = new Object[ROOM];
            values = new double[ROOM];
        } else if (count == keys.length) {
            keys = Arrays.copyOf(keys, count * 2);
            values = Arrays.copyOf(values, count * 2);
        }
        keys[count] = key;
        values[count] = value;
        count++;
    }

    private static boolean sameBits(Double a, Double b) {
        if (a == null || b == null) {
            return a == b;
        }
        return Double.doubleToRawLongBits(a) == Double.doubleToRawLongBits(b);
    }
}
