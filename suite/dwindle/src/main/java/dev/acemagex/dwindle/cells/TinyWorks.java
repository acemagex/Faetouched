package dev.acemagex.dwindle.cells;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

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
        return s.getBlock() instanceof DoorBlock || s.getBlock() instanceof TrapDoorBlock || s.getBlock() instanceof FenceGateBlock || s.getBlock() instanceof LeverBlock || s.getBlock() instanceof ChestBlock;
    }

    static void use(final TinyBlockEntity here, final BlockPos at, final Player player) {
        final TinyCells cells = here.cells();
        final int i = cells.index(at.getX(), at.getY(), at.getZ());
        final BlockState s = cells.state(i);
        if (s.getBlock() instanceof ChestBlock) {
            final TinyBlockEntity.Chest chest = here.chest(i);
            player.openMenu(new SimpleMenuProvider((id, bag, who) -> ChestMenu.threeRows(id, bag, chest), Component.translatable("container.chest")));
            return;
        }
        final Map<Integer, BlockState> next = new HashMap<>();
        if (s.getBlock() instanceof LeverBlock) {
            final BlockState now = s.cycle(LeverBlock.POWERED);
            next.put(i, now);
            // no wires yet: a lever has every lamp that stands in the same real block
            for (final int lamp : cells.where(l -> l.getBlock() instanceof RedstoneLampBlock)) next.put(lamp, cells.state(lamp).setValue(RedstoneLampBlock.LIT, now.getValue(LeverBlock.POWERED)));
            sounds(here, at, SoundEvents.LEVER_CLICK, now.getValue(LeverBlock.POWERED) ? 0.6f : 0.5f);
        } else {
            final BlockState now = s.cycle(BlockStateProperties.OPEN);
            next.put(i, now);
            if (s.getBlock() instanceof DoorBlock) {
                final BlockPos other = at.relative(s.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN);
                final BlockState half = cells.state(other.getX(), other.getY(), other.getZ());
                if (half.is(s.getBlock())) next.put(cells.index(other.getX(), other.getY(), other.getZ()), half.setValue(DoorBlock.OPEN, now.getValue(DoorBlock.OPEN)));
            }
            sounds(here, at, turns(now), 1);
        }
        here.put(cells.with(next));
    }

    private static SoundEvent turns(final BlockState now) {
        final boolean open = now.getValue(BlockStateProperties.OPEN);
        if (now.getBlock() instanceof DoorBlock door) return open ? door.type().doorOpen() : door.type().doorClose();
        if (now.getBlock() instanceof FenceGateBlock gate) return open ? gate.openSound : gate.closeSound;
        return open ? SoundEvents.WOODEN_TRAPDOOR_OPEN : SoundEvents.WOODEN_TRAPDOOR_CLOSE;
    }

    /** Softer and higher than the large one's, from where it stands. */
    static void sounds(final TinyBlockEntity here, final BlockPos at, final SoundEvent sound, final float pitch) {
        if (here.getLevel() == null) return;
        final double one = 1.0 / here.cells().side();
        final BlockPos pos = here.getBlockPos();
        here.getLevel().playSound(null, pos.getX() + (at.getX() + 0.5) * one, pos.getY() + (at.getY() + 0.5) * one, pos.getZ() + (at.getZ() + 0.5) * one, sound, SoundSource.BLOCKS, LOUD, pitch * HIGH);
    }
}
