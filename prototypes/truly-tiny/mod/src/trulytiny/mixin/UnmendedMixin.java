package trulytiny.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import trulytiny.Scene;

/** While the scene wants the control, the picture begins 0.05 blocks from the eyes again, as without Dwindle. */
@Mixin(GameRenderer.class)
abstract class UnmendedMixin {

    @Inject(method = "getProjectionMatrix", at = @At("RETURN"), cancellable = true)
    private void trulytiny$unmended(final double view, final CallbackInfoReturnable<Matrix4f> made) {
        if (!Scene.unmended) return;
        final var window = Minecraft.getInstance().getWindow();
        made.setReturnValue(new Matrix4f().perspective((float) Math.toRadians(view), (float) window.getWidth() / window.getHeight(), 0.05F, ((GameRenderer) (Object) this).getDepthFar()));
    }
}
