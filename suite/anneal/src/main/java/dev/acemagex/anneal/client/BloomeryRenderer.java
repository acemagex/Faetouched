package dev.acemagex.anneal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.rules.Metal;
import dev.acemagex.anneal.station.BloomeryBlock;
import dev.acemagex.anneal.station.BloomeryEntity;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/** The charge in a bloomery's mouth: a heap that sinks layer by layer and glows as the flame does, and the pieces once they are done. */
final class BloomeryRenderer implements BlockEntityRenderer<BloomeryEntity> {

    /** What the heap is drawn with until it has a picture of its own. */
    private static final ResourceLocation HEAP = ResourceLocation.withDefaultNamespace("block/raw_iron_block");
    private static final float IN = 3 / 16f;
    private static final float OUT = 13 / 16f;
    /** How high one layer stands. */
    private static final float LAYER = 1.5f / 16;
    /** How high what came out of it can reach, a block at the most. */
    private static final float RESULT = 0.25f;

    private final PieceDrawer drawer;

    BloomeryRenderer(final PieceDrawer drawer) {
        this.drawer = drawer;
    }

    /** With what stands over the block, or it would be gone from the screen as soon as the block itself is. */
    @Override
    public AABB getRenderBoundingBox(final BloomeryEntity furnace) {
        return new AABB(furnace.getBlockPos()).expandTowards(0, furnace.pieces().isEmpty() ? LAYER * furnace.unformed() : RESULT, 0);
    }

    @Override
    public void render(final BloomeryEntity furnace, final float partial, final PoseStack pose, final MultiBufferSource buffers, final int light, final int overlay) {
        if (furnace.getLevel() == null) return;
        final int above = LevelRenderer.getLightColor(furnace.getLevel(), furnace.getBlockPos().above());
        if (!furnace.pieces().isEmpty()) piece(furnace, furnace.pieces().getFirst(), pose, buffers, above);
        else if (furnace.unformed() > 0) heap(furnace, pose, buffers, above);
    }

    private void piece(final BloomeryEntity furnace, final ItemStack stack, final PoseStack pose, final MultiBufferSource buffers, final int light) {
        final Optional<Reading> reading = Reading.inAir(AnnealData.client(), stack, furnace.getLevel().getGameTime());
        pose.pushPose();
        pose.translate(0.5, 1.03, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-furnace.getBlockState().getValue(BloomeryBlock.FACING).toYRot()));
        pose.mulPose(Axis.XP.rotationDegrees(90));
        pose.scale(0.7f, 0.7f, 0.7f);
        if (reading.isPresent()) drawer.draw(reading.get(), ItemDisplayContext.FIXED, pose, buffers, light);
        else Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, furnace.getLevel(), 0);
        pose.popPose();
    }

    private static void heap(final BloomeryEntity furnace, final PoseStack pose, final MultiBufferSource buffers, final int light) {
        final TextureAtlasSprite picture = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(HEAP);
        int colour = 0xFFFFFFFF;
        int lit = light;
        int overlay = OverlayTexture.NO_OVERLAY;
        if (furnace.burn().isPresent() && furnace.rules().isPresent()) {
            final BloomeryEntity.Rules rules = furnace.rules().get();
            final double flame = furnace.burn().get().flame(rules.furnace(), rules.smelt());
            final Metal metal = rules.metal();
            colour = 0xFF000000 | metal.colour(flame);
            lit = PieceDrawer.lit(light, metal.glow(flame));
            overlay = OverlayTexture.pack((float) metal.whiteness(flame), false);
        }
        final float top = 1 + LAYER * furnace.unformed();
        final VertexConsumer out = buffers.getBuffer(Sheets.cutoutBlockSheet());
        final Box box = new Box(out, pose, picture, colour, lit, overlay);
        box.corner(IN, top, IN, IN, IN, Direction.UP);
        box.corner(IN, top, OUT, IN, OUT, Direction.UP);
        box.corner(OUT, top, OUT, OUT, OUT, Direction.UP);
        box.corner(OUT, top, IN, OUT, IN, Direction.UP);
        box.side(IN, IN, OUT, IN, top, Direction.NORTH);
        box.side(OUT, IN, OUT, OUT, top, Direction.EAST);
        box.side(OUT, OUT, IN, OUT, top, Direction.SOUTH);
        box.side(IN, OUT, IN, IN, top, Direction.WEST);
    }

    private record Box(VertexConsumer out, PoseStack pose, TextureAtlasSprite picture, int colour, int light, int overlay) {

        /** One wall of the heap, from the block's top up. */
        void side(final float x, final float z, final float toX, final float toZ, final float top, final Direction faces) {
            corner(x, top, z, 0, 0, faces);
            corner(toX, top, toZ, 1, 0, faces);
            corner(toX, 1, toZ, 1, top - 1, faces);
            corner(x, 1, z, 0, top - 1, faces);
        }

        void corner(final float x, final float y, final float z, final float u, final float v, final Direction faces) {
            out.addVertex(pose.last(), x, y, z).setColor(colour).setUv(picture.getU(u), picture.getV(v)).setOverlay(overlay).setLight(light)
                    .setNormal(pose.last(), faces.getStepX(), faces.getStepY(), faces.getStepZ());
        }
    }
}
