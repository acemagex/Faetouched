package dev.acemagex.dwindle.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.acemagex.dwindle.client.Eyes;
import dev.acemagex.dwindle.client.TinyEyes;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The name over a small player: as near to the head and as large as suits them. And the light on whoever stands among tiny blocks. */
@Mixin(EntityRenderer.class)
abstract class EntityRendererMixin {

    @ModifyReturnValue(method = "getPackedLightCoords", at = @At("RETURN"))
    private int dwindle$lightWithin(final int usual, @Local(argsOnly = true) final Entity who, @Local(argsOnly = true) final float partial) {
        return TinyEyes.light(who, partial, usual);
    }

    @WrapOperation(method = "renderNameTag", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(DDD)V"))
    private void dwindle$nameAt(final PoseStack pose, final double x, final double y, final double z, final Operation<Void> own, @Local(argsOnly = true) final Entity who) {
        own.call(pose, x, y - Eyes.NAME_ABOVE * (1 - Eyes.name(who)), z);
    }

    @WrapOperation(method = "renderNameTag", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V"))
    private void dwindle$nameSize(final PoseStack pose, final float x, final float y, final float z, final Operation<Void> own, @Local(argsOnly = true) final Entity who) {
        final float by = Eyes.name(who);
        own.call(pose, x * by, y * by, z * by);
    }
}
