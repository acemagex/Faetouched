package net.faetouched.fixes.fix.lithostitched;

import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.ToIntFunction;

import com.mojang.datafixers.util.Either;
import dev.worldgen.lithostitched.api.worldgen.biomeinjector.BiomeInjector;
import net.faetouched.fixes.core.FixSwitches;
import net.faetouched.fixes.core.VerifyCounter;
import net.minecraft.util.InclusiveRange;
import net.minecraft.world.level.levelgen.DensityFunction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Fix {@code litho_parameter_order}: the order in which Lithostitched tests a biome injector's
 * parameters, made fixed and cheapest-first.
 *
 * <p>Lithostitched 1.8.1's {@code ParameterMap} keeps an injector's parameters (climate parameters
 * and density functions, each with a range) in a {@code HashMap} and {@code matches} walks it in
 * that map's order, returning false at the first value out of range. The keys hash by identity (an
 * enum constant for a climate parameter; a record tree reaching identity-hashed objects for a
 * density function), so the walk order is drawn anew at every launch. When a density function
 * comes first, every biome lookup computes it (and hashes it for the per-lookup memo) even where a
 * climate parameter would have failed at once: launches of the same world ran at about 3.0, 3.6-4.3
 * or 5.0-5.5 chunks per CPU second by that draw (B-109's analyst, 2026-12-03).
 *
 * <p>This class orders the entries once, when the map is built and when it is rebuilt: climate
 * parameters first, by their enum order (reading one is a field read on a target point already
 * computed), then density functions in the order the injector's file lists them (the decoded map
 * keeps file order). Equal ranks keep their source order, so the order depends only on the files,
 * never on hash codes. {@code matches} then walks these entries instead of the map's.
 *
 * <p>Why the answer cannot change: {@code matches} is an AND of one range test per entry, stopping
 * at the first false; each test reads a target point or a density function's value, and the only
 * thing it writes is the per-lookup memo, which stores values that do not depend on the order they
 * were asked in. An AND of the same terms is the same in any order. The ordered entries are checked
 * against the live map when built (same size, every key mapping to the very same range object), and
 * a map that fails the check keeps Lithostitched's own order.
 */
public final class ParameterOrder {

    public static final String FIX_ID = "litho_parameter_order";

    /** Verify mode: {@code matches} runs in Lithostitched's order and decides; the fixed order is run too and compared. */
    public static final boolean VERIFY = FixSwitches.verify(FIX_ID);
    public static final VerifyCounter VERIFIED = new VerifyCounter(FIX_ID);

    private static final Logger LOG = LoggerFactory.getLogger("faetouched_fixes");
    private static final ThreadLocal<boolean[]> ORDERED_PASS = ThreadLocal.withInitial(() -> new boolean[1]);
    private static volatile boolean warned;

    private ParameterOrder() {
    }

    /** A map that knows its fixed order, for whoever walks its conditions another way ({@link LeanLookup}). */
    public interface Holder {

        /** The entries in the fixed order, or null when the map keeps Lithostitched's. */
        Ordered<Either<BiomeInjector.ClimateParameter, DensityFunction>, InclusiveRange<Double>> faetouched_fixes$ordered();
    }

    /** Whether {@code matches}, now, walks the fixed order: always, except in verify mode outside the ordered pass. */
    public static boolean useOrdered() {
        return !VERIFY || ORDERED_PASS.get()[0];
    }

    /** Runs {@code body} with the fixed order switched on for this thread (verify mode's second pass). */
    public static boolean inOrderedPass(BooleanSupplier body) {
        final boolean before = enterOrderedPass();
        try {
            return body.getAsBoolean();
        } finally {
            exitOrderedPass(before);
        }
    }

    /** Switches the fixed order on for this thread; returns what it was, for {@link #exitOrderedPass}. */
    public static boolean enterOrderedPass() {
        final boolean[] flag = ORDERED_PASS.get();
        final boolean before = flag[0];
        flag[0] = true;
        return before;
    }

    /** Puts this thread's switch back to what {@link #enterOrderedPass} returned. */
    public static void exitOrderedPass(boolean before) {
        ORDERED_PASS.get()[0] = before;
    }

    /** Verify mode: records one comparison of {@code matches}' answers at a block position. */
    public static void verified(boolean ours, boolean theirs, int x, int y, int z) {
        VERIFIED.check(ours == theirs, () -> "matches at " + x + " " + y + " " + z + ": fixed order " + ours + ", Lithostitched's " + theirs);
    }

    /**
     * A parameter key's place: a climate parameter ({@code Either.left}) by its enum ordinal, a density function
     * ({@code Either.right}) after every climate parameter. Equal ranks keep their source order.
     */
    public static <E extends Enum<E>, D> int rank(Either<E, D> key) {
        final Optional<E> climate = key.left();
        return climate.isPresent() ? climate.get().ordinal() : Integer.MAX_VALUE;
    }

