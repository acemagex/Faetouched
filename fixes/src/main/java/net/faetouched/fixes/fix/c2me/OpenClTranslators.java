package net.faetouched.fixes.fix.c2me;

import com.ishland.c2me.opts.dfc.common.ast.AstNode;
import com.ishland.c2me.opts.dfc.common.ast.integration.lithostitched.misc.RepositionNode;
import com.ishland.c2me.opts.dfc.common.gen.CodeGenRegistry;
import com.ishland.c2me.opts.dfc.common.gen.meta.ValuesMethodDefF64;
import com.ishland.c2me.opts.dfc.common.gen.opencl.OpenCLCEmitter;
import com.ishland.c2me.opts.dfc.common.gen.opencl.OpenCLCGenFunctionContext;
import com.ishland.c2me.opts.dfc.common.gen.opencl.OpenCLCGenFunctionContext.FunctionVariant;

import net.faetouched.fixes.core.FixesMixinPlugin;

/**
 * OpenCL translators for the nodes of this pack's terrain that C2ME's OpenCL add-on (0.4.0-alpha.0.124) has
 * none of (B-231): Lithostitched's shift (a reposition node in C2ME's compiler) and its cellular function
 * ({@link CellularOpenCl}). A world-start survey of every dimension's terrain found no other (2026-12-17): no
 * mix, select or fast noise node is in it, so the fix has no translator for them, and {@link OpenClCoverage}
 * names them if a datapack ever brings one in.
 *
 * <p>Each translator writes OpenCL C that computes exactly what C2ME's own processor code for that node computes
 * (its bytecode emitters in {@code c2me_opts_dfc}, MIT). They are registered in C2ME's compiler's own registry
 * ({@code OpenCLCGenData.REGISTRY}, MIT), the one the add-on fills with its translators for vanilla's nodes,
 * before it is first read ({@code mixin/c2me/OpenCLCGenDataMixin}). Nothing of the add-on (All Rights
 * Reserved) is copied or patched.
 */
public final class OpenClTranslators {

    private OpenClTranslators() {
    }

    /** Called once, when C2ME's compiler's OpenCL registry is made. */
    public static void registerAll(CodeGenRegistry<OpenCLCEmitter<? extends AstNode>> registry) {
        registry.registerExactMatch(RepositionNode.class, Reposition.INSTANCE);
        registry.registerExactMatch(LithoCellularNode.class, CellularOpenCl.INSTANCE);
        FixesMixinPlugin.LOG.info("Fix c2me_opencl_lithostitched: OpenCL translators registered for Lithostitched's shift "
                + "(reposition) and cellular functions");
    }

    /**
     * Lithostitched's shift (and any other reposition): the input sampled at the point the three coordinate
     * functions give, each truncated to an int as Java's {@code (int)} does.
     *
     * <p>On the processor the moved sample is a fresh, single-point one: every cache in the input misses
     * except a flat cache, which answers from the chunk's stored grid when the moved point falls inside it.
     * Here the input is sampled through its uncached variant (sample flags 0, as the add-on itself samples a
     * moved point), which gives the processor's answer for every cache except that flat cache;
     * {@link OpenClCoverage} reports a flat cache under a reposition at world start (this pack has none), so
     * that case cannot pass unnoticed.
     */
    public static final class Reposition implements OpenCLCEmitter<RepositionNode> {
        public static final Reposition INSTANCE = new Reposition();

        private Reposition() {
        }

        @Override
        public String doCLGen(RepositionNode node, OpenCLCGenFunctionContext context, String storeTo) {
            final ValuesMethodDefF64 x = context.newVarF64(node.inputX);
            final ValuesMethodDefF64 y = context.newVarF64(node.inputY);
            final ValuesMethodDefF64 z = context.newVarF64(node.inputZ);
            final ValuesMethodDefF64 input = context.getGlobalContext().newMethodF64(node.input, FunctionVariant.UNCACHED);
            if (input.isConst()) {
                return storeTo + " = " + ClSource.literal(input.constValue()) + ";\n";
            }
            return storeTo + " = " + input.generatedMethod() + "(make_sample_int32_ctx(ctx.const_data, ctx.rw_data, "
                    + ClSource.javaDoubleToInt(context.getDelegateVar(x)) + ", "
                    + ClSource.javaDoubleToInt(context.getDelegateVar(y)) + ", "
                    + ClSource.javaDoubleToInt(context.getDelegateVar(z)) + ", 0u));\n";
        }
    }
}
