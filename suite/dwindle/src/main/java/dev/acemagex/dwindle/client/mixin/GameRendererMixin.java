package dev.acemagex.dwindle.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.acemagex.dwindle.client.Eyes;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** What a small player sees: from how near, and how it sways as they walk. */
@Mixin(GameRenderer.class)
abstract class GameRendererMixin {

    /** From here on in a frame it is the hand that sways; with shaders on it is drawn in the middle of the world. */
    @Unique
    private boolean dwindle$hand;

    @ModifyExpressionValue(method = "getProjectionMatrix", at = @At(value = "CONSTANT", args = "floatValue=0.05"))
    private float dwindle$near(final float own, @Local(argsOnly = true) final double view) {
        return (float) Eyes.near(view, own);
    }

    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void dwindle$worldFirst(final DeltaTracker time, final CallbackInfo info) {
        dwindle$hand = false;
    }

    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;Lnet/minecraft/client/renderer/LightTexture;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V"))
    private void dwindle$thenTheHand(final DeltaTracker time, final CallbackInfo info) {
        dwindle$hand = true;
    }

    @WrapMethod(method = "bobView")
    private void dwindle$sway(final PoseStack pose, final float partial, final Operation<Void> own) {
        if (!Eyes.sway(pose, partial, dwindle$hand)) own.call(pose, partial);
    }
}
