package doorlook.mixin;

import dev.acemagex.wicket.doorway.Doorway;
import doorlook.Scene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** The scene is told where the way in lies for each picture. */
@Mixin(targets = "dev.acemagex.wicket.client.doorway.Doorstep", remap = false)
abstract class DoorstepMixin {
    @ModifyArg(method = "beforeThePicture", at = @At(value = "INVOKE", target = "Ldev/acemagex/wicket/client/doorway/Sight;draw(Ldev/acemagex/wicket/client/door/Beyond;Ldev/acemagex/wicket/doorway/Doorway;Ldev/acemagex/wicket/doorway/Doorway$Arrival;Lnet/minecraft/client/DeltaTracker;FLnet/minecraft/client/Camera;)V"), index = 2, remap = false)
    private Doorway.Arrival doorlook$wayIn(Doorway.Arrival to) { return Scene.wayIn = to; }
}
