package net.faetouched.fixes.mixin.worldpreview;

import com.caeruleusTait.world.preview.backend.worker.SampleUtils;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fix {@code world_preview_own_land}: Lithostitched gives the generator another source of biomes. World Preview took
 * the source before that, so it asks the generator now, as the game does.
 */
@Mixin(value = SampleUtils.class, remap = false)
public abstract class BiomeSourceMixin {

    @Shadow
    @Final
    private ChunkGenerator chunkGenerator;

    @ModifyExpressionValue(method = {"doSample", "hasRawNoiseInfo"}, at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
            target = "Lcom/caeruleusTait/world/preview/backend/worker/SampleUtils;biomeSource:Lnet/minecraft/world/level/biome/BiomeSource;"))
    private BiomeSource faetouched_fixes$ofTheGenerator(BiomeSource taken) {
        return chunkGenerator.getBiomeSource();
    }
}
