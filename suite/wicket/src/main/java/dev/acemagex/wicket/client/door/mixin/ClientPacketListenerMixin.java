package dev.acemagex.wicket.client.door.mixin;

import dev.acemagex.wicket.client.door.Guard;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.Connection;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.neoforge.client.ClientHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Mods hear that the player has joined, and of the recipes, once they are in the world. */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {

    @Redirect(method = "handleLogin", at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/client/ClientHooks;firePlayerLogin(Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/network/Connection;)V"))
    private void wicket$joined(final MultiPlayerGameMode g, final LocalPlayer p, final Connection c) {
        if (!Guard.greets(() -> ClientHooks.firePlayerLogin(g, p, c))) ClientHooks.firePlayerLogin(g, p, c);
    }

    @Redirect(method = "handleUpdateRecipes", at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/client/ClientHooks;onRecipesUpdated(Lnet/minecraft/world/item/crafting/RecipeManager;)V"))
    private void wicket$recipes(final RecipeManager m) {
        if (!Guard.castlesRecipes() && !Guard.waits(() -> ClientHooks.onRecipesUpdated(m))) ClientHooks.onRecipesUpdated(m);
    }
}
