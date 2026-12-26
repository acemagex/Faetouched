package dev.acemagex.pollard.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.acemagex.pollard.client.lean.SeenPick;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * What the crosshair is on: the tree block that is seen there. While the game looks whether a creature is nearer it knows the
 * place that is seen; what it keeps is the hit on the block as it stands. It comes after the mods that change what is given
 * back, as Cut Through does, since one of them may put back the hit that was seen.
 */
@Mixin(value = GameRenderer.class, priority = 1500)
abstract class PickMixin {

    @Unique
    private static final String PICK = "pick(Lnet/minecraft/world/entity/Entity;DDF)Lnet/minecraft/world/phys/HitResult;";

    @WrapOperation(method = PICK, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;pick(DFZ)Lnet/minecraft/world/phys/HitResult;"))
    private HitResult pollard$seen(final Entity who, final double reach, final float partial, final boolean fluids, final Operation<HitResult> own) {
        return SeenPick.seen(own.call(who, reach, partial, fluids), who, reach, partial, fluids);
    }

    @ModifyReturnValue(method = PICK, at = @At("RETURN"))
    private HitResult pollard$stands(final HitResult seen, final Entity who, final double blocks, final double creatures, final float partial) {
        return SeenPick.stands(seen, who, blocks, partial);
    }
}
