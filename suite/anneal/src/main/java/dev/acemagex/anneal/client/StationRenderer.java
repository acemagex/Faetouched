package dev.acemagex.anneal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.acemagex.anneal.data.Plate;
import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.station.AnvilEntity;
import dev.acemagex.anneal.station.StationBlock;
import dev.acemagex.anneal.station.StationEntity;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;

/** What lies on a station, flat on its top, in the colour it has there. */
class StationRenderer<T extends StationEntity> implements BlockEntityRenderer<T> {

    private final PieceDrawer drawer;

    StationRenderer(final PieceDrawer drawer) {
        this.drawer = drawer;
    }

    @Override
    public void render(final T station, final float partial, final PoseStack pose, final MultiBufferSource buffers, final int light, final int overlay) {
        if (station instanceof AnvilEntity anvil && !anvil.pattern().isEmpty() && station.getLevel() != null) pattern(anvil, pose, buffers, light);
        if (station.held().isEmpty() || station.getLevel() == null) return;
        // the station's own block may be solid, and dark inside: the light above it is what falls on the piece
        final int above = LevelRenderer.getLightColor(station.getLevel(), station.getBlockPos().above());
        final Optional<Reading> reading = station.reading();
        final Optional<Plate> plate = reading.flatMap(r -> r.work().plate());
        if (plate.isPresent()) {
            if (station instanceof AnvilEntity anvil) {
                Plates.INSTANCE.draw(anvil, plate.get(), reading.get(), partial, pose, buffers, above);
                return;
            }
            pose.pushPose();
            pose.translate(0.5, 1.01, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(-station.getBlockState().getValue(StationBlock.FACING).toYRot()));
            Plates.INSTANCE.lying(plate.get(), reading.get(), pose, buffers, above);
            pose.popPose();
            return;
        }
        pose.pushPose();
        pose.translate(0.5, 1.03, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-station.getBlockState().getValue(StationBlock.FACING).toYRot()));
        pose.mulPose(Axis.XP.rotationDegrees(90));
        pose.scale(0.7f, 0.7f, 0.7f);
        if (reading.isPresent()) drawer.draw(reading.get(), ItemDisplayContext.FIXED, pose, buffers, above);
        else Minecraft.getInstance().getItemRenderer().renderStatic(station.held(), ItemDisplayContext.FIXED, above, OverlayTexture.NO_OVERLAY, pose, buffers, station.getLevel(), 0);
        pose.popPose();
    }

    /** How solid the copy of a pattern is that hangs on a board. */
    private static final float COPY = 0.5f;

    /** The pattern stands on the ground against the anvil's waist, its face to whoever laid it there. One picked on a board is a pale copy. */
    private static void pattern(final AnvilEntity anvil, final PoseStack pose, final MultiBufferSource buffers, final int light) {
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-anvil.side().toYRot()));
        // from here on the near side is toward +z: its foot a little outside the base, its head back under the face of the anvil
        pose.translate(0, 0.01, 0.53);
        pose.mulPose(Axis.XP.rotationDegrees(-14));
        pose.translate(0, 0.3, 0);
        pose.scale(0.6f, 0.6f, 0.6f);
        // an item in a frame looks toward -z
        pose.mulPose(Axis.YP.rotationDegrees(180));
        Minecraft.getInstance().getItemRenderer().renderStatic(anvil.pattern(), ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose,
                anvil.picked().isPresent() ? Pale.through(buffers, COPY) : buffers, anvil.getLevel(), 0);
        pose.popPose();
    }
}
