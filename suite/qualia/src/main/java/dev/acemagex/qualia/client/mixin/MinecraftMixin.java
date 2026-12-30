package dev.acemagex.qualia.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.acemagex.qualia.client.ClientLook;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * L7, whether an outline is drawn (suite/qualia/docs/look-overlays-and-items.md): the game's one question "does this entity glow?" also
 * answers yes when a look file's glow holds. It only adds a yes; the answer is one get on an immutable snapshot, so it is
 * safe on EntityCulling's thread.
 */
@Mixin(Minecraft.class)
abstract class MinecraftMixin {

    @ModifyReturnValue(method = "shouldEntityAppearGlowing", at = @At("RETURN"))
    private boolean qualia$glow(final boolean original, final Entity entity) {
        return original || ClientLook.glows(entity);
    }
}
