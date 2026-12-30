package dev.acemagex.dwindle.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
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

    // number by number and not the method as a whole: Immersive Portals stills the sway beside a portal
    @ModifyExpressionValue(method = "bobView", at = {
            @At(value = "FIELD", target = "Lnet/minecraft/world/entity/player/Player;walkDist:F"),
            @At(value = "FIELD", target = "Lnet/minecraft/world/entity/player/Player;walkDistO:F")})
    private float dwindle$way(final float own) {
        return Eyes.way(own);
    }

    @ModifyExpressionValue(method = "bobView", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;lerp(FFF)F"))
    private float dwindle$strength(final float own) {
        return Eyes.strength(own);
    }

    /** The hand is drawn as large as ever, so it shifts as ever. */
    @WrapOperation(method = "bobView", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V"))
    private void dwindle$shift(final PoseStack pose, final float x, final float y, final float z, final Operation<Void> own) {
        if (dwindle$hand) own.call(pose, x, y, z);
        else own.call(pose, Eyes.shift(x), Eyes.shift(y), Eyes.shift(z));
    }
}
