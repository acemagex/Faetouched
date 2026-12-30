package net.faetouched.fixes.mixin.iris;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.function.DoubleSupplier;
import net.faetouched.fixes.fix.iris.NearDistance;
import net.irisshaders.iris.gl.uniform.UniformHolder;
import net.irisshaders.iris.gl.uniform.UniformUpdateFrequency;
import net.irisshaders.iris.uniforms.CameraUniforms;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fix {@code iris_near_distance}: shaders get the nearest distance for each frame, not the game's own once. */
@Mixin(value = CameraUniforms.class, remap = false)
public abstract class CameraUniformsMixin {

    @WrapOperation(method = "addCameraUniforms", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/irisshaders/iris/gl/uniform/UniformHolder;uniform1f(Lnet/irisshaders/iris/gl/uniform/UniformUpdateFrequency;"
                    + "Ljava/lang/String;Ljava/util/function/DoubleSupplier;)Lnet/irisshaders/iris/gl/uniform/UniformHolder;"))
    private static UniformHolder faetouched_fixes$nearEachFrame(UniformHolder uniforms, UniformUpdateFrequency often, String name,
                                                                 DoubleSupplier value, Operation<UniformHolder> original) {
        if (!NearDistance.UNIFORM.equals(name)) {
            return original.call(uniforms, often, name, value);
        }
        return original.call(uniforms, UniformUpdateFrequency.PER_FRAME, name, NearDistance.NOW);
    }
}
