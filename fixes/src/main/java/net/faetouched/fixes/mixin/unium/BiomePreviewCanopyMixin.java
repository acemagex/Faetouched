package net.faetouched.fixes.mixin.unium;

import net.faetouched.fixes.fix.unium.DtPreviewTrees;
import net.faetouched.fixes.fix.unium.ParityProbe;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Unium's distant previews draw every tree through {@code BiomePreview.paintCanopy} (2.0.1 and 2.1, whichever
 * terrain builder made the chunk). Its shape and biome-lookup arguments are Unium's package-private types, taken
 * here as {@code Object}. The second handler only lets the parity probe see what Unium painted.
 */
@Mixin(targets = "space.yuna.boost.BiomePreview")
abstract class BiomePreviewCanopyMixin {

    @Inject(method = "paintCanopy", at = @At("HEAD"), cancellable = true)
    private static void faetouched_fixes$paintDynamicTrees(@Coerce Object shape, int cx, int cz, long seed,
                                                           PalettedContainer<BlockState>[] states, int[] groundY, int[] topY,
                                                           boolean[] dryCol, @Coerce Object biomes, int highest,
                                                           CallbackInfoReturnable<Integer> cir) {
        final int painted = DtPreviewTrees.paint(shape, cx, cz, seed, states, groundY, topY, dryCol, highest);
        if (painted != DtPreviewTrees.UNIUM) {
            ParityProbe.painted(cx, cz, states, groundY, topY, dryCol);
            cir.setReturnValue(painted);
        }
    }

    @Inject(method = "paintCanopy", at = @At("RETURN"))
    private static void faetouched_fixes$seeUniumPaint(@Coerce Object shape, int cx, int cz, long seed,
                                                       PalettedContainer<BlockState>[] states, int[] groundY, int[] topY,
                                                       boolean[] dryCol, @Coerce Object biomes, int highest,
                                                       CallbackInfoReturnable<Integer> cir) {
        ParityProbe.painted(cx, cz, states, groundY, topY, dryCol);
    }
}
