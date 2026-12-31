package net.faetouched.fixes.mixin.worldpreview;

import com.caeruleusTait.world.preview.WorldPreview;
import dev.worldgen.lithostitched.impl.LithostitchedInternalHooks;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fix {@code world_preview_own_land}: Lithostitched changes a world's land as an integrated or dedicated server starts,
 * after the mods were told of it. The stand-in is neither, so it is done here, at the same point.
 */
@Mixin(value = WorldPreview.class, remap = false)
public abstract class LandMixin {

    @Inject(method = "loaderSpecificSetup", at = @At("RETURN"))
    private void faetouched_fixes$changeLand(MinecraftServer standIn, CallbackInfo ci) {
        LithostitchedInternalHooks.onServerAboutToStart(standIn);
    }
}
