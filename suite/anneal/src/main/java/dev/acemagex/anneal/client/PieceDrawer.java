package dev.acemagex.anneal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.piece.AnnealItems;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Draws a piece as the item its work names ({@code look}), tinted by its heat and lit by its glow: wherever the game draws
 * the stack, and lying on a station. The colour is worked out as it is drawn, so nothing is sent while a piece cools.
 */
final class PieceDrawer extends BlockEntityWithoutLevelRenderer {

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
        draw(r.work().look(), r.metal(), r.now().degrees(), context, pose, buffers, light);
    }

    private void draw(final Item look, final Metal metal, final double degrees, final ItemDisplayContext context, final PoseStack pose, final MultiBufferSource buffers, final int light) {
        final ItemStack shown = new ItemStack(look);
        final boolean left = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        final int colour = metal.colour(degrees);
        final int lit = lit(light, metal.glow(degrees));
        pose.pushPose();
        final BakedModel model = ClientHooks.handleCameraTransforms(pose, mc.getItemRenderer().getModel(shown, mc.level, null, 0), context, left);
        pose.translate(-0.5f, -0.5f, -0.5f);
        for (final BakedModel pass : model.getRenderPasses(shown, true)) {
            for (final RenderType type : pass.getRenderTypes(shown, true)) {
                final VertexConsumer out = buffers.getBuffer(type);
                for (final Direction side : Direction.values()) quads(pass, side, pose, out, colour, lit);
                quads(pass, null, pose, out, colour, lit);
            }
        }
        pose.popPose();
    }

    private void quads(final BakedModel model, final Direction side, final PoseStack pose, final VertexConsumer out, final int colour, final int light) {
        random.setSeed(42);
        for (final BakedQuad quad : model.getQuads(null, side, random, ModelData.EMPTY, null)) {
            out.putBulkData(pose.last(), quad, (colour >> 16 & 0xFF) / 255f, (colour >> 8 & 0xFF) / 255f, (colour & 0xFF) / 255f, 1, light, OverlayTexture.NO_OVERLAY, true);
        }
    }

    /** The light a glowing thing is drawn in: its own where that is brighter than the room's. */
    static int lit(final int light, final double glow) {
        return LightTexture.pack(Math.max(LightTexture.block(light), (int) Math.round(15 * glow)), LightTexture.sky(light));
    }
}
