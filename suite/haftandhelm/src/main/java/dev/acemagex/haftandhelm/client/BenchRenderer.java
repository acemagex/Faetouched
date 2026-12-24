package dev.acemagex.haftandhelm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.acemagex.haftandhelm.mend.MendingBenchEntity;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;

/** Draws the tool lying flat on the bench's top. */
final class BenchRenderer implements BlockEntityRenderer<MendingBenchEntity> {

    /** Half an item's thickness as it is drawn here, so it lies on the top and not in it. */
    private static final double RESTS = 0.025;
    private static final float SIZE = 0.75F;

    private final ItemRenderer items;

    BenchRenderer(final BlockEntityRendererProvider.Context context) {
        items = context.getItemRenderer();
    }

    @Override
    public void render(final MendingBenchEntity bench, final float partial, final PoseStack pose, final MultiBufferSource buffers, final int light, final int overlay) {
        if (bench.shown().isEmpty() || bench.getLevel() == null) return;
        final double top = Math.max(0, bench.getBlockState().getShape(bench.getLevel(), bench.getBlockPos()).max(Direction.Axis.Y));
        // a full block's own place is dark: the light on it is the light above it
        final int above = LevelRenderer.getLightColor(bench.getLevel(), bench.getBlockPos().above());
        pose.pushPose();
        pose.translate(0.5, top + RESTS, 0.5);
        pose.mulPose(Axis.XP.rotationDegrees(90));
        pose.scale(SIZE, SIZE, SIZE);
        items.renderStatic(bench.shown(), ItemDisplayContext.FIXED, above, overlay, pose, buffers, bench.getLevel(), (int) bench.getBlockPos().asLong());
        pose.popPose();
    }
}
