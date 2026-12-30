package dev.acemagex.pollard.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.acemagex.pollard.client.lean.SeenBlock;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** The outline of the block that is looked at lies on a tree's block as it is seen. */
@Mixin(LevelRenderer.class)
abstract class OutlineMixin {

    @Shadow
    @Nullable
    private ClientLevel level;

    @WrapMethod(method = "renderHitOutline")
    private void pollard$onto(final PoseStack pose, final VertexConsumer out, final Entity who, final double x, final double y, final double z,
            final BlockPos at, final BlockState state, final Operation<Void> own) {
        final boolean moved = SeenBlock.outline(pose, level, state, at, x, y, z);
        own.call(pose, out, who, x, y, z, at, state);
        if (moved) pose.popPose();
    }
}
