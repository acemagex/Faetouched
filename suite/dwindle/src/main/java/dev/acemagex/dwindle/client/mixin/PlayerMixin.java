package dev.acemagex.dwindle.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.acemagex.dwindle.body.Body;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A small player steers as little in the air as they walk, and flies in creative by a number of its own. */
@Mixin(Player.class)
abstract class PlayerMixin {

    @ModifyReturnValue(method = "getFlyingSpeed", at = @At("RETURN"))
    private float dwindle$inTheAir(final float own) {
        final Player self = (Player) (Object) this;
        return (float) (own * (self.getAbilities().flying && !self.isPassenger() ? Body.flight(self) : Body.push(self)));
    }
}
