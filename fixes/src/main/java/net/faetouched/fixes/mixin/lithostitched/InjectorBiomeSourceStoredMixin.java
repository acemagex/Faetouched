package net.faetouched.fixes.mixin.lithostitched;

import dev.worldgen.lithostitched.impl.worldgen.biomeinjector.internal.InjectorBiomeSource;
import net.faetouched.fixes.fix.minecraft.SurfaceBiomes;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fix {@code surface_stored_biomes}: Lithostitched's injector source is the level's biome source in
 * this pack, so a direct lookup during a chunk's SURFACE step arrives here; {@link SurfaceBiomes}
 * answers it from the stored biomes when that is the same answer. In verify mode the lookup runs as
 * it is and the stored biome is compared with its result.
 */
@Mixin(value = InjectorBiomeSource.class, remap = false)
public abstract class InjectorBiomeSourceStoredMixin {

    @Inject(
            method = "getNoiseBiome(IIILnet/minecraft/world/level/biome/Climate$Sampler;)Lnet/minecraft/core/Holder;",
            at = @At("HEAD"),
            cancellable = true)
    private void faetouched_fixes$storedBiome(int quartX, int quartY, int quartZ, Climate.Sampler sampler,
            CallbackInfoReturnable<Holder<Biome>> cir) {
        if (SurfaceBiomes.VERIFY) {
            return;
        }
        final Holder<Biome> stored = SurfaceBiomes.stored(this, quartX, quartY, quartZ, sampler);
        if (stored != null) {
            cir.setReturnValue(stored);
        }
    }

    @Inject(
            method = "getNoiseBiome(IIILnet/minecraft/world/level/biome/Climate$Sampler;)Lnet/minecraft/core/Holder;",
            at = @At("RETURN"))
    private void faetouched_fixes$verifyStoredBiome(int quartX, int quartY, int quartZ, Climate.Sampler sampler,
            CallbackInfoReturnable<Holder<Biome>> cir) {
        if (!SurfaceBiomes.VERIFY) {
            return;
        }
        final Holder<Biome> stored = SurfaceBiomes.stored(this, quartX, quartY, quartZ, sampler);
        if (stored != null) {
            SurfaceBiomes.verified(stored, cir.getReturnValue(), quartX, quartY, quartZ);
        }
    }
}
