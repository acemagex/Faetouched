package dev.acemagex.wicket.client.flight.mixin;

import dev.acemagex.wicket.client.flight.Air;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The castle is drawn as far as its land goes. The player's setting itself is never touched, so a world is drawn as they chose. */
@Mixin(Options.class)
public abstract class OptionsMixin {

    @Inject(method = "getEffectiveRenderDistance", at = @At("RETURN"), cancellable = true)
    private void wicketFlight$range(final CallbackInfoReturnable<Integer> ci) {
        final int own = ci.getReturnValueI(), range = Air.range(own);
        if (range != own) ci.setReturnValue(range);
    }
}
