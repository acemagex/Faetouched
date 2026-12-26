package net.faetouched.fixes.mixin.lithostitched;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.datafixers.util.Either;
import dev.worldgen.lithostitched.api.worldgen.biomeinjector.BiomeInjector;
import dev.worldgen.lithostitched.api.worldgen.util.DensityFunctionWrapper;
import dev.worldgen.lithostitched.impl.worldgen.biomeinjector.internal.ParameterMap;
import dev.worldgen.lithostitched.impl.worldgen.biomeinjector.region.Region;
import net.faetouched.fixes.fix.lithostitched.ParameterOrder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.InclusiveRange;
import net.minecraft.world.level.levelgen.DensityFunction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fix {@code litho_parameter_order}: {@code matches} walks an injector's parameters in a fixed
 * order, climate parameters first, instead of its {@code HashMap}'s per-launch order
 * ({@link ParameterOrder}). The order is built at the end of the constructor and rebuilt at the end
 * of {@code mapAll}, which replaces every density-function key; {@code matches}'s own code runs
 * unchanged over it.
 */
@Mixin(value = ParameterMap.class, remap = false)
public abstract class ParameterMapMixin implements ParameterOrder.Holder {

    @Shadow
    private Map<Either<BiomeInjector.ClimateParameter, DensityFunction>, InclusiveRange<Double>> parameters;

    @Unique
    private ParameterOrder.Ordered<Either<BiomeInjector.ClimateParameter, DensityFunction>, InclusiveRange<Double>> faetouched_fixes$ordered;

    @Unique
    private IdentityHashMap<Either<BiomeInjector.ClimateParameter, DensityFunction>, Either<BiomeInjector.ClimateParameter, DensityFunction>> faetouched_fixes$remap;

    @Override
    public ParameterOrder.Ordered<Either<BiomeInjector.ClimateParameter, DensityFunction>, InclusiveRange<Double>> faetouched_fixes$ordered() {
        return this.faetouched_fixes$ordered;
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void faetouched_fixes$orderOnBuild(Map<Either<BiomeInjector.ClimateParameter, DensityFunction>, InclusiveRange<Double>> decoded,
            Optional<ResourceKey<Region>> region, CallbackInfo ci) {
        // The decoded map keeps the file's order (DFU decodes into an insertion-ordered map).
        this.faetouched_fixes$ordered = ParameterOrder.orderParameters(decoded, this.parameters);
    }

    @Inject(method = "mapAll", at = @At("HEAD"))
    private void faetouched_fixes$startRemap(DensityFunctionWrapper wrapper, CallbackInfo ci) {
        this.faetouched_fixes$remap = new IdentityHashMap<>();
    }

    @WrapOperation(method = "mapAll", at = @At(value = "INVOKE",
            target = "Lcom/mojang/datafixers/util/Either;mapRight(Ljava/util/function/Function;)Lcom/mojang/datafixers/util/Either;"))
    private Either<BiomeInjector.ClimateParameter, DensityFunction> faetouched_fixes$recordRemap(
            Either<BiomeInjector.ClimateParameter, DensityFunction> key, Function<DensityFunction, DensityFunction> mapper,
            Operation<Either<BiomeInjector.ClimateParameter, DensityFunction>> original) {
        final Either<BiomeInjector.ClimateParameter, DensityFunction> mapped = original.call(key, mapper);
        if (this.faetouched_fixes$remap != null) {
            this.faetouched_fixes$remap.put(key, mapped);
        }
        return mapped;
    }

    @Inject(method = "mapAll", at = @At("TAIL"))
    private void faetouched_fixes$orderOnRemap(DensityFunctionWrapper wrapper, CallbackInfo ci) {
        final IdentityHashMap<Either<BiomeInjector.ClimateParameter, DensityFunction>, Either<BiomeInjector.ClimateParameter, DensityFunction>> remap = this.faetouched_fixes$remap;
        this.faetouched_fixes$remap = null;
        // A null remap (HEAD always sets it) or a mismatch gives null: Lithostitched's own order.
        this.faetouched_fixes$ordered = ParameterOrder.remappedParameters(this.faetouched_fixes$ordered, remap, this.parameters);
    }

    @WrapOperation(method = "matches", at = @At(value = "INVOKE", target = "Ljava/util/Map;entrySet()Ljava/util/Set;"))
    private Set<Map.Entry<Either<BiomeInjector.ClimateParameter, DensityFunction>, InclusiveRange<Double>>> faetouched_fixes$orderedEntries(
            Map<Either<BiomeInjector.ClimateParameter, DensityFunction>, InclusiveRange<Double>> map,
            Operation<Set<Map.Entry<Either<BiomeInjector.ClimateParameter, DensityFunction>, InclusiveRange<Double>>>> original) {
        final ParameterOrder.Ordered<Either<BiomeInjector.ClimateParameter, DensityFunction>, InclusiveRange<Double>> ordered = this.faetouched_fixes$ordered;
        if (ordered == null || !ParameterOrder.useOrdered()) {
            return original.call(map);
        }
        return ordered;
    }
}
