package dev.acemagex.wicket.client.doorway.mixin;

import dev.acemagex.wicket.client.doorway.Sight;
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

/** Round each layer of the land, and not in the method that draws one: a shader pack draws the land's shadows with that too, and they stay whole. */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {

    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;renderSectionLayer(Lnet/minecraft/client/renderer/RenderType;DDDLorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V"))
    private void wicket$beforeLand(final DeltaTracker t, final boolean outline, final Camera c, final GameRenderer g, final LightTexture l, final Matrix4f view, final Matrix4f lens, final CallbackInfo ci) {
        Sight.beforeLand(view);
    }

    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;renderSectionLayer(Lnet/minecraft/client/renderer/RenderType;DDDLorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V", shift = At.Shift.AFTER))
    private void wicket$afterLand(final DeltaTracker t, final boolean outline, final Camera c, final GameRenderer g, final LightTexture l, final Matrix4f view, final Matrix4f lens, final CallbackInfo ci) {
        Sight.afterLand();
    }
}
