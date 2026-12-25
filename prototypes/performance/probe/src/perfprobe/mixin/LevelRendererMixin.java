package perfprobe.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import perfprobe.Rec;

@Mixin(value = LevelRenderer.class, priority = 3000)
public class LevelRendererMixin {
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void perfprobe$level0(DeltaTracker d, boolean outline, Camera c, GameRenderer g, LightTexture l, Matrix4f a, Matrix4f b, CallbackInfo ci) {
        Rec.levelHead();
    }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void perfprobe$level1(DeltaTracker d, boolean outline, Camera c, GameRenderer g, LightTexture l, Matrix4f a, Matrix4f b, CallbackInfo ci) {
        Rec.levelEnd();
    }
}
