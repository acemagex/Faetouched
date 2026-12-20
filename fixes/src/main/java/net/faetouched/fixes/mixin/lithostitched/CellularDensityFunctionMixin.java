package net.faetouched.fixes.mixin.lithostitched;

import java.util.Optional;

import dev.worldgen.lithostitched.impl.LithostitchedInternalHooks;
import dev.worldgen.lithostitched.impl.worldgen.densityfunction.CellularDensityFunction;
import net.faetouched.fixes.fix.lithostitched.CellularCells;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fix {@code litho_cellular_cells}: {@code sample2D} and {@code sample3D} answer from
 * {@link CellularCells}, which remembers the cell points instead of drawing them again for every
 * sample. A function with a cell {@code condition} keeps the original code. In verify mode the
 * original runs as it is and its result is compared with {@link CellularCells}'s.
 */
@Mixin(value = CellularDensityFunction.class, remap = false)
public abstract class CellularDensityFunctionMixin {

    @Shadow
    @Final
    private Optional<CellularDensityFunction.CellCondition> condition;

    @Shadow
    @Final
    private CellularDensityFunction.GridDimensions gridDimensions;

    @Shadow
    @Final
    private float jitter;

    @Shadow
    @Final
    private CellularDensityFunction.ReturnType returnType;

    @Shadow
    @Final
    private int salt;

    @Inject(method = "sample2D(II)D", at = @At("HEAD"), cancellable = true)
    private void faetouched_fixes$remembered2D(int blockX, int blockZ, CallbackInfoReturnable<Double> cir) {
        if (CellularCells.VERIFY || this.condition.isPresent()) {
            return;
        }
        cir.setReturnValue(this.faetouched_fixes$ours2D(blockX, blockZ));
    }

    @Inject(method = "sample2D(II)D", at = @At("RETURN"))
    private void faetouched_fixes$verify2D(int blockX, int blockZ, CallbackInfoReturnable<Double> cir) {
        if (!CellularCells.VERIFY || this.condition.isPresent()) {
            return;
        }
        CellularCells.verified(this.faetouched_fixes$ours2D(blockX, blockZ), cir.getReturnValueD(), this, blockX, 0, blockZ);
    }

    @Inject(method = "sample3D(III)D", at = @At("HEAD"), cancellable = true)
    private void faetouched_fixes$remembered3D(int blockX, int blockY, int blockZ, CallbackInfoReturnable<Double> cir) {
        if (CellularCells.VERIFY || this.condition.isPresent()) {
            return;
        }
        cir.setReturnValue(this.faetouched_fixes$ours3D(blockX, blockY, blockZ));
    }

    @Inject(method = "sample3D(III)D", at = @At("RETURN"))
    private void faetouched_fixes$verify3D(int blockX, int blockY, int blockZ, CallbackInfoReturnable<Double> cir) {
        if (!CellularCells.VERIFY || this.condition.isPresent()) {
            return;
        }
        CellularCells.verified(this.faetouched_fixes$ours3D(blockX, blockY, blockZ), cir.getReturnValueD(), this, blockX, blockY, blockZ);
    }

    @Unique
    private double faetouched_fixes$ours2D(int blockX, int blockZ) {
        return CellularCells.sample2D(LithostitchedInternalHooks.WORLD_SEED, this.gridDimensions.horizontal(), this.jitter,
                this.salt, this.returnType.ordinal(), blockX, blockZ);
    }

    @Unique
    private double faetouched_fixes$ours3D(int blockX, int blockY, int blockZ) {
        return CellularCells.sample3D(LithostitchedInternalHooks.WORLD_SEED, this.gridDimensions.horizontal(),
                this.gridDimensions.vertical(), this.jitter, this.salt, this.returnType.ordinal(), blockX, blockY, blockZ);
    }
}
