package net.faetouched.fixes.fix.lithostitched;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

import com.mojang.datafixers.util.Either;
import org.junit.jupiter.api.Test;

/**
 * {@link ParameterOrder} without the game: keys stand in for Lithostitched's {@code Either}s (a
 * climate parameter with its enum ordinal, or a density function) and, like them, hash by identity,
 * so a {@code HashMap}'s walk order changes from one "launch" (a fresh set of key objects) to the
 * next.
 */
class ParameterOrderTest {

    /** A parameter map key; no equals or hashCode of its own, so it hashes by identity like an enum constant. */
    static final class Key {
        final String name;
        final int climateOrdinal; // -1 for a density function

        Key(String name, int climateOrdinal) {
            this.name = name;
            this.climateOrdinal = climateOrdinal;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    static final ToIntFunction<Key> RANK = k -> k.climateOrdinal >= 0 ? k.climateOrdinal : Integer.MAX_VALUE;

    /** One injector's parameters as its file lists them: the pack's pool files name dist, pick, continentalness, depth. */
    static LinkedHashMap<Key, Object> poolInjector() {
        final LinkedHashMap<Key, Object> decoded = new LinkedHashMap<>();
        decoded.put(new Key("faetouched:pool/dist", -1), new Object());
        decoded.put(new Key("faetouched:pool/pick", -1), new Object());
        decoded.put(new Key("continentalness", 0), new Object()); // CONTINENTALNESS is ordinal 0 in 1.8.1
        decoded.put(new Key("depth", 5), new Object()); // DEPTH is ordinal 5
        return decoded;
    }

    static List<String> names(List<Key> keys) {
        final List<String> out = new ArrayList<>();
        for (Key k : keys) {
            out.add(k.name);
        }
        return out;
    }

    @Test
    void climateParametersComeFirstByEnumOrderThenDensityFunctionsInFileOrder() {
        final LinkedHashMap<Key, Object> decoded = poolInjector();
        final ParameterOrder.Ordered<Key, Object> ordered = ParameterOrder.order(decoded.entrySet(), RANK, new HashMap<>(decoded));
        assertNotNull(ordered);
        assertEquals(List.of("continentalness", "depth", "faetouched:pool/dist", "faetouched:pool/pick"), names(ordered.keys()));
        // The entries carry the very same value objects as the map.
        for (Map.Entry<Key, Object> e : ordered) {
            assertTrue(decoded.get(e.getKey()) == e.getValue());
        }
    }

    @Test
    void theOrderNeverDependsOnHashCodes() {
        final Set<List<String>> hashOrders = new HashSet<>();
        final Set<List<String>> fixedOrders = new HashSet<>();
        for (int launch = 0; launch < 300; launch++) {
            final LinkedHashMap<Key, Object> decoded = poolInjector(); // fresh key objects: new identity hashes
            final HashMap<Key, Object> live = new HashMap<>(decoded);
            hashOrders.add(names(new ArrayList<>(live.keySet())));
            fixedOrders.add(names(ParameterOrder.order(decoded.entrySet(), RANK, live).keys()));
        }
        // Control: Lithostitched's order (the HashMap's) does change between launches...
        assertTrue(hashOrders.size() > 1, "the HashMap's walk order should vary with identity hashes");
        // ...and the fixed order does not.
        assertEquals(1, fixedOrders.size());
    }

    /** {@code ParameterMap.matches}'s loop: false at the first entry out of range, counting density functions computed. */
    static boolean matches(Iterable<Map.Entry<Key, Object>> entries, Predicate<Key> inRange, int[] densitiesComputed) {
        for (Map.Entry<Key, Object> e : entries) {
            if (e.getKey().climateOrdinal < 0) {
                densitiesComputed[0]++;
            }
            if (!inRange.test(e.getKey())) {
                return false;
            }
        }
        return true;
    }

    @Test
    void theAnswerIsTheSameInEitherOrderAndAFailingClimateParameterSkipsEveryDensityFunction() {
        final Random random = new Random(1111);
        int climateFailures = 0;
        for (int trial = 0; trial < 20_000; trial++) {
            final LinkedHashMap<Key, Object> decoded = new LinkedHashMap<>();
            final int climates = random.nextInt(4);
            final int densities = random.nextInt(4);
            for (int i = 0; i < climates; i++) {
                decoded.put(new Key("climate" + i, random.nextInt(6)), new Object());
            }
            for (int i = 0; i < densities; i++) {
                decoded.put(new Key("density" + i, -1), new Object());
            }
            final IdentityHashMap<Key, Boolean> pass = new IdentityHashMap<>();
            boolean anyClimateFails = false;
            for (Key k : decoded.keySet()) {
                final boolean p = random.nextInt(4) != 0;
                pass.put(k, p);
                anyClimateFails |= k.climateOrdinal >= 0 && !p;
            }
            final HashMap<Key, Object> live = new HashMap<>(decoded);
            final ParameterOrder.Ordered<Key, Object> ordered = ParameterOrder.order(decoded.entrySet(), RANK, live);
            final int[] hashCount = new int[1];
            final int[] fixedCount = new int[1];
            final boolean theirs = matches(live.entrySet(), pass::get, hashCount);
            final boolean ours = matches(ordered, pass::get, fixedCount);
            assertEquals(theirs, ours, "trial " + trial);
            if (anyClimateFails) {
                climateFailures++;
                assertEquals(0, fixedCount[0], "trial " + trial + ": a density function was computed before a failing climate parameter");
            }
        }
        assertTrue(climateFailures > 1000, "the trials should include many failing climate parameters");
    }

    @Test
    void entriesThatAreNotTheMapsAreRefused() {
        final LinkedHashMap<Key, Object> decoded = poolInjector();
        final HashMap<Key, Object> missing = new HashMap<>(decoded);
        missing.remove(decoded.keySet().iterator().next());
        assertNull(ParameterOrder.order(decoded.entrySet(), RANK, missing));

        final HashMap<Key, Object> extra = new HashMap<>(decoded);
        extra.put(new Key("weirdness", 2), new Object());
        assertNull(ParameterOrder.order(decoded.entrySet(), RANK, extra));

        final HashMap<Key, Object> otherValue = new HashMap<>(decoded);
        otherValue.put(decoded.keySet().iterator().next(), new Object()); // same key, another range object
        assertNull(ParameterOrder.order(decoded.entrySet(), RANK, otherValue));
    }

    @Test
    void aRebuiltMapKeepsTheOrderWithItsNewKeys() {
        final LinkedHashMap<Key, Object> decoded = poolInjector();
        final ParameterOrder.Ordered<Key, Object> before = ParameterOrder.order(decoded.entrySet(), RANK, new HashMap<>(decoded));

        // mapAll: every density-function key replaced by a new object, climate keys kept (Either.mapRight).
        final IdentityHashMap<Key, Key> remap = new IdentityHashMap<>();
        final HashMap<Key, Object> rebuilt = new HashMap<>();
        for (Map.Entry<Key, Object> e : decoded.entrySet()) {
            final Key k = e.getKey();
            final Key mapped = k.climateOrdinal >= 0 ? k : new Key(k.name + "'", -1);
            remap.put(k, mapped);
            rebuilt.put(mapped, e.getValue());
        }
        final ParameterOrder.Ordered<Key, Object> after = ParameterOrder.remapped(before, remap::get, RANK, rebuilt);
        assertNotNull(after);
        assertEquals(List.of("continentalness", "depth", "faetouched:pool/dist'", "faetouched:pool/pick'"), names(after.keys()));
        for (Map.Entry<Key, Object> e : after) {
            assertTrue(rebuilt.get(e.getKey()) == e.getValue());
        }

        // Two density functions that become one key: the first keeps its place, as in the rebuilt map.
        final Key dist = decoded.keySet().stream().filter(k -> k.name.equals("faetouched:pool/dist")).findFirst().orElseThrow();
        final Key pick = decoded.keySet().stream().filter(k -> k.name.equals("faetouched:pool/pick")).findFirst().orElseThrow();
        final IdentityHashMap<Key, Key> merging = new IdentityHashMap<>(remap);
        merging.put(pick, remap.get(dist));
        final HashMap<Key, Object> merged = new HashMap<>(rebuilt);
        merged.remove(remap.get(pick));
        merged.put(remap.get(dist), decoded.get(pick)); // HashMap.put: the later value wins, the key stays
        final ParameterOrder.Ordered<Key, Object> one = ParameterOrder.remapped(before, merging::get, RANK, merged);
        assertNotNull(one);
        assertEquals(List.of("continentalness", "depth", "faetouched:pool/dist'"), names(one.keys()));
        assertTrue(one.iterator().next() != null && merged.get(remap.get(dist)) == decoded.get(pick));

        // A key with no replacement, or no order to start from, falls back to Lithostitched's order.
        assertNull(ParameterOrder.remapped(before, k -> null, RANK, rebuilt));
        assertNull(ParameterOrder.remapped(null, remap::get, RANK, rebuilt));
    }

    @Test
    void theOrderedPassSwitchesOnlyForItsBody() {
        assertTrue(ParameterOrder.useOrdered()); // verify mode is off in tests: always the fixed order
        assertTrue(ParameterOrder.inOrderedPass(ParameterOrder::useOrdered));
        assertTrue(ParameterOrder.useOrdered());
        // enter and exit nest: the inner exit puts back what the inner enter found.
        final boolean outer = ParameterOrder.enterOrderedPass();
        final boolean inner = ParameterOrder.enterOrderedPass();
        assertTrue(inner, "inside an ordered pass the switch is already on");
        ParameterOrder.exitOrderedPass(inner);
        ParameterOrder.exitOrderedPass(outer);
        assertTrue(!outer, "outside any pass the switch is off");
    }

    @Test
    void verifiedCountsAgreementsAndDifferences() {
        final long checks = ParameterOrder.VERIFIED.checks();
        final long mismatches = ParameterOrder.VERIFIED.mismatches();
        ParameterOrder.verified(true, true, 1, 2, 3);
        ParameterOrder.verified(false, false, 1, 2, 3);
        assertEquals(checks + 2, ParameterOrder.VERIFIED.checks());
        assertEquals(mismatches, ParameterOrder.VERIFIED.mismatches());
        ParameterOrder.verified(true, false, 1, 2, 3); // a control: a difference must be counted
        assertEquals(mismatches + 1, ParameterOrder.VERIFIED.mismatches());
    }

    /** Stands in for Lithostitched's {@code ClimateParameter}, with the same constants in the same order (1.8.1). */
    enum Climate { CONTINENTALNESS, EROSION, WEIRDNESS, HUMIDITY, TEMPERATURE, DEPTH }

    /** A density function stand-in: no equals or hashCode of its own, so, like the real keys, it hashes by identity. */
    static final class Density {
        final String name;

        Density(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    static String keyName(Either<Climate, Density> key) {
        return key.map(Enum::name, d -> d.name);
    }

    @Test
    void theRealRankOnDfuEithersPutsClimateParametersFirstByEnumOrder() {
        assertEquals(0, ParameterOrder.rank(Either.<Climate, Density>left(Climate.CONTINENTALNESS)));
        assertEquals(5, ParameterOrder.rank(Either.<Climate, Density>left(Climate.DEPTH)));
        assertEquals(Integer.MAX_VALUE, ParameterOrder.rank(Either.<Climate, Density>right(new Density("d"))));

        // A file that lists density functions first and the climate parameters out of enum order.
        final LinkedHashMap<Either<Climate, Density>, Object> decoded = new LinkedHashMap<>();
        decoded.put(Either.right(new Density("faetouched:pool/dist")), new Object());
        decoded.put(Either.left(Climate.DEPTH), new Object());
        decoded.put(Either.right(new Density("faetouched:pool/pick")), new Object());
        decoded.put(Either.left(Climate.CONTINENTALNESS), new Object());
        final HashMap<Either<Climate, Density>, Object> live = new HashMap<>(decoded);
        final ParameterOrder.Ordered<Either<Climate, Density>, Object> ordered = ParameterOrder.orderParameters(decoded, live);
        assertNotNull(ordered);
        final List<String> names = new ArrayList<>();
        for (Either<Climate, Density> k : ordered.keys()) {
            names.add(keyName(k));
        }
        assertEquals(List.of("CONTINENTALNESS", "DEPTH", "faetouched:pool/dist", "faetouched:pool/pick"), names);

        // mapAll: density keys replaced, climate keys kept; the order follows the old keys.
        final IdentityHashMap<Either<Climate, Density>, Either<Climate, Density>> remap = new IdentityHashMap<>();
        final HashMap<Either<Climate, Density>, Object> rebuilt = new HashMap<>();
        for (Map.Entry<Either<Climate, Density>, Object> e : decoded.entrySet()) {
            final Either<Climate, Density> mapped = e.getKey().mapRight(d -> new Density(d.name + "'"));
            remap.put(e.getKey(), mapped);
            rebuilt.put(mapped, e.getValue());
        }
        final ParameterOrder.Ordered<Either<Climate, Density>, Object> after = ParameterOrder.remappedParameters(ordered, remap, rebuilt);
        assertNotNull(after);
        final List<String> afterNames = new ArrayList<>();
        for (Either<Climate, Density> k : after.keys()) {
            afterNames.add(keyName(k));
        }
        assertEquals(List.of("CONTINENTALNESS", "DEPTH", "faetouched:pool/dist'", "faetouched:pool/pick'"), afterNames);
        // No remap at all (mapAll's HEAD never ran) keeps Lithostitched's order.
        assertNull(ParameterOrder.remappedParameters(ordered, null, rebuilt));
    }
}
