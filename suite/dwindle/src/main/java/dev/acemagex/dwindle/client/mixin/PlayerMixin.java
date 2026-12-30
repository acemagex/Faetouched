package dev.acemagex.dwindle.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.acemagex.dwindle.body.Body;
import dev.acemagex.dwindle.tiny.Crossed;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A small player steers as little in the air as they walk, flies in creative by a number of its own, and is held only by twigs and threads that they touch. */
@Mixin(Player.class)
abstract class PlayerMixin {

    @WrapMethod(method = "makeStuckInBlock")
    private void dwindle$held(final BlockState by, final Vec3 share, final Operation<Void> own) {
        if (!Crossed.spares((Player) (Object) this, by)) own.call(by, share);
    }

    @ModifyReturnValue(method = "getFlyingSpeed", at = @At("RETURN"))
    private float dwindle$inTheAir(final float own) {
        final Player self = (Player) (Object) this;
        return (float) (own * (self.getAbilities().flying && !self.isPassenger() ? Body.flight(self) : Body.push(self)));
    }
}
