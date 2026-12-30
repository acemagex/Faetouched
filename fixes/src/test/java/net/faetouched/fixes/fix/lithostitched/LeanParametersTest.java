package net.faetouched.fixes.fix.lithostitched;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import com.mojang.datafixers.util.Either;
import net.minecraft.util.InclusiveRange;
import net.minecraft.world.level.biome.Climate;
import org.junit.jupiter.api.Test;

/** {@link LeanParameters} against a copy of what {@code ParameterMap.matches} does, step by step, on random injectors. */
class LeanParametersTest {

    /** Lithostitched's {@code ClimateParameter}: its values in its order, each with its getter. */
    private enum Parameter {
        CONTINENTALNESS(Climate.TargetPoint::continentalness), EROSION(Climate.TargetPoint::erosion),
        WEIRDNESS(Climate.TargetPoint::weirdness), HUMIDITY(Climate.TargetPoint::humidity),
        TEMPERATURE(Climate.TargetPoint::temperature), DEPTH(Climate.TargetPoint::depth);

        final Function<Climate.TargetPoint, Long> getter;

        Parameter(Function<Climate.TargetPoint, Long> getter) {
            this.getter = getter;
        }
    }

    /** A noise: its value at a place depends on both and nothing else. */
    private record Noise(int seed) {
        double at(int place) {
            final int n = seed * 31 + place * 17;
            return switch (Math.floorMod(n, 23)) {
                case 0 -> Double.NaN;
                case 1 -> -0.0D;
                case 2 -> 0.0D;
                case 3 -> 0.5D;
                default -> Math.sin(n);
            };
        }
    }

    private static final double[] EDGES = {-0.0D, 0.0D, 0.5D, -0.5D, 1.0D, -1.0D, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};

    /** The original, as its bytecode reads (1.8.1): map order, boxes, and the HashMap memo. */
    private static boolean original(Map<Either<Parameter, Noise>, InclusiveRange<Double>> parameters, int place,
            Climate.TargetPoint target, HashMap<Noise, Double> densities) {
        for (Map.Entry<Either<Parameter, Noise>, InclusiveRange<Double>> entry : parameters.entrySet()) {
            final double value = entry.getKey().map(p -> p.getter.apply(target) / 10000.0D,
                    f -> densities.computeIfAbsent(f, g -> f.at(place)));
            if (!entry.getValue().isValueInRange(value)) {
                return false;
            }
        }
        return true;
    }

    private static InclusiveRange<Double> range(Random random, boolean wide) {
        final double a = random.nextInt(4) == 0 ? EDGES[random.nextInt(EDGES.length)] : random.nextInt(-40, 41) / 20.0D;
        final double b = random.nextInt(4) == 0 ? EDGES[random.nextInt(EDGES.length)] : wide ? 3.0D : random.nextInt(-40, 41) / 20.0D;
        return Double.compare(a, b) <= 0 ? new InclusiveRange<>(a, b) : new InclusiveRange<>(b, a);
    }

    private static long climate(Random random) {
        // Also the numbers that sit exactly on a range's edge, and ones too large for a double's whole part.
        return switch (random.nextInt(8)) {
            case 0 -> 0L;
            case 1 -> random.nextInt(-40, 41) * 500L;
            case 2 -> random.nextLong();
            default -> random.nextInt(-20000, 20001);
        };
    }

    @Test
    void answersAreTheOriginalsOnRandomInjectors() {
        final Random random = new Random(381);
        int yes = 0;
        int byNoise = 0;
        for (int n = 0; n < 60_000; n++) {
            final Map<Either<Parameter, Noise>, InclusiveRange<Double>> parameters = new HashMap<>();
            for (Parameter p : Parameter.values()) {
                if (random.nextInt(3) == 0) {
                    parameters.put(Either.left(p), range(random, random.nextInt(4) > 0));
                }
            }
            for (int i = random.nextInt(4); i > 0; i--) {
                parameters.put(Either.right(new Noise(random.nextInt(50))), range(random, random.nextBoolean()));
            }
            final LeanParameters<Noise, Integer> lean = LeanParameters.of(parameters.entrySet(), p -> p.getter, Noise::at);
            assertNotNull(lean);
            final HashMap<Noise, Double> densities = new HashMap<>();
            final IdentityMemo<Noise> memo = new IdentityMemo<>(false);
            final int place = random.nextInt(1000);
            for (int again = 0; again < 2; again++) { // the second time from the memo
                final Climate.TargetPoint target = new Climate.TargetPoint(climate(random), climate(random), climate(random),
                        climate(random), climate(random), climate(random));
                final boolean theirs = original(parameters, place, target, densities);
                assertEquals(theirs, lean.matches(place, target, memo), () -> parameters + " at " + place + " in " + target);
                yes += theirs ? 1 : 0;
                byNoise += theirs && !densities.isEmpty() ? 1 : 0;
            }
        }
        // Without enough of both answers, the comparison would say little.
        assertTrue(yes > 10_000 && yes < 110_000, "injectors that held: " + yes);
        assertTrue(byNoise > 3_000, "injectors that held and asked a noise: " + byNoise);
    }

