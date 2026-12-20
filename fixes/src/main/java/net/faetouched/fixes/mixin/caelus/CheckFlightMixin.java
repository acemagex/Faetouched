package net.faetouched.fixes.mixin.caelus;

import com.illusivesoulworks.caelus.mixin.util.ClientMixinHooks;
import net.faetouched.fixes.fix.caelus.FlightGate;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Fix {@code caelus_flight_gate}: replaces Caelus's flight start with {@link FlightGate#checkFlight}. */
@Mixin(value = ClientMixinHooks.class, remap = false)
public abstract class CheckFlightMixin {

    @Inject(method = "checkFlight()Z", at = @At("HEAD"), cancellable = true)
    private static void faetouched_fixes$checkFlight(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(FlightGate.checkFlight(Minecraft.getInstance().player));
    }
}
