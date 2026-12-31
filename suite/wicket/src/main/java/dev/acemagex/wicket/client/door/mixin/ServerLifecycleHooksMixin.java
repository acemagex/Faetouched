package dev.acemagex.wicket.client.door.mixin;

import dev.acemagex.wicket.client.door.Sessions;
import java.util.function.Supplier;
import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.config.ConfigTracker;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.util.LogicalSidedProvider;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The settings of a server exist once in the game, and so does the place of the one that runs. A world that ends beside the castle
 * must not take the settings away from it, nor must a stand-in, which some mods make to draw a world that doesn't exist yet.
 */
@Mixin(value = ServerLifecycleHooks.class, remap = false)
public abstract class ServerLifecycleHooksMixin {

    @Shadow private static MinecraftServer currentServer;

    // without its class, which is the loader's and not the game's, so no build can look it up. Hooks sees at each start that it is in
    @Redirect(method = "handleServerStopped", at = @At(value = "INVOKE", target = "unloadConfigs(Lnet/neoforged/fml/config/ModConfig$Type;)V"))
    private static void wicket$keeps(final ConfigTracker t, final ModConfig.Type type, final MinecraftServer s) {
        if (!Sessions.isBeside(s) && !Sessions.standsIn(s)) t.unloadConfigs(type);
    }

    /** A stand-in ends on a thread of its own, at times only after the new world's server has begun: then the place is that one's. */
    @Redirect(method = "handleServerStopped", at = @At(value = "FIELD", target = "Lnet/neoforged/neoforge/server/ServerLifecycleHooks;currentServer:Lnet/minecraft/server/MinecraftServer;", opcode = Opcodes.PUTSTATIC))
    private static void wicket$itsOwnPlace(final MinecraftServer none, final MinecraftServer s) {
        if (currentServer == s || !Sessions.standsIn(s)) currentServer = none;
    }

    /** The same place, kept a second time, right after the one above. */
    @Redirect(method = "handleServerStopped", at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/common/util/LogicalSidedProvider;setServer(Ljava/util/function/Supplier;)V"))
    private static void wicket$itsOwnSide(final Supplier<MinecraftServer> none) {
        if (currentServer == null) LogicalSidedProvider.setServer(none);
    }
}
