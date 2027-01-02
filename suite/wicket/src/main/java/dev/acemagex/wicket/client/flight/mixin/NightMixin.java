package dev.acemagex.wicket.client.flight.mixin;

import dev.acemagex.wicket.client.flight.Air;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The castle's least light for a shader pack. Iris asks this method for everybody, also for who has no such effect, and the pack
 * adds the answer as a faint blue light. The game itself asks only for those who have it, and is answered as ever.
 */
@Mixin(GameRenderer.class)
public abstract class NightMixin {

    @Inject(method = "getNightVisionScale", at = @At("HEAD"), cancellable = true)
    private static void wicketFlight$least(final LivingEntity of, final float part, final CallbackInfoReturnable<Float> ci) {
        final double least = Air.light(of.level());
        if (least > 0 && !of.hasEffect(MobEffects.NIGHT_VISION)) ci.setReturnValue((float) least);
    }
}
