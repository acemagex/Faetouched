package dev.acemagex.wicket.client.doorway.mixin;

import dev.acemagex.wicket.client.newworld.Making;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Before the game makes a world's folder it draws one picture with a page and no land, which then stands until the folder is
 * there. From the castle the last picture of the castle stands instead.
 */
@Mixin(CreateWorldScreen.class)
public abstract class CreateWorldScreenMixin {

    @Inject(method = "queueLoadScreen", at = @At("HEAD"), cancellable = true)
    private static void wicket$noPage(final Minecraft mc, final Component line, final CallbackInfo ci) {
        if (Making.unseen()) ci.cancel();
    }
}
