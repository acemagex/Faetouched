package tinydoor.mixin;

import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import tinydoor.Tiny;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {

    @ModifyConstant(method = "getProjectionMatrix(D)Lorg/joml/Matrix4f;", constant = @Constant(floatValue = 0.05F))
    private float tinydoor$near(final float near) {
        return Tiny.near();
    }
}
