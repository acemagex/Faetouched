package dev.acemagex.handandhearth.stack;

import dev.acemagex.handandhearth.data.HearthData;
import dev.acemagex.handandhearth.host.HostBlock;
import dev.acemagex.handandhearth.host.HostEntity;
import dev.acemagex.handandhearth.host.Pieces;
import dev.acemagex.handandhearth.host.Presses;
import dev.acemagex.handandhearth.host.SlotsBlock;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;

/** How a heap begins and grows without its block being placed first: by a hand that lays its thing on the ground, or by a machine. */
public final class Heaps {

    /** Every heap there is, in the order of their IDs: blocks are all there before anybody clicks. */
    private static final class All {
        static final List<StackBlock> HEAPS = BuiltInRegistries.BLOCK.stream().filter(b -> b instanceof StackBlock s && !s.stays()).map(StackBlock.class::cast)
                .sorted(Comparator.comparing(BuiltInRegistries.BLOCK::getKey)).toList();
    }

    private Heaps() {
    }

    private static Optional<StackBlock> of(final Level level, final ItemStack stack) {
        return All.HEAPS.stream().filter(b -> Pieces.work(HearthData.of(level), station(b), stack).isPresent()).findFirst();
    }

    private static ResourceLocation station(final StackBlock stack) {
        return BuiltInRegistries.BLOCK.getKey(stack);
    }

    /**
     * The use key, with the main hand, on some block that did not want it. Sneaking leaves the item its own use there, and so does
     * a machine's click where the heap is for hands alone: a deployer goes on placing logs in a pack whose log pile is.
     */
    public static void used(final UseItemOnBlockEvent e) {
        final Player player = e.getPlayer();
        if (e.getUsePhase() != UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK || e.getHand() != InteractionHand.MAIN_HAND || player == null || player.isSecondaryUseActive()) return;
        final Level level = e.getLevel();
        final StackBlock heap = of(level, e.getItemStack()).orElse(null);
        if (heap == null || player instanceof FakePlayer && !HostEntity.machines(level, station(heap))) return;
        final BlockPlaceContext at = new BlockPlaceContext(e.getUseOnContext());
        final BlockPos pos = at.getClickedPos();
        if (!at.canPlace() || !player.mayUseItemAt(pos, at.getClickedFace(), e.getItemStack()) || !fits(level, pos, heap)
                || !level.isUnobstructed(low(heap), pos, CollisionContext.of(player))) return;
        e.cancelWithResult(ItemInteractionResult.CONSUME);
        if (!(player instanceof ServerPlayer server) || !HostBlock.pressed(server, Presses.Act.LAY)
                || !HostBlock.told(server, HostEntity.mayTouch(server.serverLevel(), pos, station(heap), new TouchActor.Player(server), TouchKind.INSERT, StackEntity.ASKER))) return;
        begin(server.serverLevel(), pos, heap, player, at.getClickedFace()).ifPresent(here -> {
            SlotsBlock.lay(server, here, 0, e.getItemStack());
            e.setCancellationResult(ItemInteractionResult.SUCCESS);
        });
    }

    private static BlockState low(final StackBlock heap) {
        return heap.defaultBlockState().setValue(StackBlock.LAYERS, 1);
    }

    private static boolean fits(final Level level, final BlockPos pos, final StackBlock heap) {
        final BlockState there = level.getBlockState(pos);
        // the game calls snow of any height replaceable, and lets a hand replace one layer of it
        final boolean deep = there.is(Blocks.SNOW) && there.getValue(SnowLayerBlock.LAYERS) > 1;
        return level.isInWorldBounds(pos) && there.canBeReplaced() && !deep && low(heap).canSurvive(level, pos);
    }

    /** Sets a heap down, unless somebody who guards the place says no. Nothing lies there yet, and the first look would take it away: lay something at once. */
    private static Optional<StackEntity> begin(final ServerLevel level, final BlockPos pos, final StackBlock heap, @Nullable final Player by, final Direction face) {
        // an item's own use may be placing something just now: what was captured before is not this heap's
        final boolean placing = level.captureBlockSnapshots;
        try {
            return begin(level, pos, heap, by, face, level.capturedBlockSnapshots.size());
        } finally {
            level.captureBlockSnapshots = placing;
        }
    }

    private static Optional<StackEntity> begin(final ServerLevel level, final BlockPos pos, final StackBlock heap, @Nullable final Player by, final Direction face, final int others) {
        // as the game places an item's block: its neighbours hear of it only once everybody has agreed
        level.captureBlockSnapshots = true;
        final List<BlockSnapshot> taken;
        try {
            level.setBlock(pos, low(heap), Block.UPDATE_ALL);
        } finally {
            level.captureBlockSnapshots = false;
            final List<BlockSnapshot> own = level.capturedBlockSnapshots.subList(others, level.capturedBlockSnapshots.size());
            taken = List.copyOf(own);
            own.clear();
        }
        if (taken.isEmpty()) return Optional.empty();
        final BlockSnapshot before = taken.getFirst();
        if (EventHooks.onBlockPlace(by, before, face)) {
            level.restoringBlockSnapshots = true;
            before.restore(before.getFlags() | Block.UPDATE_CLIENTS);
            level.restoringBlockSnapshots = false;
            return Optional.empty();
        }
        final BlockState now = level.getBlockState(pos);
        now.onPlace(level, pos, before.getState(), false);
        level.markAndNotifyBlock(pos, level.getChunkAt(pos), before.getState(), now, before.getFlags(), Block.UPDATE_LIMIT);
        return level.getBlockEntity(pos) instanceof StackEntity here ? Optional.of(here) : Optional.empty();
    }

    /**
     * Lays things on a stack, one a layer, as far as it holds them; a heap begins where there is room for one.
     *
     * @return what found no place
     */
    public static ItemStack pile(final ServerLevel level, final BlockPos pos, final StackBlock stack, final ItemStack things, final boolean simulate) {
        if (things.isEmpty() || !level.isLoaded(pos)) return things;
        final StackEntity there = level.getBlockState(pos).is(stack) && level.getBlockEntity(pos) instanceof StackEntity s ? s : null;
        final boolean takes = there != null ? there.takes(things)
                : !stack.stays() && fits(level, pos, stack) && Pieces.work(HearthData.of(level), station(stack), things).isPresent();
        final int layers = there == null ? 0 : there.layers();
        if (!takes || !HostEntity.mayTouch(level, pos, station(stack), new TouchActor.None(), TouchKind.INSERT, StackEntity.ASKER).passed()) return things;
        final int goes = Math.min(things.getCount(), StackBlock.MOST - layers);
        if (!simulate) {
            final StackEntity here = there != null ? there : begin(level, pos, stack, null, Direction.UP).orElse(null);
            if (here == null) return things;
            for (int n = 0; n < goes; n++) here.lay(things);
        }
        return things.copyWithCount(things.getCount() - goes);
    }
}
