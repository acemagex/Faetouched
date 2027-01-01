package net.faetouched.fixes.mixin.worldpreview;

import com.caeruleusTait.world.preview.WorldPreview;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.faetouched.fixes.fix.worldpreview.StandIn;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fix {@code world_preview_quiet_server}: the stand-in server is prepared by {@link StandIn} and never announced. */
@Mixin(value = WorldPreview.class, remap = false)
public abstract class AnnouncementMixin {

    @WrapWithCondition(method = "loaderSpecificSetup", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/server/ServerLifecycleHooks;handleServerAboutToStart(Lnet/minecraft/server/MinecraftServer;)V"))
    private boolean faetouched_fixes$prepareQuietly(MinecraftServer standIn) {
        StandIn.prepare(standIn);
        return false;
    }

    /** Nobody was told of its start. */
    @WrapWithCondition(method = "loaderSpecificTeardown", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/server/ServerLifecycleHooks;handleServerStopped(Lnet/minecraft/server/MinecraftServer;)V"))
    private boolean faetouched_fixes$endQuietly(MinecraftServer standIn) {
        return false;
    }
}
