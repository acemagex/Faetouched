package trulytiny.mixin;

import java.util.Set;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.RelativeMovement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import trulytiny.Scene;

/** Counts how often the server puts the player somewhere: whoever flies by the rules is never set back. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class PutMixin {

    @Inject(method = "teleport(DDDFFLjava/util/Set;)V", at = @At("HEAD"))
    private void trulytiny$put(final double x, final double y, final double z, final float yaw, final float pitch, final Set<RelativeMovement> relative, final CallbackInfo ci) {
        Scene.wasPut();
    }
}
