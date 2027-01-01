package net.faetouched.fixes.mixin.worldpreview;

import com.caeruleusTait.world.preview.WorldPreview;
import net.faetouched.fixes.fix.worldpreview.StandIn;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fix {@code world_preview_quiet_server}: the last step of {@link StandIn}. The higher number puts it behind {@link LandMixin}. */
@Mixin(value = WorldPreview.class, remap = false, priority = 1100)
public abstract class SettledMixin {

    @Inject(method = "loaderSpecificSetup", at = @At("RETURN"))
    private void faetouched_fixes$settle(MinecraftServer standIn, CallbackInfo ci) {
        StandIn.settle(standIn);
    }
}
