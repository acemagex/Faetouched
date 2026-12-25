package net.faetouched.fixes.mixin.lithostitched;

import java.util.HashMap;

import dev.worldgen.lithostitched.impl.worldgen.biomeinjector.DispatchAlternateLayout;
import dev.worldgen.lithostitched.impl.worldgen.biomeinjector.ForcePlacement;
import dev.worldgen.lithostitched.impl.worldgen.biomeinjector.ReplacePartially;
import dev.worldgen.lithostitched.impl.worldgen.biomeinjector.internal.ParameterMap;
import dev.worldgen.lithostitched.impl.worldgen.biomeinjector.region.Region;
import net.faetouched.fixes.fix.lithostitched.LeanLookup;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Fix {@code litho_lean_lookup}: the three kinds of injector with conditions ask {@link LeanLookup} in place of
 * {@code ParameterMap.matches}. A {@code Redirect} and not MixinExtras' wrapper, which would hand over an
 * {@code Operation}: this runs over a hundred times per biome lookup, and asking for no memory is the point.
 */
@Mixin(value = {ForcePlacement.class, DispatchAlternateLayout.class, ReplacePartially.class}, remap = false)
public abstract class InjectorMatchesMixin {

    @Redirect(method = "matches", at = @At(value = "INVOKE",
            target = "Ldev/worldgen/lithostitched/impl/worldgen/biomeinjector/internal/ParameterMap;matches(Lnet/minecraft/world/level/levelgen/DensityFunction$FunctionContext;Lnet/minecraft/world/level/biome/Climate$TargetPoint;Ljava/util/HashMap;Lnet/minecraft/resources/ResourceKey;)Z"))
    private boolean faetouched_fixes$leanMatches(ParameterMap map, DensityFunction.FunctionContext context, Climate.TargetPoint target,
            HashMap<DensityFunction, Double> densities, ResourceKey<Region> region) {
        return LeanLookup.matches(map, context, target, densities, region);
    }
}
