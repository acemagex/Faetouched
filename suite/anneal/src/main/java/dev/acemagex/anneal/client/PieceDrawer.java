package dev.acemagex.anneal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.data.Plate;
import dev.acemagex.anneal.piece.AnnealItems;
import dev.acemagex.anneal.piece.PieceItem;
import dev.acemagex.anneal.piece.PieceState;
import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.rules.Metal;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Draws a piece as the item its work names ({@code look}), or as its blank while that is open ({@link PieceItem#shown}), tinted by its heat and lit by its glow: wherever the game draws
 * the stack, and lying on a station. The colour is worked out as it is drawn, so nothing is sent while a piece cools.
 */
final class PieceDrawer extends BlockEntityWithoutLevelRenderer {

    /** How much hotter than its edge the back of a blade lying by the fire is, in degrees: about two temper colours. For the drawing only. */
    private static final double AHEAD = 45;

    private final Minecraft mc = Minecraft.getInstance();
    private final RandomSource random = RandomSource.create();

    PieceDrawer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(final ItemStack stack, final ItemDisplayContext context, final PoseStack pose, final MultiBufferSource buffers, final int light, final int overlay) {
        final PieceState state = stack.get(AnnealItems.PIECE_STATE.get());
        final Optional<Reading> reading = mc.level == null ? Optional.empty() : Reading.inAir(AnnealData.client(), stack, mc.level.getGameTime());
        pose.pushPose();
        pose.translate(0.5f, 0.5f, 0.5f);
        if (reading.isPresent()) draw(reading.get(), context, pose, buffers, light);
        else mc.getItemRenderer().renderStatic(new ItemStack(AnnealItems.BLADE_BLANK.get()), context, light, OverlayTexture.NO_OVERLAY, pose, buffers, mc.level, state == null ? 0 : state.hashCode());
        pose.popPose();
    }

    /** The piece at the pose's origin, as an item is drawn there. */
    void draw(final Reading r, final ItemDisplayContext context, final PoseStack pose, final MultiBufferSource buffers, final int light) {
        final Metal metal = r.metal();
        final double degrees = r.now().degrees();
        final ItemStack shown = new ItemStack(PieceItem.shown(AnnealData.client(), r.work(), r.now().blows()));
        final boolean left = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        if (r.work().plate().isPresent()) {
            sheet(r, shown, context, left, pose, buffers, light);
            return;
        }
        final int glowing = metal.colour(degrees);
        final double peak = r.now().quenched().peak();
        final int edge = r.now().quenched().hard() ? metal.temper().colour(peak, glowing) : glowing;
        final int back = r.now().quenched().hard() ? metal.temper().colour(peak + AHEAD, glowing) : glowing;
        final int lit = lit(light, metal.glow(degrees));
        pose.pushPose();
        final BakedModel model = ClientHooks.handleCameraTransforms(pose, mc.getItemRenderer().getModel(shown, mc.level, null, 0), context, left);
        pose.translate(-0.5f, -0.5f, -0.5f);
        for (final BakedModel pass : model.getRenderPasses(shown, true)) {
            for (final RenderType type : pass.getRenderTypes(shown, true)) {
                final VertexConsumer out = buffers.getBuffer(type);
                for (final Direction side : Direction.values()) quads(pass, side, pose, out, edge, back, lit);
                quads(pass, null, pose, out, edge, back, lit);
            }
        }
        pose.popPose();
    }

    /** A plate is drawn as it is bent, wherever the item it is named for would be: its upper side to the front. */
    private void sheet(final Reading r, final ItemStack shown, final ItemDisplayContext context, final boolean left, final PoseStack pose, final MultiBufferSource buffers, final int light) {
        final Plate plate = r.work().plate().orElseThrow();
        final float size = (float) (0.9 / Math.max(plate.plan().form().width(), plate.plan().form().length()));
        pose.pushPose();
        ClientHooks.handleCameraTransforms(pose, mc.getItemRenderer().getModel(shown, mc.level, null, 0), context, left);
        // in a slot it leans back, so that its bend shows
        pose.mulPose(Axis.XP.rotationDegrees(context == ItemDisplayContext.GUI ? 55 : 90));
        pose.scale(size, size, size);
        Plates.INSTANCE.lying(plate, r, pose, buffers, light);
        pose.popPose();
    }

    /** Each corner in its own colour: the back is the picture's top left, the edge its bottom right, as a blade is drawn from corner to corner. */
    private void quads(final BakedModel model, final Direction side, final PoseStack pose, final VertexConsumer out, final int edge, final int back, final int light) {
        random.setSeed(42);
        for (final BakedQuad quad : model.getQuads(null, side, random, ModelData.EMPTY, null)) {
            if (edge == back) {
                out.putBulkData(pose.last(), quad, (edge >> 16 & 0xFF) / 255f, (edge >> 8 & 0xFF) / 255f, (edge & 0xFF) / 255f, 1, light, OverlayTexture.NO_OVERLAY, true);
                continue;
            }
            final int[] data = quad.getVertices();
            final int size = data.length / 4;
            final Vec3i normal = quad.getDirection().getNormal();
            for (int v = 0; v < 4; v++) {
                final int i = v * size;
                final float x = Float.intBitsToFloat(data[i]);
                final float y = Float.intBitsToFloat(data[i + 1]);
                final int colour = Metal.mix(edge, back, Math.clamp((1 - x + y) / 2, 0, 1));
                out.addVertex(pose.last(), x, y, Float.intBitsToFloat(data[i + 2])).setColor(0xFF000000 | colour)
                        .setUv(Float.intBitsToFloat(data[i + 4]), Float.intBitsToFloat(data[i + 5])).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                        .setNormal(pose.last(), normal.getX(), normal.getY(), normal.getZ());
            }
        }
    }

    /** The light a glowing thing is drawn in: its own where that is brighter than the room's. */
    static int lit(final int light, final double glow) {
        return LightTexture.pack(Math.max(LightTexture.block(light), (int) Math.round(15 * glow)), LightTexture.sky(light));
    }
}
