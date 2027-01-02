package dev.acemagex.dwindle.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.acemagex.dwindle.cells.Spot;
import dev.acemagex.dwindle.cells.TinyBlock;
import dev.acemagex.dwindle.cells.TinyBlockEntity;
import dev.acemagex.dwindle.cells.TinyCells;
import dev.acemagex.dwindle.cells.TinyItem;
import dev.acemagex.heddle.api.SmallBodies;
import java.util.List;
import java.util.function.IntToDoubleFunction;
import java.util.function.IntUnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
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
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** What of tiny blocks is no part of the terrain: their chests, whose lids move, all of them as an item, the lines round the one aimed at, and crumbs. */
final class TinyLooks {

    private static final int CRUMBS = 24;

    private TinyLooks() {
    }

    static void register(final IEventBus modBus, final IEventBus game) {
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> e.registerBlockEntityRenderer(TinyBlockEntity.TYPE.get(), c -> new Chests()));
        modBus.addListener(RegisterClientExtensionsEvent.class, e -> {
            e.registerBlock(new Crumbs(), TinyBlockEntity.BLOCK.get());
            e.registerItem(new InHand(), TinyItem.ITEM.get());
        });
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
            draw(here.cells(), spot -> here.lid(spot, partial), pose, buffers, spot -> TinyLight.at(here.cells(), spot, light), overlay);
        }

        void draw(final TinyCells cells, final IntToDoubleFunction open, final PoseStack pose, final MultiBufferSource buffers, final IntUnaryOperator light, final int overlay) {
            final int[] chests = cells.chests();
            for (int n = 0; n < chests.length; n++) {
                pose.pushPose();
                onto(pose, chests[n]);
                pose.translate(0.5f, 0, 0.5f);
                pose.mulPose(Axis.YP.rotationDegrees(-cells.state(chests[n]).getValue(HorizontalDirectionalBlock.FACING).toYRot()));
                pose.translate(-0.5f, 0, -0.5f);
                lid.open = (float) open.applyAsDouble(chests[n]);
                Minecraft.getInstance().getBlockEntityRenderDispatcher().renderItem(lid, pose, buffers, light.applyAsInt(chests[n]), overlay);
                pose.popPose();
            }
        }

        /** A chest is smaller than a pixel from there. */
        @Override
        public int getViewDistance() {
            return 24;
        }
    }

    /** The item is the house itself, as small as an item is: no picture could tell one from another. */
    private static final class InHand implements IClientItemExtensions {
        private BlockEntityWithoutLevelRenderer draws;

        @Override
        public BlockEntityWithoutLevelRenderer getCustomRenderer() {
            if (draws == null) {
                final Minecraft mc = Minecraft.getInstance();
                final Chests chests = new Chests();
                draws = new BlockEntityWithoutLevelRenderer(mc.getBlockEntityRenderDispatcher(), mc.getEntityModels()) {
                    @Override
                    public void renderByItem(final ItemStack stack, final ItemDisplayContext where, final PoseStack pose, final MultiBufferSource buffers, final int light, final int overlay) {
                        TinyItem.in(stack).ifPresent(all -> {
                            final TinyModels.Shown shown = TinyModels.draw(all, where, pose.last(), buffers, light, overlay);
                            chests.draw(shown.cells(), spot -> 0, pose, buffers, spot -> shown.light(spot, light), overlay);
                        });
                    }
                };
            }
            return draws;
        }
    }

    /** From the real block to what stands at a spot in it: from there on a whole one is as large as a real block. */
    private static void onto(final PoseStack pose, final int spot) {
        final float size = (float) Spot.size(spot) / TinyCells.SIDE;
        final Vec3 at = Spot.corner(spot).scale(1.0 / TinyCells.SIDE);
        pose.translate(at.x, at.y, at.z);
        pose.scale(size, size, size);
    }

    /** Round the tiny block that a tiny player aims at, or the pixel that they would carve off; and round all tiny blocks for a large one. */
    private static void lines(final RenderHighlightEvent.Block e) {
        final Minecraft mc = Minecraft.getInstance();
        final BlockPos pos = e.getTarget().getBlockPos();
        if (mc.level == null || mc.player == null || !TinyHands.takes(mc.level, pos)) return;
        final boolean real = !mc.level.getBlockState(pos).is(TinyBlockEntity.BLOCK.get());
        if (real && !SmallBodies.tiny(mc.player)) return;
        e.setCanceled(true);
        final TinyCells cells = TinyBlock.in(mc.level, pos);
        if (cells == TinyCells.NONE && !real) return;
        final Vec3 from = e.getCamera().getPosition();
        final PoseStack pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(pos.getX() - from.x, pos.getY() - from.y, pos.getZ() - from.z);
        final VoxelShape shape;
        if (SmallBodies.tiny(mc.player)) {
            final int spot = TinyBlock.at(cells, e.getTarget());
            onto(pose, spot);
            shape = real ? Shapes.block() : TinyCells.outline(cells.state(spot));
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
            final List<BlockState> blocks = TinyBlock.in(level, pos).blocks();
            if (blocks.isEmpty()) return true;
            final RandomSource random = level.random;
            for (int i = 0; i < CRUMBS; i++) {
                final BlockState of = blocks.get(random.nextInt(blocks.size()));
                level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, of), pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble() * 0.6, pos.getZ() + random.nextDouble(), 0, 0.05, 0);
            }
            return true;
        }
    }
}
