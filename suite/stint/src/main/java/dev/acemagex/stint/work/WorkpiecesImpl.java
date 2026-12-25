package dev.acemagex.stint.work;

import dev.acemagex.heddle.api.CellSnapshot;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.WorkpieceResult;
import dev.acemagex.stint.api.Workpieces;
import dev.acemagex.stint.run.Engine;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/** Stint's {@link Workpieces}: the workpiece block, placed whole, taken back, and its cells read. Internal. */
public final class WorkpiecesImpl implements Workpieces {

    public static final WorkpiecesImpl INSTANCE = new WorkpiecesImpl();

    /** Sent to clients; no neighbour told, none reshaped, nothing dropped. */
    private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private WorkpiecesImpl() {
    }

    @Override
    public boolean place(final ServerLevel level, final BlockPos pos) {
        if (!level.isLoaded(pos)) return false;
        clearTall(level, pos);
        // setBlock with the state already there changes nothing and answers false: a workpiece over a workpiece is reset
        if (!Workpiece.is(level.getBlockState(pos)) && !level.setBlock(pos, Workpiece.block().defaultBlockState(), Block.UPDATE_ALL)) return false;
        // a workpiece placed where one stood keeps no old cells: always whole, a new identity
        if (level.getBlockEntity(pos) instanceof Workpiece.Entity e) e.reset();
        return Workpiece.is(level.getBlockState(pos));
    }

    /** Either block of a tall piece: both go first, so nothing of its two-block grid is left under a piece of another height. */
    private static void clearTall(final ServerLevel level, final BlockPos pos) {
        if (Workpiece.part(level.getBlockState(pos)).filter(p -> p != Workpiece.Part.SINGLE).isEmpty()) return;
        // replaced, not broken: the other block, going with this one, drops nothing either
        Workpiece.at(level, pos).ifPresent(Workpiece.Entity::use);
        level.removeBlock(pos, false);
    }

    /**
     * Places a whole workpiece two blocks tall, its lower block at {@code pos}, named for the pattern it is to be carved
     * into (docs/api-sketch-patterns.md, 7.5). Internal until a mod asks for it. False when either place is not loaded or
     * a block did not place.
     */
    public boolean placeTall(final ServerLevel level, final BlockPos pos, final Optional<net.minecraft.resources.ResourceLocation> pattern) {
        final BlockPos above = pos.above();
        if (!level.isLoaded(pos) || level.isOutsideBuildHeight(above)) return false;
        for (final BlockPos p : new BlockPos[] {pos, above}) {
            clearTall(level, p);
            if (Workpiece.is(level.getBlockState(p))) level.removeBlock(p, false);
        }
        final BlockState whole = Workpiece.block().defaultBlockState();
        if (!level.setBlock(pos, whole.setValue(Workpiece.PART, Workpiece.Part.LOWER), Block.UPDATE_ALL)) return false;
        if (!level.setBlock(above, whole.setValue(Workpiece.PART, Workpiece.Part.UPPER), Block.UPDATE_ALL)) {
            level.removeBlock(pos, false);
            return false;
        }
        Workpiece.at(level, pos).ifPresent(e -> e.pattern(pattern));
        return Workpiece.whole(level, java.util.List.of(pos, above)).isPresent();
    }

    @Override
    public WorkpieceResult placeFrom(final ServerPlayer player, final BlockPos at, final Direction face, final ItemStack from, final boolean two,
                                     final Optional<ResourceLocation> pattern) {
        final ServerLevel level = player.serverLevel();
        final BlockPos pos = at.immutable();
        // a half-worked piece says itself how tall it is, and for which pattern
        final Optional<HalfWorked.Kept> kept = HalfWorked.read(from, level.registryAccess());
        if (from.isEmpty() || HalfWorked.is(from) && kept.isEmpty()) return WorkpieceResult.NO_ITEM;
        final boolean tall = kept.map(HalfWorked.Kept::tall).orElse(two);
        final List<BlockPos> places = tall ? List.of(pos, pos.above()) : List.of(pos);
        final BlockState whole = Workpiece.block().defaultBlockState();
        final Engine engine = Stint.engine();
        if (engine != null) places.forEach(p -> engine.settleAt(level, p));
        for (final BlockPos p : places) {
            if (level.isOutsideBuildHeight(p)) return WorkpieceResult.NO_ROOM;
            if (!level.isLoaded(p)) return WorkpieceResult.NOT_LOADED;
            // as a door: what the item may be used on is asked of the block it is placed against alone
            if (!level.mayInteract(player, p) || p.equals(pos) && !player.mayUseItemAt(p, face, from)) return WorkpieceResult.REFUSED;
            if (!level.getBlockState(p).canBeReplaced()) return WorkpieceResult.NO_ROOM;
            if (!level.isUnobstructed(whole, p, CollisionContext.of(player))) return WorkpieceResult.IN_THE_WAY;
        }
        final Optional<Workpiece.Entity> placed = set(level, player, face, places, tall);
        if (placed.isEmpty()) return WorkpieceResult.REFUSED;
        final Workpiece.Entity e = placed.get();
        if (kept.isPresent()) {
            e.putDown(kept.get());
        } else {
            e.pattern(pattern);
            e.from(from.copyWithCount(1));
        }
        if (!player.hasInfiniteMaterials()) from.shrink(1);
        return WorkpieceResult.DONE;
    }

