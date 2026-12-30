package net.faetouched.fixes.mixin.iris;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.faetouched.fixes.fix.iris.NearDistance;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fix {@code iris_near_distance}: reads the world's matrix before the sway of a walk is multiplied into it. It is the
 * first one {@code renderLevel} asks for; the second is for the frustum, and the hand's is made elsewhere.
 */
@Mixin(GameRenderer.class)
public abstract class WorldViewMixin {

    @ModifyExpressionValue(method = "renderLevel", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/renderer/GameRenderer;getProjectionMatrix(D)Lorg/joml/Matrix4f;"))
    private Matrix4f faetouched_fixes$nearDistance(Matrix4f world) {
        return NearDistance.world(world);
    }
}
