package dev.acemagex.haftandhelm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.acemagex.haftandhelm.mend.MendingBenchEntity;
import java.util.List;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Draws the tool lying flat on the bench's top, or the loose pieces side by side. */
final class BenchRenderer implements BlockEntityRenderer<MendingBenchEntity> {

    /** Half an item's thickness as it is drawn here, so it lies on the top and not in it. */
    private static final double RESTS = 0.025;
    private static final float SIZE = 0.75F;
    /** How far apart loose pieces lie, and how much higher each than the one before: they overlap, and would flicker in one plane. */
    private static final double APART = 0.2;
    private static final double HIGHER = 0.05;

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
        final List<ItemStack> all = bench.shown();
        for (int i = 0; i < all.size(); i++) {
            pose.pushPose();
            pose.translate(0.5 + APART * (i - (all.size() - 1) / 2.0), top + RESTS + HIGHER * i, 0.5);
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.scale(SIZE, SIZE, SIZE);
            items.renderStatic(all.get(i), ItemDisplayContext.FIXED, above, overlay, pose, buffers, bench.getLevel(), (int) bench.getBlockPos().asLong());
            pose.popPose();
        }
    }
}
