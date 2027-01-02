package net.faetouched.fixes.mixin.iris;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.faetouched.fixes.fix.small.SmallTorch;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fix {@code iris_small_torch}: a shader pack is told of a weaker light in a small hand. */
@Mixin(targets = "net.irisshaders.iris.uniforms.IdMapUniforms$HeldItemSupplier", remap = false)
public abstract class HeldItemSupplierMixin {

    @ModifyReturnValue(method = "getLightValue", at = @At("RETURN"))
    private int faetouched_fixes$asStrongAsTheyAreLarge(int light) {
        return SmallTorch.inHand(light);
    }
}
