package doorlook.mixin;

import dev.acemagex.wicket.doorway.Gilt;
import dev.acemagex.wicket.doorway.Grip;
import dev.acemagex.wicket.doorway.Opening;
import doorlook.Scene;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.InputEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Wicket keeps its two orbs to itself; the scene looks at them. And the planted faults: neither they nor the wheels are drawn, the gold of a loading world stands still, a wheel slides in the hand, and the arm hangs still. */
@Mixin(targets = "dev.acemagex.wicket.client.doorway.Orbs", remap = false)
abstract class OrbsMixin {
    @Inject(method = "<init>", at = @At("TAIL"), remap = false)
    private void doorlook$known(CallbackInfo ci) { Scene.orbs = this; }

    @Inject(method = "draw", at = @At("HEAD"), cancellable = true, remap = false)
    private void doorlook$notDrawn(CallbackInfo ci) { if (Scene.undrawn) ci.cancel(); }

    @Redirect(method = "frame", at = @At(value = "INVOKE", target = "Ldev/acemagex/wicket/doorway/Gilt;step(Ldev/acemagex/wicket/doorway/Opening;D)V"), remap = false)
    private void doorlook$still(Gilt gilt, Opening light, double seconds) { gilt.step(light, Scene.still ? 0 : seconds); }

    @Redirect(method = "frame", at = @At(value = "INVOKE", target = "Ldev/acemagex/wicket/doorway/Grip;pull(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;)D"), remap = false)
    private double doorlook$loose(Grip grip, Vec3 eye, Vec3 look) { return grip.pull(eye, look) * (Scene.loose ? 1.25 : 1); }

    @Inject(method = "click(Lnet/neoforged/neoforge/client/event/InputEvent$InteractionKeyMappingTriggered;)V", at = @At("RETURN"), remap = false)
    private void doorlook$limp(InputEvent.InteractionKeyMappingTriggered e, CallbackInfo ci) { if (Scene.limp) e.setSwingHand(false); }
}
