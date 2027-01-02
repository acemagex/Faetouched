package doorlook.mixin;

import dev.acemagex.wicket.client.door.Beyond;
import doorlook.Scene;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The scene says by hand that the player has come out of the world behind the door, and hears when its land has faded. */
@Mixin(targets = "dev.acemagex.wicket.client.door.Choosing", remap = false)
abstract class ChoosingMixin implements Beyond {
    @Override
    public Beyond.Left left() { return Scene.leaving; }

    @Override
    public void faded() { Scene.faded++; }

    @Override
    public boolean mayStepBack() { return Scene.stepsBack; }

    @Override
    public void nearTheDoor(boolean near) { Scene.near = near; Scene.nears++; }

    /** And which doors stand free in the world the player is in. */
    @Inject(method = "standing", at = @At("HEAD"), cancellable = true, remap = false)
    private void doorlook$doors(CallbackInfoReturnable<List<Beyond.Standing>> cir) { if (Scene.doors != null) cir.setReturnValue(Scene.doors); }

    /** The progress goes on by the clock, and what the scene has said must stand. */
    @Inject(method = "goesOn", at = @At("HEAD"), cancellable = true, remap = false)
    private void doorlook$stands(CallbackInfo ci) { if (state() == Scene.said) ci.cancel(); }

    @Inject(method = "view", at = @At("RETURN"), cancellable = true, remap = false)
    private void doorlook$still(CallbackInfoReturnable<Beyond.View> ci) {
        Beyond.View v = ci.getReturnValue();
        if (v != null && Scene.leaving != Beyond.Left.NO) ci.setReturnValue(new Beyond.View(v.level(), v.player(), true, 1));
    }
}
