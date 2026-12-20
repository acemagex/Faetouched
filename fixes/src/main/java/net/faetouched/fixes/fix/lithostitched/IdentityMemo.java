package net.faetouched.fixes.fix.lithostitched;

import java.util.HashMap;
import java.util.function.Function;

import net.faetouched.fixes.core.FixSwitches;
import net.faetouched.fixes.core.VerifyCounter;

/**
 * Fix {@code litho_density_memo}: the per-lookup memo of Lithostitched's biome injectors, keyed by
 * identity instead of by {@code hashCode} and {@code equals}.
 *
 * <p>{@code InjectorBiomeSource.getNoiseBiome} makes one {@code HashMap<DensityFunction, Double>}
 * per biome lookup and hands it to every injector's conditions, which read it only through
 * {@code computeIfAbsent(function, compute)}, so each density function is computed once per lookup.
 * The keys are record trees (a holder around the function's whole definition), and a record's
 * {@code hashCode} walks the tree on every call: with this pack's 129 force-placement injectors
 * that hashing was 18.7% of worldgen worker time in the profile of 2026-12-03, as much as computing
 * the functions.
 *
 * <p>This map answers {@code computeIfAbsent} from a short array searched by {@code ==}. The value
 * for a key is still whatever the caller's function computes for it, so answers are the same as
 * long as a density function is deterministic for one position (which the original memo already
 * assumes); two equal but distinct keys are each computed, where the original computed one. It is
 * only ever used through {@code computeIfAbsent}: the inherited map stays empty unless verify mode
 * fills it, so no other method of it may be relied on.
 *
 * @param <K> the key type ({@code DensityFunction} in the game; generic so tests need no game classes)
 */
public final class IdentityMemo<K> extends HashMap<K, Double> {

    public static final String FIX_ID = "litho_density_memo";

    /** Verify mode: also run the original {@code HashMap.computeIfAbsent}, compare, and answer with the original's value. */
    public static final boolean VERIFY = FixSwitches.verify(FIX_ID);
    public static final VerifyCounter VERIFIED = new VerifyCounter(FIX_ID);

    private static final long serialVersionUID = 1L;

    private final boolean verify;
    private transient Object[] keys = new Object[8];
    private transient Double[] values = new Double[8];
    private transient int count;

    public IdentityMemo() {
        this(VERIFY);
    }

    IdentityMemo(boolean verify) {
        this.verify = verify;
    }

    @Override
    public Double computeIfAbsent(K key, Function<? super K, ? extends Double> compute) {
        final Double ours = identityComputeIfAbsent(key, compute);
        if (verify) {
            // Verify mode: the original still decides; ours is only compared with it.
            final Double original = super.computeIfAbsent(key, compute);
            VERIFIED.check(sameBits(ours, original), () -> "density memo for " + key + ": ours " + ours + ", original " + original);
            return original;
        }
        return ours;
    }

    private Double identityComputeIfAbsent(K key, Function<? super K, ? extends Double> compute) {
        for (int i = 0; i < count; i++) {
            if (keys[i] == key) {
                return values[i];
            }
        }
        final Double value = compute.apply(key);
        if (value == null) {
            return null; // as HashMap.computeIfAbsent: nothing is stored
        }
        if (count == keys.length) {
            keys = java.util.Arrays.copyOf(keys, count * 2);
            values = java.util.Arrays.copyOf(values, count * 2);
        }
        keys[count] = key;
        values[count] = value;
        count++;
        return value;
    }

    private static boolean sameBits(Double a, Double b) {
        if (a == null || b == null) {
            return a == b;
        }
        return Double.doubleToRawLongBits(a) == Double.doubleToRawLongBits(b);
    }
}
