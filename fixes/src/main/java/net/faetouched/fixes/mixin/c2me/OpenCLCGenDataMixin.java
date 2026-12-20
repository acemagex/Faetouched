package net.faetouched.fixes.mixin.c2me;

import com.ishland.c2me.opts.dfc.common.gen.opencl.OpenCLCGenData;
import net.faetouched.fixes.fix.c2me.OpenClTranslators;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fix {@code c2me_opencl_lithostitched}: as soon as C2ME's compiler makes its OpenCL registry (the one the
 * OpenCL add-on fills with its own translators), the fix's translators for Lithostitched's nodes are added to
 * it. The registry freezes at its first read, which comes later, when a world's code is generated.
 */
@Mixin(value = OpenCLCGenData.class, remap = false)
public abstract class OpenCLCGenDataMixin {

    @Inject(method = "<clinit>", at = @At("RETURN"))
    private static void faetouched_fixes$registerTranslators(CallbackInfo ci) {
        OpenClTranslators.registerAll(OpenCLCGenData.REGISTRY);
    }
}
