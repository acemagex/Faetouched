package dev.acemagex.qualia.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.acemagex.qualia.client.ClientLook;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * L7, the outline's colour (suite/qualia/docs/look-overlays-and-items.md): a wrap on {@code getTeamColor} in the outline pass, which
 * chains with Citadel's. The game's answer is always asked; a look file's glow colour, when one holds, replaces it.
 */
@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {

    @WrapOperation(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getTeamColor()I"))
    private int qualia$glowColour(final Entity entity, final Operation<Integer> original) {
        return ClientLook.glowColour(entity, original.call(entity));
    }
}
