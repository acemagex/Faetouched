package tinydoor.mixin;

import java.util.function.DoubleSupplier;
import net.irisshaders.iris.gl.uniform.UniformUpdateFrequency;
import net.irisshaders.iris.uniforms.CameraUniforms;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import tinydoor.Tiny;

/** Iris tells shaders the nearest distance once, as 0.05. It is the first number that this method hands over. */
@Mixin(value = CameraUniforms.class, remap = false)
abstract class CameraUniformsMixin {

    private static final String NUMBER = "Lnet/irisshaders/iris/gl/uniform/UniformHolder;uniform1f(Lnet/irisshaders/iris/gl/uniform/UniformUpdateFrequency;"
            + "Ljava/lang/String;Ljava/util/function/DoubleSupplier;)Lnet/irisshaders/iris/gl/uniform/UniformHolder;";

    @ModifyArg(method = "addCameraUniforms", at = @At(value = "INVOKE", target = NUMBER, ordinal = 0), index = 0)
    private static UniformUpdateFrequency tinydoor$eachFrame(final UniformUpdateFrequency once) {
        return UniformUpdateFrequency.PER_FRAME;
    }

    @ModifyArg(method = "addCameraUniforms", at = @At(value = "INVOKE", target = NUMBER, ordinal = 0), index = 2)
    private static DoubleSupplier tinydoor$near(final DoubleSupplier fixed) {
        return Tiny::near;
    }
}
