package net.faetouched.fixes.fix.c2me;

import com.ishland.c2me.opts.dfc.common.ast.AstEmitter;
import com.ishland.c2me.opts.dfc.common.ast.McToAst;
import com.ishland.c2me.opts.dfc.common.gen.dot.DotEmitter;
import com.ishland.c2me.opts.dfc.common.ast.misc.DelegateNode;
import com.ishland.c2me.opts.dfc.common.gen.dot.DotGenRegistry;
import com.ishland.c2me.opts.dfc.common.gen.jvm.BytecodeGenRegistry;
import com.ishland.c2me.opts.dfc.common.gen.jvm.emitters.misc.DelegateNodeBytecodeEmitter;
import dev.worldgen.lithostitched.impl.worldgen.densityfunction.CellularDensityFunction;
import net.faetouched.fixes.core.FixesMixinPlugin;

/**
 * Fix {@code c2me_opencl_lithostitched}: tells C2ME's compiler (MIT) to read Lithostitched's cellular function
 * as a {@link LithoCellularNode} instead of a plain delegate, and compiles that node for the processor with
 * C2ME's own delegate code, so the processor's terrain is computed exactly as before; one without a cell
 * condition only (the fix has no translator for conditions, so those stay plain delegates, which the coverage
 * check names).
 */
public final class CellularFrontend {

    private CellularFrontend() {
    }

    /** Called once, when C2ME's compiler's front-end registry is made, before it is first read. */
    public static void registerAll() {
        final AstEmitter<CellularDensityFunction> reader = CellularFrontend::toAst;
        McToAst.REGISTRY.registerExactMatch(CellularDensityFunction.class, reader);
        BytecodeGenRegistry.REGISTRY.registerExactMatch(LithoCellularNode.class, DelegateNodeBytecodeEmitter.<LithoCellularNode>instance());
        final DotEmitter<LithoCellularNode> drawn = (node, context, builder) -> builder.trapeziumShape().label("LithostitchedCellular").build();
        DotGenRegistry.REGISTRY.registerExactMatch(LithoCellularNode.class, drawn);
        FixesMixinPlugin.LOG.info("Fix c2me_opencl_lithostitched: Lithostitched's cellular function has a node of its own "
                + "in C2ME's compiler (compiled for the processor as before)");
    }

    private static DelegateNode toAst(CellularDensityFunction function) {
        return function.condition().isPresent() ? new DelegateNode(function) : new LithoCellularNode(function);
    }
}
