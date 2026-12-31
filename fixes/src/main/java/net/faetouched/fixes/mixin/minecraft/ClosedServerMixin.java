package net.faetouched.fixes.mixin.minecraft;

import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fix {@code closed_server_templates}: a server that has stopped lets go of its structure templates, the way the game itself does
 * at {@code /reload}. They are the largest thing it holds, so a mod that keeps a closed server keeps a third less with it.
 */
@Mixin(IntegratedServer.class)
public abstract class ClosedServerMixin {

    @Inject(method = "stopServer", at = @At("RETURN"))
    private void faetouched_fixes$dropTemplates(CallbackInfo ci) {
        ((MinecraftServer) (Object) this).getStructureManager().onResourceManagerReload(ResourceManager.Empty.INSTANCE);
    }
}
