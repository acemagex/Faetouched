package net.faetouched.fixes.fix.lithostitched;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.mojang.datafixers.util.Either;
import net.minecraft.util.InclusiveRange;
import net.minecraft.world.level.biome.Climate;

/**
 * Fix {@code litho_lean_lookup}: one biome injector's conditions as plain arrays, so testing them asks for no memory.
 *
 * <p>Lithostitched 1.8.1's {@code ParameterMap.matches} makes, for every condition it tests, two small functions, a
 * boxed {@code Long} or a hash of a whole tree of noise, and boxed doubles. Every biome lookup tests this pack's 129
 * force-placement injectors, and over new land that came to about 30% of all the memory the game asked for
 * (recording of 2026-12-25).
 *
 * <p>The answer is the same: an AND of one range test per condition, each made as {@link InclusiveRange} makes it
 * ({@code Double.compareTo}, so with its view of NaN and of the two zeros), on the same numbers. Climate conditions
 * come first, then the noise in the order given; the order of an AND can't change it ({@link ParameterOrder} has the
 * longer reason). Built once when the injector is read and once more when its noise is replaced; immutable.
 *
 * @param <F> the noise's type ({@code DensityFunction} in the game; generic so tests need no game registries)
 * @param <P> the place it is read at ({@code DensityFunction.FunctionContext})
 */
public final class LeanParameters<F, P> {

    /** Reads a noise at a place ({@code DensityFunction::compute} in the game). */
    @FunctionalInterface
    public interface Reader<F, P> {
        double read(F function, P place);
    }

    /** Six different numbers, so that which one a climate condition reads can be told from its answer. */
    private static final Climate.TargetPoint PROBE = new Climate.TargetPoint(1L, 2L, 3L, 4L, 5L, 6L);
    private static final int CLIMATE_VALUES = 6;

    private final int[] climate;
    private final double[] climateMin;
    private final double[] climateMax;
    private final Object[] functions;
    private final double[] functionMin;
    private final double[] functionMax;
    private final Reader<F, P> reader;

    private LeanParameters(List<Integer> climate, List<InclusiveRange<Double>> climateRanges, List<F> functions,
            List<InclusiveRange<Double>> functionRanges, Reader<F, P> reader) {
        this.climate = climate.stream().mapToInt(Integer::intValue).toArray();
        this.climateMin = climateRanges.stream().mapToDouble(InclusiveRange::minInclusive).toArray();
        this.climateMax = climateRanges.stream().mapToDouble(InclusiveRange::maxInclusive).toArray();
        this.functions = functions.toArray();
        this.functionMin = functionRanges.stream().mapToDouble(InclusiveRange::minInclusive).toArray();
        this.functionMax = functionRanges.stream().mapToDouble(InclusiveRange::maxInclusive).toArray();
        this.reader = reader;
    }

    /**
     * The conditions of {@code entries}, or null when one of them reads something that is not exactly one of the six
     * climate values: Lithostitched's own code then goes on testing that injector.
     *
     * @param getter how Lithostitched itself reads a climate condition's number
     */
    public static <E, F, P> LeanParameters<F, P> of(Iterable<Map.Entry<Either<E, F>, InclusiveRange<Double>>> entries,
            Function<E, Function<Climate.TargetPoint, Long>> getter, Reader<F, P> reader) {
        final List<Integer> climate = new ArrayList<>();
        final List<InclusiveRange<Double>> climateRanges = new ArrayList<>();
        final List<F> functions = new ArrayList<>();
        final List<InclusiveRange<Double>> functionRanges = new ArrayList<>();
        for (Map.Entry<Either<E, F>, InclusiveRange<Double>> entry : entries) {
            final E parameter = entry.getKey().left().orElse(null);
            if (parameter != null) {
                final int index = climateIndex(getter.apply(parameter));
                if (index < 0) {
                    return null;
                }
                climate.add(index);
                climateRanges.add(entry.getValue());
            } else {
                functions.add(entry.getKey().right().orElseThrow());
                functionRanges.add(entry.getValue());
            }
        }
        return new LeanParameters<>(climate, climateRanges, functions, functionRanges, reader);
    }

    /** Which climate value {@code getter} reads, found by asking it about {@link #PROBE}; -1 for none of them. */
    static int climateIndex(Function<Climate.TargetPoint, Long> getter) {
        final Long answer = getter.apply(PROBE);
        for (int i = 0; answer != null && i < CLIMATE_VALUES; i++) {
            if (climateValue(i, PROBE) == answer) {
                return i;
            }
        }
        return -1;
    }

    private static long climateValue(int index, Climate.TargetPoint target) {
        return switch (index) {
            case 0 -> target.temperature();
            case 1 -> target.humidity();
            case 2 -> target.continentalness();
            case 3 -> target.erosion();
            case 4 -> target.depth();
            default -> target.weirdness();
        };
    }

    /** Whether every condition holds at {@code place}, whose climate is {@code target}. */
    @SuppressWarnings("unchecked")
    public boolean matches(P place, Climate.TargetPoint target, IdentityMemo<F> memo) {
        for (int i = 0; i < climate.length; i++) {
            // Lithostitched's own step from the stored whole number to the number in the injector's file.
            if (!inRange(climateValue(climate[i], target) / 10000.0D, climateMin[i], climateMax[i])) {
                return false;
            }
        }
        for (int i = 0; i < functions.length; i++) {
            if (!inRange(memo.value((F) functions[i], place, reader), functionMin[i], functionMax[i])) {
                return false;
            }
        }
        return true;
    }

    /** {@link InclusiveRange#isValueInRange} for doubles, without the boxes. */
    static boolean inRange(double value, double min, double max) {
        return Double.compare(value, min) >= 0 && Double.compare(value, max) <= 0;
    }
}
