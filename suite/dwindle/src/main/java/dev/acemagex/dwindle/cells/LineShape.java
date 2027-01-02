package dev.acemagex.dwindle.cells;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.ArrayVoxelShape;
import net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape;
import net.minecraft.world.phys.shapes.DiscreteVoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The shape of many tiny blocks at once, exact down to a door's panel. To the game a shape is a grid with lines at any distance and
 * a bit for each room between them; joining tiny shapes one by one makes the game work that grid out again each time, which took
 * another mod 167 ms for 256 cogs. Here every line that some box needs is found first, and the bits are set once.
 *
 * <p>Aiming at it is a walk from line to line. The game's own way turns the whole shape into boxes at every look.
 */
final class LineShape extends ArrayVoxelShape {

    /** The finest line within a tiny block; the game's own shapes keep to 16ths. */
    private static final int GRAIN = 64;
    /** More rooms than this, and all lines move to the nearest eighth of a tiny block: those of many odd shapes multiply. */
    private static final int MOST = 1 << 22;
    private static final int COARSE = GRAIN / 8;

    /** What a shape is asked for. */
    enum Use { WALK, AIM, CLIMB, HOLD }

    private final double[][] lines;
    private final TinyCells cells;
    private final Use use;

    private LineShape(final DiscreteVoxelShape rooms, final double[][] lines, final TinyCells cells, final Use use) {
        super(rooms, lines[0], lines[1], lines[2]);
        this.lines = lines;
        this.cells = cells;
        this.use = use;
    }

    /**
     * @param part the shape of a block, as if it were a real one
     */
    static VoxelShape of(final TinyCells cells, final Function<BlockState, VoxelShape> part, final Use use) {
        final VoxelShape exact = of(cells, part, use, 1);
        // at eighths there are 128 lines along each way at the most, so never too many
        return exact != null ? exact : of(cells, part, use, COARSE);
    }

    @Nullable
    private static VoxelShape of(final TinyCells cells, final Function<BlockState, VoxelShape> part, final Use use, final int step) {
        final int side = TinyCells.SIDE;
        final int[] which = cells.which();
        final int[][][] fine = cells.kinds().stream().map(c -> use == Use.HOLD && !c.rest() ? new int[0][] : boxes(c, part, step)).toArray(int[][][]::new);
        final BitSet[] used = {new BitSet(), new BitSet(), new BitSet()};
        boolean any = false;
        for (int i = 0; i < which.length; i++) {
            for (final int[] b : fine[which[i]]) {
                any = true;
                final int[] at = {i % side * GRAIN, i / side / side * GRAIN, i / side % side * GRAIN};
                for (int a = 0; a < 3; a++) {
                    used[a].set(at[a] + b[a]);
                    used[a].set(at[a] + b[a + 3]);
                }
            }
        }
        if (!any) return Shapes.empty();
        final int[][] place = new int[3][side * GRAIN + 1];
        final double[][] lines = new double[3][];
        for (int a = 0; a < 3; a++) {
            lines[a] = new double[used[a].cardinality()];
            int n = 0;
            for (int l = used[a].nextSetBit(0); l >= 0; l = used[a].nextSetBit(l + 1)) {
                place[a][l] = n;
                lines[a][n++] = (double) l / (side * GRAIN);
            }
        }
        final int nx = lines[0].length - 1;
        final int ny = lines[1].length - 1;
        final int nz = lines[2].length - 1;
        if ((long) nx * ny * nz > MOST) return null;
        final BitSetDiscreteVoxelShape rooms = new BitSetDiscreteVoxelShape(nx, ny, nz);
        for (int i = 0; i < which.length; i++) {
            for (final int[] b : fine[which[i]]) {
                final int x = i % side * GRAIN;
                final int y = i / side / side * GRAIN;
                final int z = i / side % side * GRAIN;
                for (int rx = place[0][x + b[0]]; rx < place[0][x + b[3]]; rx++) {
                    for (int ry = place[1][y + b[1]]; ry < place[1][y + b[4]]; ry++) {
                        for (int rz = place[2][z + b[2]]; rz < place[2][z + b[5]]; rz++) rooms.fill(rx, ry, rz);
                    }
                }
            }
        }
        return new LineShape(rooms, lines, cells, use);
    }

    /** All boxes of one tiny block, those of its small pieces too. */
    private static int[][] boxes(final Cell c, final Function<BlockState, VoxelShape> part, final int step) {
        final List<int[]> out = new ArrayList<>();
        for (int p = 0; p <= c.small().size(); p++) {
            if (c.at(p).isAir()) continue;
            for (final AABB box : part.apply(c.at(p)).toAabbs()) out.add(fine(box, p, step));
        }
        return out.toArray(int[][]::new);
    }

