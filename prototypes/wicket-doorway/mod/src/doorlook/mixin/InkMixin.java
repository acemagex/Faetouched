package doorlook.mixin;

import doorlook.Scene;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The planted faults of drawing: all of one kind may be drawn at once, and with the menus goes whatever the castle still has to draw. */
@Mixin(targets = "dev.acemagex.wicket.client.doorway.Ink", remap = false)
abstract class InkMixin {
    @Shadow(remap = false)
    abstract void dry();

    // an older Wicket, played for comparison, has nothing to redirect. Were it so in this one, the control in the scene would fail
    @Redirect(method = {"begin", "words"}, at = @At(value = "INVOKE", target = "Ldev/acemagex/wicket/client/doorway/Ink;dry()V"), remap = false, require = 0)
    private void doorlook$gathered(@Coerce Object ink) { if (!Scene.gathered) dry(); }

    @Inject(method = "dry", at = @At("TAIL"), remap = false)
    private void doorlook$theirs(CallbackInfo ci) { if (Scene.theirs) Minecraft.getInstance().renderBuffers().bufferSource().endBatch(); }
}
