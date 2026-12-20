package dev.acemagex.tendon.client;

import dev.acemagex.tendon.core.Ground;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The blocks' own collision shapes as ground: slabs, stairs and snow as high as they are, plants not at all. Internal. */
public final class LevelGround implements Ground {

    /** The shape something solid has at a block, or null for nothing. */
    @FunctionalInterface
    public interface Shapes {
        VoxelShape at(int x, int y, int z);
    }

    private static final int KEPT = 1024;
    /** The full block, by far the most common: its top and its floor need no asking. */
    private static final VoxelShape FULL = net.minecraft.world.phys.shapes.Shapes.block();

    private final Shapes shapes;
    /** The blocks read since {@link #forget}: feet and hands ask for the same few again and again. A place in the table holds one block; another takes it over. */
    private final long[] places = new long[KEPT];
    private final int[] kept = new int[KEPT];
    private final VoxelShape[] found = new VoxelShape[KEPT];
    private int now = 1;

    public LevelGround(final Shapes shapes) {
        this.shapes = shapes;
    }

    static LevelGround of(final BlockGetter level) {
        final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        return new LevelGround((x, y, z) -> {
            final BlockState state = level.getBlockState(at.set(x, y, z));
            return state.isAir() ? null : state.getCollisionShape(level, at);
        });
    }

    /** Blocks may have changed: each is read afresh. Once a frame. */
    public void forget() {
        now++;
    }

    private VoxelShape at(final int x, final int y, final int z) {
        final long place = BlockPos.asLong(x, y, z);
        final int i = (x * 31 + z) * 31 + y & KEPT - 1;
        if (kept[i] != now || places[i] != place) {
            found[i] = shapes.at(x, y, z);
            places[i] = place;
            kept[i] = now;
        }
        return found[i];
    }

    @Override
    public double top(final double x, final double z, final double highest, final double lowest) {
        final int bx = Mth.floor(x);
        final int bz = Mth.floor(z);
        // whether the block above reaches down to its own floor here: a surface right under it is buried, not stood on
        boolean covered = false;
        // a shape may stand half a block out of its own block (a fence), so one more block below is read
        for (int y = Mth.floor(highest); y >= Mth.floor(lowest) - 1; y--) {
            final VoxelShape shape = at(bx, y, bz);
            // VoxelShape.max and min take the two sideways places in the order Z, X for an upright line
            final double top = shape == null || shape.isEmpty() ? Double.NEGATIVE_INFINITY : shape == FULL ? 1 : shape.max(Direction.Axis.Y, z - bz, x - bx);
            if (top == Double.NEGATIVE_INFINITY) {
                covered = false;
                continue;
            }
            if (y + top <= highest && !(covered && top >= 1)) return y + top >= lowest ? y + top : Double.NaN;
            covered = shape == FULL || shape.min(Direction.Axis.Y, z - bz, x - bx) <= 0;
        }
        return Double.NaN;
    }
}
