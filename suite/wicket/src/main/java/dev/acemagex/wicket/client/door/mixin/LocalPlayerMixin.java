package dev.acemagex.wicket.client.door.mixin;

import dev.acemagex.wicket.client.door.Guard;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * A world tells its player which rights they have right after the recipes, and the recipes wait for the step. So this waits behind
 * them, or whoever starts on the recipes would find an operator where there is none yet in an ordinary login: JEI then asks for other
 * item groups than EMI, and the game builds all of them twice.
 */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {

    @Redirect(method = "handleEntityEvent", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;setPermissionLevel(I)V"))
    private void wicket$rights(final LocalPlayer p, final int level) {
        if (!Guard.waits(() -> p.setPermissionLevel(level))) p.setPermissionLevel(level);
    }
}
