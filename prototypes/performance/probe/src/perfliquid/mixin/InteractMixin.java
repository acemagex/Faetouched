package perfliquid.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidInteractionRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import perfliquid.LiquidWatch;

/** A liquid looking at its neighbours for a reaction, and whether one happened. */
@Mixin(value = FluidInteractionRegistry.class, remap = false)
public class InteractMixin {
    @Inject(method = "canInteract", at = @At("HEAD"))
    private static void perfliquid$head(Level level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        LiquidWatch.lookHead(pos);
    }

    @Inject(method = "canInteract", at = @At("RETURN"))
    private static void perfliquid$end(Level level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        LiquidWatch.lookEnd(cir.getReturnValueZ());
    }
}
