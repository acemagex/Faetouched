package net.faetouched.fixes.mixin.lithostitched;

import java.util.HashMap;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.worldgen.lithostitched.impl.worldgen.biomeinjector.internal.ParameterMap;
import dev.worldgen.lithostitched.impl.worldgen.biomeinjector.region.Region;
import net.faetouched.fixes.fix.lithostitched.ParameterOrder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Fix {@code litho_parameter_order}, verify mode only (listed only when
 * {@code -Dfaetouched.fixes.litho_parameter_order.verify=true}): {@code matches} runs as
 * Lithostitched wrote it, in its map's order, and that answer is returned; then the same code runs
 * again over the fixed order ({@link ParameterMapMixin}) and {@link ParameterOrder#verified}
 * compares the two answers.
 */
@Mixin(value = ParameterMap.class, remap = false)
public abstract class ParameterMapVerifyMixin {

    @WrapMethod(method = "matches")
    private boolean faetouched_fixes$compareOrders(DensityFunction.FunctionContext context, Climate.TargetPoint target,
            HashMap<DensityFunction, Double> densities, ResourceKey<Region> region, Operation<Boolean> original) {
        final boolean theirs = original.call(context, target, densities, region);
        final boolean before = ParameterOrder.enterOrderedPass();
        final boolean ours;
        try {
            ours = original.call(context, target, densities, region);
        } finally {
            ParameterOrder.exitOrderedPass(before);
        }
        ParameterOrder.verified(ours, theirs, context.blockX(), context.blockY(), context.blockZ());
        return theirs;
    }
}
