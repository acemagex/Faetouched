package dev.acemagex.wicket.client.door.mixin;

import dev.acemagex.wicket.client.door.Leaving;
import net.minecraft.client.gui.screens.PauseScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** "Save and Quit". What other mods do at the button has been done by then, and nothing of the world has ended. */
@Mixin(PauseScreen.class)
public abstract class PauseScreenMixin {

    @Inject(method = "onDisconnect", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;disconnect()V"), cancellable = true)
    private void wicket$stepsOut(final CallbackInfo ci) {
        if (Leaving.stepsOut()) ci.cancel();
    }
}
