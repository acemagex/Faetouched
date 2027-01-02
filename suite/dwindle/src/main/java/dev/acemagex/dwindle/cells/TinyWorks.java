package dev.acemagex.dwindle.cells;

import dev.acemagex.dwindle.hands.Hands;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What tiny blocks do when a tiny hand uses them: a short list, each written here, since no block's own code runs in a cube of cells.
 * On the server.
 */
final class TinyWorks {

    private static final float LOUD = 0.35f;
    private static final float HIGH = 1.4f;

    private TinyWorks() {
    }

    static boolean works(final BlockState s) {
        return s.getBlock() instanceof DoorBlock || s.getBlock() instanceof TrapDoorBlock || s.getBlock() instanceof FenceGateBlock || s.getBlock() instanceof LeverBlock || s.getBlock() instanceof ChestBlock
                || s.getBlock() instanceof CandleBlock;
    }

    /** One tiny block or small piece in the world. What is beside it may stand in the next real block. */
    private record Place(TinyBlockEntity here, int spot) {

        BlockState state() {
            return here.cells().state(spot);
        }

        @Nullable
        Place beside(final Direction to) {
            final int in = Spot.beside(spot, to);
            if (in != Spot.NONE) return new Place(here, in);
            return here.getLevel() != null && here.getLevel().getBlockEntity(here.getBlockPos().relative(to)) instanceof TinyBlockEntity next ? new Place(next, Spot.over(spot, to)) : null;
        }
    }

    /**
     * @param spot what the hand is on, a whole tiny block or a small piece ({@link Spot})
     */
    static void use(final TinyBlockEntity here, final int spot, final Player player) {
        final TinyCells cells = here.cells();
        final BlockState s = cells.state(spot);
        if (s.getBlock() instanceof ChestBlock) {
            final TinyBlockEntity.Chest chest = here.chest(spot);
            player.openMenu(new SimpleMenuProvider((id, bag, who) -> ChestMenu.threeRows(id, bag, chest), Component.translatable("container.chest")));
            return;
        }
        final Map<BlockPos, Map<Integer, BlockState>> all = new HashMap<>();
        final Map<Integer, BlockState> next = all.computeIfAbsent(here.getBlockPos(), k -> new HashMap<>());
        final BlockState now;
        final SoundEvent sound;
        float pitch = 1;
        if (s.getBlock() instanceof LeverBlock) {
            now = s.cycle(LeverBlock.POWERED);
            // no wires yet: a lever has every lamp that stands in the same real block
            for (final int lamp : cells.where(l -> l.getBlock() instanceof RedstoneLampBlock)) next.put(lamp, cells.state(lamp).setValue(RedstoneLampBlock.LIT, now.getValue(LeverBlock.POWERED)));
            sound = SoundEvents.LEVER_CLICK;
            pitch = now.getValue(LeverBlock.POWERED) ? 0.6f : 0.5f;
        } else if (s.getBlock() instanceof CandleBlock) {
            now = s.cycle(CandleBlock.LIT);
            sound = now.getValue(CandleBlock.LIT) ? SoundEvents.FLINTANDSTEEL_USE : SoundEvents.CANDLE_EXTINGUISH;
        } else {
            now = s.cycle(BlockStateProperties.OPEN);
            sound = turns(now);
            if (s.getBlock() instanceof DoorBlock) door(new Place(here, spot), now.getValue(DoorBlock.OPEN), all);
        }
        next.put(spot, now);
        if (player instanceof ServerPlayer who && Hands.changes(who, here.getBlockPos(), all)) sounds(here, spot, sound, pitch);
    }

    /** Both halves of a door, and the other leaf of a double one. */
    private static void door(final Place at, final boolean open, final Map<BlockPos, Map<Integer, BlockState>> all) {
        final BlockState s = at.state();
        leaf(at, open, all);
        final Direction across = s.getValue(DoorBlock.FACING);
        final Place second = at.beside(s.getValue(DoorBlock.HINGE) == DoorHingeSide.LEFT ? across.getClockWise() : across.getCounterClockWise());
        final BlockState beside = second == null ? null : second.state();
        if (beside != null && beside.is(s.getBlock()) && beside.getValue(DoorBlock.FACING) == across && beside.getValue(DoorBlock.HALF) == s.getValue(DoorBlock.HALF) && beside.getValue(DoorBlock.HINGE) != s.getValue(DoorBlock.HINGE)) {
            leaf(second, open, all);
        }
    }

    /** A leaf of a door, upper and lower half. */
    private static void leaf(final Place at, final boolean open, final Map<BlockPos, Map<Integer, BlockState>> all) {
        final BlockState s = at.state();
        final Place other = at.beside(s.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN);
        for (final Place half : other != null && other.state().is(s.getBlock()) ? List.of(at, other) : List.of(at)) {
            all.computeIfAbsent(half.here.getBlockPos(), k -> new HashMap<>()).put(half.spot, half.state().setValue(DoorBlock.OPEN, open));
        }
    }

    private static SoundEvent turns(final BlockState now) {
        final boolean open = now.getValue(BlockStateProperties.OPEN);
        if (now.getBlock() instanceof DoorBlock door) return open ? door.type().doorOpen() : door.type().doorClose();
        if (now.getBlock() instanceof FenceGateBlock gate) return open ? gate.openSound : gate.closeSound;
        return open ? SoundEvents.WOODEN_TRAPDOOR_OPEN : SoundEvents.WOODEN_TRAPDOOR_CLOSE;
    }

    /** Softer and higher than the large one's, from where it stands. */
    static void sounds(final TinyBlockEntity here, final int spot, final SoundEvent sound, final float pitch) {
        if (here.getLevel() == null) return;
        final double half = Spot.size(spot) / 2;
        final Vec3 at = Vec3.atLowerCornerOf(here.getBlockPos()).add(Spot.corner(spot).add(half, half, half).scale(1.0 / TinyCells.SIDE));
        here.getLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, LOUD, pitch * HIGH);
    }
}
