package lobbydoor.mixin;

import lobbydoor.Held;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.Connection;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.neoforge.client.ClientHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
    @Redirect(method = "handleLogin", at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/client/ClientHooks;firePlayerLogin(Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/network/Connection;)V"))
    private void lobbydoor$login(MultiPlayerGameMode g, LocalPlayer p, Connection c) { if (!Held.hold(() -> ClientHooks.firePlayerLogin(g, p, c))) ClientHooks.firePlayerLogin(g, p, c); }

    @Redirect(method = "handleUpdateRecipes", at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/client/ClientHooks;onRecipesUpdated(Lnet/minecraft/world/item/crafting/RecipeManager;)V"))
    private void lobbydoor$recipes(RecipeManager m) { if (!Held.hold(() -> ClientHooks.onRecipesUpdated(m))) ClientHooks.onRecipesUpdated(m); }
}
