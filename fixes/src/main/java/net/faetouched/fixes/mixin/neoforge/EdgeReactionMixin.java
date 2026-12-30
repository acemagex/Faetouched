package net.faetouched.fixes.mixin.neoforge;

import net.faetouched.fixes.fix.neoforge.EdgeReaction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidInteractionRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fix {@code neoforge_edge_reactions}: a liquid beside land that isn't made looks for its reaction later (see
 * {@link EdgeReaction}). Saying "it reacted" keeps the liquid from flowing on in the meantime.
 */
@Mixin(value = FluidInteractionRegistry.class, remap = false)
public abstract class EdgeReactionMixin {

    @Inject(method = "canInteract", at = @At("HEAD"), cancellable = true, remap = false)
    private static void faetouched_fixes$putOffBesideUnmadeLand(Level level, BlockPos pos,
            CallbackInfoReturnable<Boolean> cir) {
        if (EdgeReaction.putOff(level, pos, FluidInteractionsAccessor.faetouched_fixes$interactions().keySet())) {
            cir.setReturnValue(true);
        }
    }
}
