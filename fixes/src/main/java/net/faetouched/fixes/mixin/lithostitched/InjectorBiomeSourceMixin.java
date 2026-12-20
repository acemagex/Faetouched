package net.faetouched.fixes.mixin.lithostitched;

import java.util.HashMap;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.worldgen.lithostitched.impl.worldgen.biomeinjector.internal.InjectorBiomeSource;
import net.faetouched.fixes.fix.lithostitched.IdentityMemo;
import net.minecraft.world.level.levelgen.DensityFunction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fix {@code litho_density_memo}: the map {@code getNoiseBiome} makes for one biome lookup (its
 * {@code densities}, read by every injector's conditions through {@code computeIfAbsent}) becomes
 * an {@link IdentityMemo}, which finds a density function by identity instead of hashing its whole
 * definition each time.
 */
@Mixin(value = InjectorBiomeSource.class, remap = false)
public abstract class InjectorBiomeSourceMixin {

    @WrapOperation(
            method = "getNoiseBiome(IIILnet/minecraft/world/level/biome/Climate$Sampler;)Lnet/minecraft/core/Holder;",
            at = @At(value = "NEW", target = "()Ljava/util/HashMap;"))
    private HashMap<DensityFunction, Double> faetouched_fixes$identityMemo(Operation<HashMap<DensityFunction, Double>> original) {
        return new IdentityMemo<>();
    }
}
