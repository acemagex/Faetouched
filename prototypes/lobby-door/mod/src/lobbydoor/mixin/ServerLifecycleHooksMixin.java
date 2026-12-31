package lobbydoor.mixin;

import lobbydoor.Sessions;
import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.config.ConfigTracker;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The settings of a server exist once in the game. A save that ends beside the lobby must not take them away from it. */
@Mixin(value = ServerLifecycleHooks.class, remap = false)
public abstract class ServerLifecycleHooksMixin {
    @Redirect(method = "handleServerStopped", at = @At(value = "INVOKE", target = "Lnet/neoforged/fml/config/ConfigTracker;unloadConfigs(Lnet/neoforged/fml/config/ModConfig$Type;)V"))
    private static void lobbydoor$keep(ConfigTracker t, ModConfig.Type type, MinecraftServer s) { if (!Sessions.isBeside(s)) t.unloadConfigs(type); }
}
