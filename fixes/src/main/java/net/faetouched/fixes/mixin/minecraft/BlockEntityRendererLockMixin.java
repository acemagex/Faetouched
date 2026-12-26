package net.faetouched.fixes.mixin.minecraft;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Fix {@code renderer_registration_lock}: the same for the renderers of blocks, which the game keeps in
 * the same kind of map.
 */
@Mixin(BlockEntityRenderers.class)
public abstract class BlockEntityRendererLockMixin {

    @WrapMethod(method = "register")
    private static void faetouched_fixes$oneAtATime(BlockEntityType<?> type, BlockEntityRendererProvider<?> provider,
            Operation<Void> original) {
        synchronized (BlockEntityRenderers.class) {
            original.call(type, provider);
        }
    }
}
