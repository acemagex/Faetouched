package dev.acemagex.stint.work;

import dev.acemagex.heddle.api.CellSnapshot;
import dev.acemagex.stint.api.Workpieces;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Stint's {@link Workpieces}: the workpiece block, placed whole, and its cells read. Internal. */
public final class WorkpiecesImpl implements Workpieces {

    public static final WorkpiecesImpl INSTANCE = new WorkpiecesImpl();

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
        if (Workpiece.part(level.getBlockState(pos)).filter(p -> p != Workpiece.Part.SINGLE).isPresent()) level.removeBlock(pos, false);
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
    public boolean is(final BlockState state) {
        return Workpiece.is(state);
    }

    @Override
    public Optional<CellSnapshot> cells(final Level level, final BlockPos pos) {
        return Workpiece.at(level, pos).map(e -> e.grid().snapshot());
    }
}
