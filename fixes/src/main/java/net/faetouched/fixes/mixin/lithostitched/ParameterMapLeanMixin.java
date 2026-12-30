package net.faetouched.fixes.mixin.lithostitched;

import java.util.Map;
import java.util.Optional;

import com.mojang.datafixers.util.Either;
import dev.worldgen.lithostitched.api.worldgen.biomeinjector.BiomeInjector;
import dev.worldgen.lithostitched.api.worldgen.util.DensityFunctionWrapper;
import dev.worldgen.lithostitched.impl.worldgen.biomeinjector.internal.ParameterMap;
import dev.worldgen.lithostitched.impl.worldgen.biomeinjector.region.Region;
import net.faetouched.fixes.fix.lithostitched.LeanLookup;
import net.faetouched.fixes.fix.lithostitched.LeanParameters;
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
 * Fix {@code litho_lean_lookup}: a {@code ParameterMap} keeps its conditions as arrays too ({@link LeanParameters}),
 * made when it is built and again when {@code mapAll} has replaced its noise. The later priority puts both after
 * {@link ParameterMapMixin}'s, whose order they take over.
 */
@Mixin(value = ParameterMap.class, remap = false, priority = 1100)
public abstract class ParameterMapLeanMixin implements LeanLookup.Holder {

    @Shadow
    private Map<Either<BiomeInjector.ClimateParameter, DensityFunction>, InclusiveRange<Double>> parameters;

    @Shadow
    private Optional<ResourceKey<Region>> region;

    @Unique
    private LeanParameters<DensityFunction, DensityFunction.FunctionContext> faetouched_fixes$lean;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void faetouched_fixes$leanOnBuild(Map<Either<BiomeInjector.ClimateParameter, DensityFunction>, InclusiveRange<Double>> decoded,
            Optional<ResourceKey<Region>> boundTo, CallbackInfo ci) {
        this.faetouched_fixes$lean = LeanLookup.build(this, this.parameters);
    }

    @Inject(method = "mapAll", at = @At("TAIL"))
    private void faetouched_fixes$leanOnRemap(DensityFunctionWrapper wrapper, CallbackInfo ci) {
        this.faetouched_fixes$lean = LeanLookup.build(this, this.parameters);
    }

    @Override
    public LeanParameters<DensityFunction, DensityFunction.FunctionContext> faetouched_fixes$lean() {
        return this.faetouched_fixes$lean;
    }

    @Override
    public Optional<ResourceKey<Region>> faetouched_fixes$region() {
        return this.region;
    }
}
