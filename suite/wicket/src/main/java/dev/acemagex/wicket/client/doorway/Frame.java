package dev.acemagex.wicket.client.doorway;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import dev.acemagex.wicket.doorway.Doorway;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.RenderTypeHelper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.pipeline.VertexConsumerWrapper;
import org.joml.Matrix4f;

/**
 * The stones round the opening of the castle's door, drawn where such a door stands free in a world. They are those of the
 * castle that this game was in last, or Wicket's own. In that world they are no blocks: nobody bumps into them and nothing is
 * saved. To the game's drawer of blocks this is a little land of its own, which holds the frame and nothing else.
 */
final class Frame implements BlockAndTintGetter {

    private static final Doorway CASTLE = Doorway.CASTLE;
    /** In the row of blocks that the door's plane runs through. */
    private static final double IN_THE_STONES = 0.25;

    private Map<BlockPos, BlockState> stones = own();
    /** The world they are drawn in just now, and how bright it is before the door there. */
    private ClientLevel level;
    private int sky, lamps;

    /** The places for the frame: one block to each side and above, and the opening itself, whose corners may be filled. */
    private static Iterable<BlockPos> places() {
        final Set<BlockPos> all = new HashSet<>();
        for (double right = -(CASTLE.wide() + 1) / 2; right <= CASTLE.wide() / 2 + 1; right++)
            for (double up = 0.5; up < CASTLE.high() + 1; up++) all.add(BlockPos.containing(CASTLE.point(right, up, IN_THE_STONES)));
        return all;
    }

    /** As in Wicket's own castle. */
    private static Map<BlockPos, BlockState> own() {
        final Map<BlockPos, BlockState> own = new HashMap<>();
        final double side = (CASTLE.wide() + 1) / 2;
        for (final BlockPos p : places()) {
            final Doorway.Place at = CASTLE.place(Vec3.atCenterOf(p));
            final boolean corner = Math.abs(at.right()) > side - 1.5 && at.up() > CASTLE.high() - 1;
            if (Math.abs(at.right()) > side - 0.5 || at.up() > CASTLE.high()) own.put(p, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
            else if (corner) own.put(p, Blocks.POLISHED_DEEPSLATE_STAIRS.defaultBlockState().setValue(StairBlock.HALF, Half.TOP).setValue(StairBlock.FACING, at.right() < 0 ? Direction.WEST : Direction.EAST));
        }
        return own;
    }

    /** Takes them from the castle. Whether its land is there already. */
    boolean look(final ClientLevel castle) {
        final Map<BlockPos, BlockState> seen = new HashMap<>();
        for (final BlockPos p : places()) {
            if (!castle.hasChunkAt(p)) return false;
            final BlockState b = castle.getBlockState(p);
            if (!b.isAir()) seen.put(p, b);
        }
        if (seen.isEmpty()) return false;
        stones = seen;
        return true;
    }

    /**
     * Among the game's own moving blocks, so that a shader pack lights them as it lights those.
     *
     * @param door where it stands in this world, as for somebody who walks back through it
     * @param size about its middle
     */
    void draw(final ClientLevel in, final Vec3 eye, final Doorway door, final double size) {
        if (size <= 0) return;
        final MultiBufferSource.BufferSource to = Minecraft.getInstance().renderBuffers().bufferSource();
        final Set<RenderType> used = new HashSet<>();
        each(in, eye, door, size, new PoseStack(), t -> {
            final RenderType as = RenderTypeHelper.getMovingBlockRenderType(t);
            used.add(as);
            return to.getBuffer(as);
        });
        used.forEach(to::endBatch);
    }

    /**
     * Over the finished picture, in the light that the game itself gives to blocks. For {@link Pane#plainly}.
     *
     * @param there  how much there is to be seen of them, 0 to 1
     * @param nearer the share of their distance from the eye at which they are drawn
     */
    void plain(final ClientLevel in, final Matrix4f view, final Vec3 eye, final Doorway door, final double there, final double size, final float nearer) {
        if (there <= 0 || size <= 0) return;
        final PoseStack pose = new PoseStack();
        pose.scale(nearer, nearer, nearer);
        pose.mulPose(view);
        final BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
        final VertexConsumer faint = new Faint(b, (float) there);
        each(in, eye, door, size, pose, t -> faint);
        final MeshData mesh = b.build();
        if (mesh == null) return;
        final Minecraft mc = Minecraft.getInstance();
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getRendertypeTranslucentShader);
        mc.getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).setFilter(false, true);
        RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_BLOCKS);
        mc.gameRenderer.lightTexture().turnOnLightLayer();
        BufferUploader.drawWithShader(mesh);
        mc.gameRenderer.lightTexture().turnOffLightLayer();
        RenderSystem.disableBlend();
    }

    private void each(final ClientLevel in, final Vec3 eye, final Doorway door, final double size, final PoseStack pose, final Function<RenderType, VertexConsumer> into) {
        final BlockPos before = BlockPos.containing(door.point(0, 1, 0));
        level = in;
        sky = in.getBrightness(LightLayer.SKY, before);
        lamps = in.getBrightness(LightLayer.BLOCK, before);
        final Vec3 at = door.middle().subtract(eye), middle = CASTLE.middle();
        pose.translate(at.x, at.y, at.z);
        // whoever comes out of the castle looks the other way than one who walks back
        pose.mulPose(Axis.YP.rotationDegrees(CASTLE.yaw() + 180 - door.yaw()));
        pose.scale((float) size, (float) size, (float) size);
        pose.translate(-middle.x, -middle.y, -middle.z);
        final BlockRenderDispatcher models = Minecraft.getInstance().getBlockRenderer();
        stones.forEach((p, b) -> {
            final BakedModel m = models.getBlockModel(b);
            final long seed = b.getSeed(p);
            pose.pushPose();
            pose.translate(p.getX(), p.getY(), p.getZ());
            for (final RenderType t : m.getRenderTypes(b, RandomSource.create(seed), ModelData.EMPTY))
                models.getModelRenderer().tesselateBlock(this, m, b, p, pose, into.apply(t), true, RandomSource.create(), seed, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, t);
            pose.popPose();
        });
    }

    /** The same, but only partly there. */
    private static final class Faint extends VertexConsumerWrapper {

        private final float there;

        Faint(final VertexConsumer to, final float there) {
            super(to);
            this.there = there;
        }

        @Override
        public VertexConsumer setColor(final int r, final int g, final int b, final int a) {
            super.setColor(r, g, b, Math.round(a * there));
            return this;
        }
    }

    // ---------------------------------------------------------------- the little land

    @Override
    public BlockState getBlockState(final BlockPos p) {
        return stones.getOrDefault(p, Blocks.AIR.defaultBlockState());
    }

    @Override
    public FluidState getFluidState(final BlockPos p) {
        return getBlockState(p).getFluidState();
    }

    @Override
    public BlockEntity getBlockEntity(final BlockPos p) {
        return null;
    }

    @Override
    public float getShade(final Direction d, final boolean shaded) {
        return level.getShade(d, shaded);
    }

    @Override
    public LevelLightEngine getLightEngine() {
        return level.getLightEngine();
    }

    @Override
    public int getBrightness(final LightLayer l, final BlockPos p) {
        return l == LightLayer.SKY ? sky : lamps;
    }

    @Override
    public int getBlockTint(final BlockPos p, final ColorResolver c) {
        return level.getBlockTint(p, c);
    }

    @Override
    public int getHeight() {
        return level.getHeight();
    }

    @Override
    public int getMinBuildHeight() {
        return level.getMinBuildHeight();
    }
}