    /**
     * Sets a piece's blocks as the game sets an item's own: all of them first, noted and with no neighbour told, then the
     * place event, then the neighbours. Told at once, the lower block of a tall piece would find no upper one, and what
     * stood there in two blocks (tall grass) would fall apart before the event is asked. Inside an item's own use the game
     * is noting blocks for an event of its own; these are kept out of it, so the answer is final and the item is spent only
     * on a piece that stays. Empty when refused, with everything back as it was, or when a listener or a neighbour took it.
     */
    private static Optional<Workpiece.Entity> set(final ServerLevel level, final ServerPlayer player, final Direction face, final List<BlockPos> places, final boolean tall) {
        final boolean noting = level.captureBlockSnapshots;
        final ArrayList<BlockSnapshot> noted = level.capturedBlockSnapshots;
        final ArrayList<BlockSnapshot> before = new ArrayList<>();
        try {
            level.capturedBlockSnapshots = before;
            level.captureBlockSnapshots = true;
            boolean stands = true;
            for (final BlockPos p : places) {
                final Workpiece.Part part = !tall ? Workpiece.Part.SINGLE : p.equals(places.get(0)) ? Workpiece.Part.LOWER : Workpiece.Part.UPPER;
                stands &= level.setBlock(p, Workpiece.block().defaultBlockState().setValue(Workpiece.PART, part), Block.UPDATE_ALL);
            }
            level.captureBlockSnapshots = false;
            level.capturedBlockSnapshots = new ArrayList<>();
            final Workpiece.Entity e = Workpiece.at(level, places.get(0)).orElse(null);
            if (!stands || e == null || (tall ? EventHooks.onMultiBlockPlace(player, before, face) : EventHooks.onBlockPlace(player, before.get(0), face))) {
                putBack(level, before);
                return Optional.empty();
            }
            for (final BlockSnapshot s : before) {
                final BlockState now = level.getBlockState(s.getPos());
                now.onPlace(level, s.getPos(), s.getState(), false);
                level.markAndNotifyBlock(s.getPos(), level.getChunkAt(s.getPos()), s.getState(), now, s.getFlags(), Block.UPDATE_LIMIT);
            }
            // a listener or a neighbour may have changed the place: the item is not spent on what is gone
            return Workpiece.whole(level, places).filter(x -> x == e);
        } finally {
            level.captureBlockSnapshots = noting;
            level.capturedBlockSnapshots = noted;
        }
    }

    /** What stood before a refused placing, the last placed first; as quietly as it was set, since no neighbour has heard of the piece. */
    private static void putBack(final ServerLevel level, final List<BlockSnapshot> before) {
        level.restoringBlockSnapshots = true;
        try {
            for (final BlockSnapshot s : before.reversed()) s.restore(QUIETLY);
        } finally {
            level.restoringBlockSnapshots = false;
        }
    }

    @Override
    public WorkpieceResult take(final ServerPlayer player, final BlockPos pos) {
        final ServerLevel level = player.serverLevel();
        if (!level.isLoaded(pos)) return WorkpieceResult.NOT_LOADED;
        final Optional<Workpiece.Entity> of = Workpiece.at(level, pos);
        if (of.isEmpty()) return WorkpieceResult.NOT_THERE;
        final Workpiece.Entity e = of.get();
        if (e.from().isEmpty()) return WorkpieceResult.NO_ITEM;
        if (e.used()) return WorkpieceResult.USED;
        // what a dead player holds has been dropped already: a piece handed to them would be gone
        if (!player.isAlive()) return WorkpieceResult.REFUSED;
        // Stint's own guard keeps a piece in work from being broken; a lifting is let through, once it is asked for here
        final Engine engine = Stint.engine();
        if (engine != null && !engine.mayLift(level, pos, player)) return WorkpieceResult.REFUSED;
        // the game's own break asks these two in this order
        if (!level.mayInteract(player, pos) || !asked(engine, level, player, pos, e)) return WorkpieceResult.REFUSED;
        // a listener may have changed the place
        if (Workpiece.at(level, pos).orElse(null) != e || engine != null && !engine.mayLift(level, pos, player)) return WorkpieceResult.REFUSED;
        final ItemStack back = e.returns(level);
        if (back.isEmpty()) return WorkpieceResult.REFUSED;
        // used before it goes: whatever else its going sets off finds nothing to drop
        e.use();
        if (!level.removeBlock(e.getBlockPos(), false)) {
            e.unuse();
            return WorkpieceResult.REFUSED;
        }
        try {
            if (engine != null) engine.lifted(level, pos, player);
        } finally {
            // the piece is gone, so the player gets it whatever a listener of the ended stint throws. Into the hand that lifted it:
            // that hand is a slot of its own, so a full inventory does not matter
            HalfWorked.rest(player, back);
            if (player.getMainHandItem().isEmpty()) player.setItemInHand(InteractionHand.MAIN_HAND, back);
            else Engine.giveTo(player, back);
        }
        return WorkpieceResult.DONE;
    }

    /** Whether the game's break event lets this piece go, Stint's own guard knowing it for a lifting. */
    private static boolean asked(final Engine engine, final ServerLevel level, final ServerPlayer player, final BlockPos pos, final Workpiece.Entity e) {
        if (engine != null) engine.lifting(e);
        try {
            return !CommonHooks.fireBlockBreak(level, player.gameMode.getGameModeForPlayer(), player, pos, level.getBlockState(pos)).isCanceled();
        } finally {
            if (engine != null) engine.lifting(null);
        }
    }

    @Override
    public Optional<ItemStack> placedFrom(final ServerLevel level, final BlockPos pos) {
        return level.isLoaded(pos) ? Workpiece.at(level, pos).map(Workpiece.Entity::from).filter(s -> !s.isEmpty()) : Optional.empty();
    }

    @Override
    public boolean is(final BlockState state) {
        return Workpiece.is(state);
    }

    @Override
    public Optional<CellSnapshot> cells(final Level level, final BlockPos pos) {
        return Workpiece.at(level, pos).map(e -> e.grid().snapshot());
    }
}
