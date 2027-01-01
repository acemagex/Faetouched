package dev.acemagex.wicket.client.flight;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.acemagex.wicket.flight.Plan;
import dev.acemagex.wicket.room.Leaf;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.RenderTypeHelper;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.pipeline.VertexConsumerWrapper;

/**
 * The castle's gate while it opens. In the castle it always stands open ({@link Leaf}). For the flight its blocks are taken out of
 * the land as this game knows it, and drawn: shut at first, then turning, and at last just where they stood. Then they are put back.
 * What shines in it while it is shut goes out as it comes to rest, or it would outshine everything in the hall.
 */
public final class Leaves {

    /** Half a circle: from across the way to flat against the wall inside. */
    private static final double TURN = Math.PI;
    /** So far it is open when its light begins to go, and so much of that is left at the end. */
    private static final double GOES = 0.8, LEFT = 0.2;

    private final ClientLevel level;
    private final List<Half> halves;
    private double open;
    private boolean back;

    /** Takes the gate out of the land. What is drawn at once is the same gate, shut. */
    public Leaves(final ClientLevel level, final Plan.Gate gate) {
        this.level = level;
        halves = Leaf.ofOpen(level, gate).stream().map(Half::new).toList();
        halves.forEach(h -> h.leaf.blocks().keySet().forEach(p -> level.setBlock(h.leaf.opened(p), Blocks.AIR.defaultBlockState(), Leaf.QUIETLY)));
    }

    /** How far, 0 to 1. */
    public void open(final double open) {
        this.open = open;
    }

    /** The land has its gate again. Drawn in the same place for a moment longer, nobody sees when the land is built anew. */
    public void putBack() {
        open = 1;
        back = true;
        halves.forEach(h -> h.leaf.stand(level));
    }

    /** How much of its light it still has. */
    private float glow() {
        return (float) (1 - (1 - LEFT) * Math.clamp((open - GOES) / (1 - GOES), 0, 1));
    }

    /** Once in a picture, among the game's own moving blocks. */
    public void draw(final RenderLevelStageEvent e) {
        final Minecraft mc = Minecraft.getInstance();
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || mc.level != level || !Air.isHere()) return;
        final MultiBufferSource.BufferSource to = mc.renderBuffers().bufferSource();
        final Vec3 eye = e.getCamera().getPosition();
        final PoseStack pose = new PoseStack();
        pose.translate(-eye.x, -eye.y, -eye.z);
        final Set<RenderType> used = new HashSet<>();
        halves.forEach(h -> h.draw(pose, to, used, mc.getBlockRenderer()));
        used.forEach(to::endBatch);
    }

    /** The same with less light in its colours. */
    private static final class Dimmed extends VertexConsumerWrapper {

        private final float left;

        Dimmed(final VertexConsumer to, final float left) {
            super(to);
            this.left = left;
        }

        @Override
        public VertexConsumer setColor(final int r, final int g, final int b, final int a) {
            super.setColor(Math.round(r * left), Math.round(g * left), Math.round(b * left), a);
            return this;
        }
    }

    /** One leaf, as if it stood alone in the world and shut: every side that may come into view is drawn. */
    private final class Half implements BlockAndTintGetter {

        private final Leaf leaf;
        /** How bright it is about the leaf where it really stands, with its own lamps, told for the places of the shut one. */
        private final Map<LightLayer, Map<BlockPos, Integer>> lights = new EnumMap<>(LightLayer.class);
        /** How bright its own lamps make it, which stand in it only while it is shut. */
        private final Map<BlockPos, Integer> lamps = new HashMap<>();
        private final double wide, thick;

        Half(final Leaf leaf) {
            this.leaf = leaf;
            final Plan.Gate g = leaf.gate();
            wide = (g.x1() + 1 - g.x0()) / 2.0;
            thick = g.z1() + 1 - g.z0();
            for (final LightLayer l : LightLayer.values()) {
                final Map<BlockPos, Integer> of = new HashMap<>();
                for (final BlockPos p : BlockPos.betweenClosed(g.x0() - 1, g.y0() - 1, g.z0() - 1, g.x1() + 1, g.y1() + 1, g.z1() + 1)) of.put(p.immutable(), level.getBrightness(l, leaf.opened(p)));
                lights.put(l, of);
            }
            leaf.blocks().forEach((lamp, b) -> {
                final int light = leaf.resting(b) == b ? 0 : b.getLightEmission(level, lamp);
                if (light > 0) lights.get(LightLayer.BLOCK).keySet().forEach(p -> lamps.merge(p, light - p.distManhattan(lamp), Math::max));
            });
        }

        void draw(final PoseStack pose, final MultiBufferSource to, final Set<RenderType> used, final BlockRenderDispatcher models) {
            final Plan.Gate g = leaf.gate();
            final double turn = TURN * open, hinge = leaf.isLeft() ? g.x0() : g.x1() + 1;
            // a thick leaf's outer corner swings past the middle at first: the leaf gives way into the wall, not into the other one
            final double aside = Math.max(0, wide * (Math.cos(turn) - 1) + thick * Math.sin(turn));
            pose.pushPose();
            pose.translate(leaf.isLeft() ? hinge - aside : hinge + aside, 0, g.z0());
            pose.mulPose(Axis.YP.rotation((float) (leaf.isLeft() ? turn : -turn)));
            pose.translate(-hinge, 0, -g.z0());
            leaf.blocks().forEach((p, shut) -> {
                final BlockState b = back ? leaf.resting(shut) : shut;
                final boolean goesOut = !back && leaf.resting(shut) != shut;
                pose.pushPose();
                pose.translate(p.getX(), p.getY(), p.getZ());
                if (g.isShared(p.getX()) && !Leaf.reaches(b)) {
                    // each leaf has half of it at first. It is whole by the time it stands alone
                    final float part = (float) (0.5 + 0.5 * open);
                    if (!leaf.isLeft()) pose.translate(1 - part, 0, 0);
                    pose.scale(part, 1, 1);
                }
                final BakedModel m = models.getBlockModel(b);
                final long seed = b.getSeed(p);
                for (final RenderType t : m.getRenderTypes(b, RandomSource.create(seed), ModelData.EMPTY)) {
                    final RenderType moving = RenderTypeHelper.getMovingBlockRenderType(t);
                    used.add(moving);
                    models.getModelRenderer().tesselateBlock(this, m, b, p, pose, goesOut ? new Dimmed(to.getBuffer(moving), glow()) : to.getBuffer(moving), true, RandomSource.create(), seed, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, t);
                }
                pose.popPose();
            });
            pose.popPose();
        }

        @Override
        public BlockState getBlockState(final BlockPos p) {
            final BlockState b = leaf.blocks().getOrDefault(p, Blocks.AIR.defaultBlockState());
            return back ? leaf.resting(b) : b;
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
            final Integer there = lights.get(l).get(p);
            final int was = there != null ? there : level.getBrightness(l, p);
            return back || l != LightLayer.BLOCK ? was : Math.max(was, Math.round(lamps.getOrDefault(p, 0) * glow()));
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
}
