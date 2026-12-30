package dev.acemagex.dwindle.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.acemagex.dwindle.cells.TinyBlock;
import dev.acemagex.dwindle.cells.TinyBlockEntity;
import dev.acemagex.dwindle.cells.TinyCells;
import dev.acemagex.heddle.api.SmallBodies;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.extensions.common.IClientBlockExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** What of tiny blocks is no part of the terrain: their chests, whose lids move, the lines round the one aimed at, and crumbs. */
final class TinyLooks {

    private static final int CRUMBS = 24;

    private TinyLooks() {
    }

    static void register(final IEventBus modBus, final IEventBus game) {
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> e.registerBlockEntityRenderer(TinyBlockEntity.TYPE.get(), c -> new Chests()));
        modBus.addListener(RegisterClientExtensionsEvent.class, e -> e.registerBlock(new Crumbs(), TinyBlockEntity.BLOCK.get()));
        game.addListener(RenderHighlightEvent.Block.class, TinyLooks::lines);
    }

    /** A chest as the game draws it in a hand: it asks this one how far the lid is up. */
    private static final class Lid extends ChestBlockEntity {
        private float open;

        Lid() {
            super(BlockPos.ZERO, Blocks.CHEST.defaultBlockState());
        }

        @Override
        public float getOpenNess(final float partial) {
            return open;
        }
    }

    private static final class Chests implements BlockEntityRenderer<TinyBlockEntity> {
        private final Lid lid = new Lid();

        @Override
        public void render(final TinyBlockEntity here, final float partial, final PoseStack pose, final MultiBufferSource buffers, final int light, final int overlay) {
            final TinyCells cells = here.cells();
            final float one = 1f / cells.side();
            final int[] chests = cells.chests();
            for (int n = 0; n < chests.length; n++) {
                final int i = chests[n];
                final BlockPos at = cells.place(i);
                pose.pushPose();
                pose.translate((at.getX() + 0.5f) * one, at.getY() * one, (at.getZ() + 0.5f) * one);
                pose.scale(one, one, one);
                pose.mulPose(Axis.YP.rotationDegrees(-cells.state(i).getValue(HorizontalDirectionalBlock.FACING).toYRot()));
                pose.translate(-0.5f, 0, -0.5f);
                lid.open = here.lid(i, partial);
                Minecraft.getInstance().getBlockEntityRenderDispatcher().renderItem(lid, pose, buffers, TinyModels.chestLight(cells, n, light), overlay);
                pose.popPose();
            }
        }

        /** A chest is smaller than a pixel from there. */
        @Override
        public int getViewDistance() {
            return 24;
        }
    }

    /** Round the tiny block that a tiny player aims at, and round all of them for a large one. */
    private static void lines(final RenderHighlightEvent.Block e) {
        final Minecraft mc = Minecraft.getInstance();
        final BlockPos pos = e.getTarget().getBlockPos();
        if (mc.level == null || mc.player == null || !mc.level.getBlockState(pos).is(TinyBlockEntity.BLOCK.get())) return;
        e.setCanceled(true);
        final TinyCells cells = TinyBlock.in(mc.level, pos);
        if (cells == TinyCells.NONE) return;
        final Vec3 from = e.getCamera().getPosition();
        final PoseStack pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(pos.getX() - from.x, pos.getY() - from.y, pos.getZ() - from.z);
        final VoxelShape shape;
        if (SmallBodies.tiny(mc.player)) {
            final BlockPos at = TinyBlock.at(cells, e.getTarget());
            final float one = 1f / cells.side();
            pose.scale(one, one, one);
            pose.translate(at.getX(), at.getY(), at.getZ());
            shape = TinyCells.outline(cells.state(at.getX(), at.getY(), at.getZ()));
        } else {
            shape = Shapes.create(cells.outline().bounds());
        }
        LevelRenderer.renderVoxelShape(pose, e.getMultiBufferSource().getBuffer(RenderType.lines()), shape, 0, 0, 0, 0, 0, 0, 0.4f, true);
        pose.popPose();
    }

    /** The game makes crumbs for each box of a shape, and here there are thousands: a handful of what stood there will do. */
    private static final class Crumbs implements IClientBlockExtensions {
        @Override
        public boolean addDestroyEffects(final BlockState state, final Level level, final BlockPos pos, final ParticleEngine engine) {
            final TinyCells cells = TinyBlock.in(level, pos);
            if (cells.states().size() < 2) return true;
            final RandomSource random = level.random;
            for (int i = 0; i < CRUMBS; i++) {
                final BlockState of = cells.states().get(1 + random.nextInt(cells.states().size() - 1));
                level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, of), pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble() * 0.6, pos.getZ() + random.nextDouble(), 0, 0.05, 0);
            }
            return true;
        }
    }
}
