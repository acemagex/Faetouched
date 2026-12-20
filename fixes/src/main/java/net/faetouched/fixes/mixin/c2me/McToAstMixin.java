package net.faetouched.fixes.mixin.c2me;

import com.ishland.c2me.opts.dfc.common.ast.McToAst;
import net.faetouched.fixes.fix.c2me.CellularFrontend;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fix {@code c2me_opencl_lithostitched}: once C2ME's compiler has registered its own readers, Lithostitched's
 * cellular function gets one ({@link CellularFrontend}). The registry freezes at its first read, later.
 */
@Mixin(value = McToAst.class, remap = false)
public abstract class McToAstMixin {

    @Inject(method = "<clinit>", at = @At("RETURN"))
    private static void faetouched_fixes$registerCellular(CallbackInfo ci) {
        CellularFrontend.registerAll();
    }
}
