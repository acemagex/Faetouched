package net.faetouched.fixes.fix.lithostitched;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import com.mojang.datafixers.util.Either;
import dev.worldgen.lithostitched.api.worldgen.biomeinjector.BiomeInjector;
import dev.worldgen.lithostitched.impl.worldgen.biomeinjector.internal.ParameterMap;
import dev.worldgen.lithostitched.impl.worldgen.biomeinjector.region.Region;
import net.faetouched.fixes.core.FixSwitches;
import net.faetouched.fixes.core.VerifyCounter;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.InclusiveRange;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * Fix {@code litho_lean_lookup}: tests a biome injector's conditions through its {@link LeanParameters} and the
 * lookup's {@link IdentityMemo} in place of {@code ParameterMap.matches}, with the same answer and without asking for
 * memory. A map without them (or any other caller's plain {@code HashMap}) goes to Lithostitched's own method.
 *
 * <p>In verify mode Lithostitched's method runs too, decides, and is compared with ours.
 */
public final class LeanLookup {

    public static final String FIX_ID = "litho_lean_lookup";

    public static final boolean VERIFY = FixSwitches.verify(FIX_ID);
    public static final VerifyCounter VERIFIED = new VerifyCounter(FIX_ID);

    /** What the fix's mixin adds to {@code ParameterMap}. */
    public interface Holder {

        /** The conditions as arrays, or null to leave this map to Lithostitched. */
        LeanParameters<DensityFunction, DensityFunction.FunctionContext> faetouched_fixes$lean();

        /** The region the injector is bound to, if any ({@code ParameterMap.region}). */
        Optional<ResourceKey<Region>> faetouched_fixes$region();
    }

    private LeanLookup() {
    }

    /** The arrays for a map's entries: in the files' order where {@link ParameterOrder} knows it, else in the map's. */
    public static LeanParameters<DensityFunction, DensityFunction.FunctionContext> build(Object map,
            Map<Either<BiomeInjector.ClimateParameter, DensityFunction>, InclusiveRange<Double>> parameters) {
        Iterable<Map.Entry<Either<BiomeInjector.ClimateParameter, DensityFunction>, InclusiveRange<Double>>> entries = parameters.entrySet();
        if (map instanceof ParameterOrder.Holder holder && holder.faetouched_fixes$ordered() != null) {
            entries = holder.faetouched_fixes$ordered();
        }
        return LeanParameters.of(entries, parameter -> parameter.getter, DensityFunction::compute);
    }

    /** {@code map.matches(context, target, densities, region)}. */
    public static boolean matches(ParameterMap map, DensityFunction.FunctionContext context, Climate.TargetPoint target,
            HashMap<DensityFunction, Double> densities, ResourceKey<Region> region) {
        final Holder holder = (Holder) (Object) map;
        final LeanParameters<DensityFunction, DensityFunction.FunctionContext> lean = holder.faetouched_fixes$lean();
        // The other fix's verify mode compares inside Lithostitched's method, so that one has to run.
        if (lean == null || ParameterOrder.VERIFY || !(densities instanceof IdentityMemo<DensityFunction> memo)) {
            return map.matches(context, target, densities, region);
        }
        if (VERIFY) {
            final boolean theirs = map.matches(context, target, densities, region);
            final boolean ours = inRegion(holder.faetouched_fixes$region(), region) && lean.matches(context, target, memo);
            VERIFIED.check(ours == theirs, () -> "matches at " + context.blockX() + " " + context.blockY() + " "
                    + context.blockZ() + ": ours " + ours + ", Lithostitched's " + theirs);
            return theirs;
        }
        return inRegion(holder.faetouched_fixes$region(), region) && lean.matches(context, target, memo);
    }

    /** An injector without a region holds everywhere; Lithostitched refuses a null region either way, and so does this. */
    static <T> boolean inRegion(Optional<T> wanted, T region) {
        Objects.requireNonNull(region);
        return wanted.isEmpty() || region.equals(wanted.get());
    }
}