    /** A box in the finest lines, kept within its own block (a fence is half a block too high) and never without a thickness. */
    private static int[] fine(final AABB box, final int part, final int step) {
        final double[] from = {box.minX, box.minY, box.minZ};
        final double[] to = {box.maxX, box.maxY, box.maxZ};
        final int room = part == 0 ? GRAIN : GRAIN / 2;
        final int[] out = new int[6];
        for (int a = 0; a < 3; a++) {
            final int first = part == 0 ? 0 : Spot.half(part, a) * room;
            final int low = step * Math.clamp(Math.round(from[a] * room / step), 0, room / step - 1);
            out[a] = first + low;
            out[a + 3] = first + step * Math.clamp(Math.round(to[a] * room / step), low / step + 1, room / step);
        }
        return out;
    }

    /** How many rooms its grid has. */
    int rooms() {
        return (lines[0].length - 1) * (lines[1].length - 1) * (lines[2].length - 1);
    }

    /** The game takes a shape apart to find room for an animal that grew, and joins all boxes again one by one: of a house one box is enough. */
    @Override
    public List<AABB> toAabbs() {
        return use == Use.CLIMB || use == Use.HOLD ? super.toAabbs() : List.of(bounds());
    }

    // ---- aiming -----------------------------------------------------------------------------------------------------

    /** The first room that is full on the way, and the side by which it is entered. */
    @Nullable
    @Override
    public BlockHitResult clip(final Vec3 from, final Vec3 to, final BlockPos pos) {
        final double[] way = {to.x - from.x, to.y - from.y, to.z - from.z};
        if (way[0] * way[0] + way[1] * way[1] + way[2] * way[2] < 1e-7) return null;
        final double[] start = {from.x - pos.getX(), from.y - pos.getY(), from.z - pos.getZ()};
        double t = 0;
        int by = -1;
        for (int a = 0; a < 3; a++) {
            final double first = lines[a][0];
            final double last = lines[a][lines[a].length - 1];
            if (Math.abs(way[a]) < 1e-12) {
                if (start[a] <= first || start[a] >= last) return null;
                continue;
            }
            if (way[a] > 0 ? start[a] >= last : start[a] <= first) return null;
            final double in = ((way[a] > 0 ? first : last) - start[a]) / way[a];
            if (in > t) {
                t = in;
                by = a;
            }
        }
        final int[] room = new int[3];
        final double[] next = new double[3];
        for (int a = 0; a < 3; a++) {
            room[a] = room(a, start[a] + way[a] * t, way[a]);
            if (room[a] < 0) return null;
            next[a] = crossing(a, room[a], start[a], way[a]);
        }
        final BlockPos plant = by < 0 ? plant(start) : null;
        while (t <= 1) {
            if (shape.isFull(room[0], room[1], room[2]) && !(plant != null && lies(room, plant))) {
                final Direction side = by < 0 ? Direction.getNearest(way[0], way[1], way[2]).getOpposite()
                        : Direction.fromAxisAndDirection(Direction.Axis.VALUES[by], way[by] > 0 ? Direction.AxisDirection.NEGATIVE : Direction.AxisDirection.POSITIVE);
                return new BlockHitResult(from.add(way[0] * t, way[1] * t, way[2] * t), side, pos, by < 0);
            }
            by = next[0] <= next[1] && next[0] <= next[2] ? 0 : next[1] <= next[2] ? 1 : 2;
            t = next[by];
            room[by] += way[by] > 0 ? 1 : -1;
            if (room[by] < 0 || room[by] >= lines[by].length - 1) return null;
            next[by] = crossing(by, room[by], start[by], way[by]);
        }
        return null;
    }

    /** The tiny block that somebody looks out of, if one walks through it: grass as high as they are, or a flower. */
    @Nullable
    private BlockPos plant(final double[] from) {
        if (use != Use.AIM) return null;
        final BlockPos in = BlockPos.containing(from[0] * TinyCells.SIDE, from[1] * TinyCells.SIDE, from[2] * TinyCells.SIDE);
        final BlockState s = cells.state(Spot.whole(in.getX(), in.getY(), in.getZ()));
        return s.isAir() || !s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty() ? null : in;
    }

    /** Whether a room is of this tiny block. A full one is never of two. */
    private boolean lies(final int[] room, final BlockPos in) {
        for (int a = 0; a < 3; a++) {
            final double middle = (lines[a][room[a]] + lines[a][room[a] + 1]) / 2 * TinyCells.SIDE;
            if (Mth.floor(middle) != in.get(Direction.Axis.VALUES[a])) return false;
        }
        return true;
    }

    /** Between which lines a place lies, on a line the one that lies ahead; -1 outside. */
    private int room(final int axis, final double at, final double way) {
        final double[] on = lines[axis];
        final int last = on.length - 2;
        if (at < on[0] - 1e-9 || at > on[last + 1] + 1e-9) return -1;
        int low = 0;
        int high = last;
        while (low < high) {
            final int middle = low + high + 1 >>> 1;
            if (on[middle] <= at + (way > 0 ? 1e-9 : -1e-9)) low = middle;
            else high = middle - 1;
        }
        return low;
    }

    private double crossing(final int axis, final int room, final double start, final double way) {
        return Math.abs(way) < 1e-12 ? Double.POSITIVE_INFINITY : (lines[axis][way > 0 ? room + 1 : room] - start) / way;
    }
}
