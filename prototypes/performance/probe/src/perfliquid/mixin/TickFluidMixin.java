package perfliquid.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import perfliquid.LiquidWatch;

/** Which liquid the tick list is running. */
@Mixin(ServerLevel.class)
public class TickFluidMixin {
    @Inject(method = "tickFluid", at = @At("HEAD"))
    private void perfliquid$head(BlockPos pos, Fluid fluid, CallbackInfo ci) {
        LiquidWatch.tickHead((ServerLevel) (Object) this, pos, fluid);
    }

    @Inject(method = "tickFluid", at = @At("RETURN"))
    private void perfliquid$end(BlockPos pos, Fluid fluid, CallbackInfo ci) {
        LiquidWatch.tickEnd();
    }
}
