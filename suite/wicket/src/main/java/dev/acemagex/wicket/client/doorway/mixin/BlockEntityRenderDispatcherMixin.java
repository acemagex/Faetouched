package dev.acemagex.wicket.client.doorway.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.acemagex.wicket.client.doorway.Sight;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Chests, signs and the like are not drawn with the land. */
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityRenderDispatcherMixin {

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void wicket$beforeTheDoor(final BlockEntity b, final float part, final PoseStack pose, final MultiBufferSource out, final CallbackInfo ci) {
        if (Sight.leavesOut(new AABB(b.getBlockPos()))) ci.cancel();
    }
}
