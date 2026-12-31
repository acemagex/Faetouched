package dev.acemagex.wicket.client.door.mixin;

import dev.acemagex.wicket.client.door.Sessions;
import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.config.ConfigTracker;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The settings of a server exist once in the game. A world that ends beside the castle must not take them away from it. */
@Mixin(value = ServerLifecycleHooks.class, remap = false)
public abstract class ServerLifecycleHooksMixin {

    // without its class, which is the loader's and not the game's, so no build can look it up. Hooks sees at each start that it is in
    @Redirect(method = "handleServerStopped", at = @At(value = "INVOKE", target = "unloadConfigs(Lnet/neoforged/fml/config/ModConfig$Type;)V"))
    private static void wicket$keeps(final ConfigTracker t, final ModConfig.Type type, final MinecraftServer s) {
        if (!Sessions.isBeside(s)) t.unloadConfigs(type);
    }
}
