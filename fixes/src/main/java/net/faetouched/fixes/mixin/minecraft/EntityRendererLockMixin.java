package net.faetouched.fixes.mixin.minecraft;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Fix {@code renderer_registration_lock}: the game keeps its creature renderers in a plain map, and mods that
 * register theirs in the client setup event do so on several threads at once. Two at the same moment broke the map and
 * stopped the start. Now one goes after the other; nothing else runs inside the lock, and the map is read only later.
 */
@Mixin(EntityRenderers.class)
public abstract class EntityRendererLockMixin {

    @WrapMethod(method = "register")
    private static void faetouched_fixes$oneAtATime(EntityType<?> type, EntityRendererProvider<?> provider,
            Operation<Void> original) {
        synchronized (EntityRenderers.class) {
            original.call(type, provider);
        }
    }
}
