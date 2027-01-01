package dev.acemagex.dwindle.cells;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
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
        final Map<Integer, BlockState> next = new HashMap<>();
        if (s.getBlock() instanceof LeverBlock) {
            final BlockState now = s.cycle(LeverBlock.POWERED);
            next.put(spot, now);
            // no wires yet: a lever has every lamp that stands in the same real block
            for (final int lamp : cells.where(l -> l.getBlock() instanceof RedstoneLampBlock)) next.put(lamp, cells.state(lamp).setValue(RedstoneLampBlock.LIT, now.getValue(LeverBlock.POWERED)));
            sounds(here, spot, SoundEvents.LEVER_CLICK, now.getValue(LeverBlock.POWERED) ? 0.6f : 0.5f);
        } else if (s.getBlock() instanceof CandleBlock) {
            final BlockState now = s.cycle(CandleBlock.LIT);
            next.put(spot, now);
            sounds(here, spot, now.getValue(CandleBlock.LIT) ? SoundEvents.FLINTANDSTEEL_USE : SoundEvents.CANDLE_EXTINGUISH, 1);
        } else {
            final BlockState now = s.cycle(BlockStateProperties.OPEN);
            next.put(spot, now);
            if (s.getBlock() instanceof DoorBlock) {
                leaf(cells, spot, now, next);
                // the other leaf of a double door goes along
                final Direction across = s.getValue(DoorBlock.FACING);
                final int second = Spot.beside(spot, s.getValue(DoorBlock.HINGE) == DoorHingeSide.LEFT ? across.getClockWise() : across.getCounterClockWise());
                final BlockState beside = cells.state(second);
                if (beside.is(s.getBlock()) && beside.getValue(DoorBlock.FACING) == across && beside.getValue(DoorBlock.HALF) == s.getValue(DoorBlock.HALF) && beside.getValue(DoorBlock.HINGE) != s.getValue(DoorBlock.HINGE)) {
                    leaf(cells, second, beside.setValue(DoorBlock.OPEN, now.getValue(DoorBlock.OPEN)), next);
                }
            }
            sounds(here, spot, turns(now), 1);
        }
        here.put(cells.with(next));
    }

    /** A leaf of a door as it is now, upper and lower half. */
    private static void leaf(final TinyCells cells, final int spot, final BlockState now, final Map<Integer, BlockState> next) {
        next.put(spot, now);
        final int other = Spot.beside(spot, now.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN);
        final BlockState half = cells.state(other);
        if (half.is(now.getBlock())) next.put(other, half.setValue(DoorBlock.OPEN, now.getValue(DoorBlock.OPEN)));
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