    /** {@link #order} for a {@code ParameterMap}: the decoded map's entries (file order) ranked by {@link #rank}. */
    public static <E extends Enum<E>, D, V> Ordered<Either<E, D>, V> orderParameters(Map<Either<E, D>, V> decoded, Map<Either<E, D>, V> live) {
        return order(decoded.entrySet(), ParameterOrder::rank, live);
    }

    /** {@link #remapped} for a {@code ParameterMap} after {@code mapAll}, with the old-to-new keys {@code mapAll} made. */
    public static <E extends Enum<E>, D, V> Ordered<Either<E, D>, V> remappedParameters(Ordered<Either<E, D>, V> old,
            Map<Either<E, D>, Either<E, D>> remap, Map<Either<E, D>, V> live) {
        if (remap == null) {
            warnOnce();
            return null;
        }
        return remapped(old, remap::get, ParameterOrder::rank, live);
    }

    /**
     * The entries of {@code source}, stably sorted by {@code rank} (lowest first), or null when they
     * are not exactly the entries of {@code live}.
     */
    public static <K, V> Ordered<K, V> order(Iterable<? extends Map.Entry<K, V>> source, ToIntFunction<? super K> rank, Map<K, V> live) {
        final List<Map.Entry<K, V>> entries = new ArrayList<>();
        for (Map.Entry<K, V> e : source) {
            entries.add(new AbstractMap.SimpleImmutableEntry<>(e.getKey(), e.getValue()));
        }
        entries.sort((a, b) -> Integer.compare(rank.applyAsInt(a.getKey()), rank.applyAsInt(b.getKey()))); // List.sort is stable
        if (!sameEntries(entries, live)) {
            warnOnce();
            return null;
        }
        @SuppressWarnings("unchecked")
        final Map.Entry<K, V>[] array = entries.toArray(new Map.Entry[0]);
        return new Ordered<>(array);
    }

    /**
     * After the map was rebuilt with every key replaced ({@code ParameterMap.mapAll}): the old order
     * with each key replaced by {@code remap}'s answer and each value read from {@code live}, the
     * first of any keys that became equal keeping its place; null when {@code old} is null, a key has
     * no replacement, or the result is not exactly {@code live}'s entries.
     */
    public static <K, V> Ordered<K, V> remapped(Ordered<K, V> old, Function<K, K> remap, ToIntFunction<? super K> rank, Map<K, V> live) {
        if (old == null) {
            return null;
        }
        final LinkedHashMap<K, V> next = new LinkedHashMap<>();
        for (Map.Entry<K, V> e : old.entries) {
            final K key = remap.apply(e.getKey());
            if (key == null) {
                warnOnce();
                return null;
            }
            next.putIfAbsent(key, live.get(key));
        }
        return order(next.entrySet(), rank, live);
    }

    private static <K, V> boolean sameEntries(List<Map.Entry<K, V>> entries, Map<K, V> live) {
        if (entries.size() != live.size()) {
            return false;
        }
        for (Map.Entry<K, V> e : entries) {
            final V value = live.get(e.getKey());
            if (value == null || value != e.getValue()) {
                return false;
            }
        }
        return true;
    }

    private static void warnOnce() {
        if (!warned) {
            warned = true;
            LOG.warn("Fix {}: a parameter map's entries could not be matched to their order; that map keeps Lithostitched's order", FIX_ID);
        }
    }

    /**
     * A fixed-order, read-only view of a parameter map's entries, handed to {@code matches} in place
     * of the map's own {@code entrySet()}. Immutable once built, so any thread may walk it.
     */
    public static final class Ordered<K, V> extends AbstractSet<Map.Entry<K, V>> {

        private final Map.Entry<K, V>[] entries;

        Ordered(Map.Entry<K, V>[] entries) {
            this.entries = entries;
        }

        @Override
        public Iterator<Map.Entry<K, V>> iterator() {
            return new Iterator<>() {
                private int next;

                @Override
                public boolean hasNext() {
                    return next < entries.length;
                }

                @Override
                public Map.Entry<K, V> next() {
                    if (next >= entries.length) {
                        throw new NoSuchElementException();
                    }
                    return entries[next++];
                }
            };
        }

        @Override
        public int size() {
            return entries.length;
        }

        /** The keys in walk order (for tests and log lines). */
        public List<K> keys() {
            final List<K> out = new ArrayList<>(entries.length);
            for (Map.Entry<K, V> e : entries) {
                out.add(e.getKey());
            }
            return out;
        }
    }
}