    @Test
    void aRangeIsReadAsTheGameReadsIt() {
        for (double min : EDGES) {
            for (double max : EDGES) {
                if (Double.compare(min, max) > 0) {
                    continue;
                }
                final InclusiveRange<Double> range = new InclusiveRange<>(min, max);
                for (double value : EDGES) {
                    assertEquals(range.isValueInRange(value), LeanParameters.inRange(value, min, max), value + " in " + range);
                }
            }
        }
    }

    @Test
    void eachClimateValueIsFoundByAsking() {
        assertEquals(0, LeanParameters.climateIndex(Climate.TargetPoint::temperature));
        assertEquals(1, LeanParameters.climateIndex(Climate.TargetPoint::humidity));
        assertEquals(2, LeanParameters.climateIndex(Climate.TargetPoint::continentalness));
        assertEquals(3, LeanParameters.climateIndex(Climate.TargetPoint::erosion));
        assertEquals(4, LeanParameters.climateIndex(Climate.TargetPoint::depth));
        assertEquals(5, LeanParameters.climateIndex(Climate.TargetPoint::weirdness));
    }

    @Test
    void aConditionThatReadsSomethingElseLeavesTheMapToLithostitched() {
        assertEquals(-1, LeanParameters.climateIndex(target -> target.depth() * 10));
        assertEquals(-1, LeanParameters.climateIndex(target -> null));
        final List<Map.Entry<Either<Parameter, Noise>, InclusiveRange<Double>>> entries = new ArrayList<>();
        entries.add(new AbstractMap.SimpleEntry<>(Either.left(Parameter.DEPTH), new InclusiveRange<>(0.0D, 1.0D)));
        assertNull(LeanParameters.of(entries, p -> target -> 77L, Noise::at));
    }

    @Test
    void noNoiseIsReadWhereTheClimateAlreadySaysNo() {
        final AtomicInteger read = new AtomicInteger();
        final List<Map.Entry<Either<Parameter, Noise>, InclusiveRange<Double>>> entries = new ArrayList<>();
        entries.add(new AbstractMap.SimpleEntry<>(Either.right(new Noise(1)), new InclusiveRange<>(-9.0D, 9.0D)));
        entries.add(new AbstractMap.SimpleEntry<>(Either.left(Parameter.DEPTH), new InclusiveRange<>(0.5D, 1.0D)));
        final LeanParameters<Noise, Integer> lean = LeanParameters.of(entries, p -> p.getter, (noise, place) -> {
            read.incrementAndGet();
            return 0.0D;
        });
        final IdentityMemo<Noise> memo = new IdentityMemo<>(false);
        assertFalse(lean.matches(0, new Climate.TargetPoint(0, 0, 0, 0, 4999, 0), memo));
        assertEquals(0, read.get());
        assertTrue(lean.matches(0, new Climate.TargetPoint(0, 0, 0, 0, 5000, 0), memo));
        assertTrue(lean.matches(0, new Climate.TargetPoint(0, 0, 0, 0, 10000, 0), memo));
        assertEquals(1, read.get(), "the memo keeps the first reading");
    }

    @Test
    void aRegionIsComparedAsLithostitchedDoes() {
        assertTrue(LeanLookup.inRegion(Optional.empty(), "any"));
        assertTrue(LeanLookup.inRegion(Optional.of("north"), "north"));
        assertFalse(LeanLookup.inRegion(Optional.of("north"), "south"));
        assertThrows(NullPointerException.class, () -> LeanLookup.inRegion(Optional.empty(), null));
    }
}
