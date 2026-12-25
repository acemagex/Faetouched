package dev.acemagex.anneal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.acemagex.anneal.station.TroughEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

/** The trough's fluid, level with a full cauldron's, and what lies over it. */
final class TroughRenderer extends StationRenderer<TroughEntity> {

    private static final float IN = 2 / 16f;
    private static final float OUT = 14 / 16f;
    private static final float TOP = 15 / 16f;

    TroughRenderer(final PieceDrawer drawer) {
        super(drawer);
    }

    @Override
    public void render(final TroughEntity trough, final float partial, final PoseStack pose, final MultiBufferSource buffers, final int light, final int overlay) {
        if (!trough.fluid().isEmpty() && trough.getLevel() != null) {
            fluid(trough.fluid(), pose, buffers, LevelRenderer.getLightColor(trough.getLevel(), trough.getBlockPos().above()));
        }
        super.render(trough, partial, pose, buffers, light, overlay);
    }

    private static void fluid(final FluidStack fluid, final PoseStack pose, final MultiBufferSource buffers, final int light) {
        final IClientFluidTypeExtensions looks = IClientFluidTypeExtensions.of(fluid.getFluid());
        final TextureAtlasSprite picture = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(looks.getStillTexture(fluid));
        final int colour = looks.getTintColor(fluid);
        final VertexConsumer out = buffers.getBuffer(Sheets.translucentCullBlockSheet());
        corner(out, pose, picture, colour, light, IN, IN);
        corner(out, pose, picture, colour, light, IN, OUT);
        corner(out, pose, picture, colour, light, OUT, OUT);
        corner(out, pose, picture, colour, light, OUT, IN);
    }

    private static void corner(final VertexConsumer out, final PoseStack pose, final TextureAtlasSprite picture, final int colour, final int light, final float x, final float z) {
        out.addVertex(pose.last(), x, TOP, z).setColor(colour).setUv(picture.getU(x), picture.getV(z)).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose.last(), 0, 1, 0);
    }
}
