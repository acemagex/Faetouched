package net.faetouched.fixes.fix.c2me;

import com.ishland.c2me.opts.dfc.common.ast.misc.DelegateNode;
import dev.worldgen.lithostitched.impl.worldgen.densityfunction.CellularDensityFunction;

/**
 * Lithostitched's {@code lithostitched:cellular} density function (one without a cell condition) as a node of
 * its own in C2ME's compiler, the way C2ME itself gives the beardifier one: on the processor it is compiled
 * exactly as before, as a call to the function ({@code DelegateNodeBytecodeEmitter}); the node only lets the
 * OpenCL add-on's registry tell it apart from other functions it cannot translate, so the fix's
 * {@link CellularOpenCl} translator can take it (B-231).
 */
public final class LithoCellularNode extends DelegateNode {

    public final CellularDensityFunction cellular;

    public LithoCellularNode(CellularDensityFunction cellular) {
        super(cellular);
        if (cellular.condition().isPresent()) {
            throw new IllegalArgumentException("a cellular function with a cell condition stays a plain delegate");
        }
        this.cellular = cellular;
    }
}
