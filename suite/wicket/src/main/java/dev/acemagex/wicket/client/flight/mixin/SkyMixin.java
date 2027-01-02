package dev.acemagex.wicket.client.flight.mixin;

import dev.acemagex.wicket.client.flight.Air;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The castle's own sky, where it has one. Whoever builds land asks here for each face. A shader pack asks here too, by way of Iris: for the height of the clouds and the colour of the sky. */
@Mixin(ClientLevel.class)
public abstract class SkyMixin {

    @Inject(method = "effects", at = @At("HEAD"), cancellable = true)
    private void wicketFlight$heaven(final CallbackInfoReturnable<DimensionSpecialEffects> ci) {
        final DimensionSpecialEffects own = Air.heaven((ClientLevel) (Object) this);
        if (own != null) ci.setReturnValue(own);
    }

    @Inject(method = "getSkyColor", at = @At("HEAD"), cancellable = true)
    private void wicketFlight$colour(final Vec3 at, final float part, final CallbackInfoReturnable<Vec3> ci) {
        final Vec3 own = Air.colour((ClientLevel) (Object) this);
        if (own != null) ci.setReturnValue(own);
    }
}
