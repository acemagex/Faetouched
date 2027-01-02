package net.faetouched.fixes.mixin.lambdynlights;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.lambdaurora.lambdynlights.engine.lookup.SpatialLookupEntityEntry;
import dev.lambdaurora.lambdynlights.engine.source.EntityDynamicLightSource;
import net.faetouched.fixes.fix.small.SmallTorch;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Fix {@code lambdynlights_small_torch}: a torch in a small hand lights the ground close by. */
@Mixin(value = SpatialLookupEntityEntry.class, remap = false)
public abstract class SpatialLookupEntityEntryMixin {

    @Shadow
    @Final
    private EntityDynamicLightSource source;

    @ModifyReturnValue(method = "getDynamicLightLevel", at = @At("RETURN"))
    private double faetouched_fixes$asFarAsTheyAreLarge(double level) {
        return SmallTorch.onBlock(level, source.getLuminance(), source);
    }
}
