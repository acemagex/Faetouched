package dev.acemagex.pollard.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.acemagex.pollard.client.lean.LeanHook;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The game refuses a solid block that is drawn beside its place, since a player would walk into nothing. A tree's wood is let
 * by: one walks into it where it stands.
 */
@Mixin(targets = "net.minecraft.world.level.block.state.BlockBehaviour$BlockStateBase$Cache")
abstract class SolidBlockMixin {

    @ModifyExpressionValue(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;hasOffsetFunction()Z"))
    private boolean pollard$letBy(final boolean beside, final BlockState state) {
        return beside && !LeanHook.moves(state);
    }
}
