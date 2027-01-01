package net.faetouched.fixes.mixin.lithostitched;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.worldgen.lithostitched.impl.worldgen.densityfunction.CellularDensityFunction;
import net.faetouched.fixes.fix.lithostitched.StandInSeed;
import net.minecraft.world.level.levelgen.DensityFunction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fix {@code world_preview_own_land}: a cell function built for a stand-in samples with that one's seed. A world's
 * random state builds each of its functions anew ({@code mapAll}), so none is shared between two seeds.
 */
@Mixin(value = CellularDensityFunction.class, remap = false)
public abstract class CellularSeedMixin implements StandInSeed.Own {

    @Unique
    private Long faetouched_fixes$own;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void faetouched_fixes$keepSeed(CallbackInfo ci) {
        faetouched_fixes$own = StandInSeed.current();
    }

    /** A copy made later, on a thread that makes no stand-in, belongs to the same seed. */
    @ModifyReturnValue(method = "mapAll", at = @At("RETURN"))
    private DensityFunction faetouched_fixes$handSeedOn(DensityFunction copy) {
        if (faetouched_fixes$own != null && copy instanceof StandInSeed.Own own) {
            own.faetouched_fixes$keep(faetouched_fixes$own);
        }
        return copy;
    }

    @ModifyExpressionValue(method = {"sample2D", "sample3D"}, at = @At(value = "FIELD",
            target = "Ldev/worldgen/lithostitched/impl/LithostitchedInternalHooks;WORLD_SEED:J"))
    private long faetouched_fixes$withItsSeed(long worldSeed) {
        return faetouched_fixes$seedOr(worldSeed);
    }

    @Unique
    @Override
    public long faetouched_fixes$seedOr(long worldSeed) {
        return faetouched_fixes$own == null ? worldSeed : faetouched_fixes$own;
    }

    @Unique
    @Override
    public void faetouched_fixes$keep(long seed) {
        faetouched_fixes$own = seed;
    }
}
