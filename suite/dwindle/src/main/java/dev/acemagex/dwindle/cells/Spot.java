package dev.acemagex.dwindle.cells;

import dev.acemagex.dwindle.rules.Flood;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;

/**
 * Where a block can stand in a real one of tiny ones (docs/tiny-blocks.md): a whole tiny block, or one of the eight small pieces that
 * fit into one, each half as large. A plain number, since chests are kept by it: the whole ones come first, by {@link Flood#index}.
 */
public final class Spot {

    /** Beyond the edge of the real block. */
    public static final int NONE = -1;

    /** What can stand in one tiny block: itself, or eight small pieces. */
    static final int PARTS = 9;
    /** How many there are. */
    public static final int ALL = TinyCells.SIZE * PARTS;

    private Spot() {
    }

    /** A whole tiny block. */
    public static int whole(final int x, final int y, final int z) {
        return of(x, y, z, false);
    }

    /** A small piece, by halves of tiny blocks: twice as many to an edge. */
    public static int small(final int x, final int y, final int z) {
        return of(x, y, z, true);
    }

    private static int of(final int x, final int y, final int z, final boolean small) {
        final int side = small ? 2 * TinyCells.SIDE : TinyCells.SIDE;
        if (x < 0 || y < 0 || z < 0 || x >= side || y >= side || z >= side) return NONE;
        return small ? Flood.index(x >> 1, y >> 1, z >> 1) + TinyCells.SIZE * (1 + (x & 1 | (y & 1) << 1 | (z & 1) << 2)) : Flood.index(x, y, z);
    }

    public static boolean small(final int spot) {
        return spot >= TinyCells.SIZE;
    }

    /** The tiny block that it lies in. */
    public static int cell(final int spot) {
        return spot % TinyCells.SIZE;
    }

    /** Which part of that tiny block: 0 is the whole, and the small pieces follow. */
    static int part(final int spot) {
        return spot / TinyCells.SIZE;
    }

    /** Which half of the tiny block a small piece lies in along an axis, 0 or 1. */
    static int half(final int part, final int axis) {
        return part - 1 >> axis & 1;
    }

    /** Its place among those as large as it. */
    public static BlockPos place(final int spot) {
        final int cell = cell(spot);
        final int x = cell % TinyCells.SIDE;
        final int y = cell / TinyCells.SIDE / TinyCells.SIDE;
        final int z = cell / TinyCells.SIDE % TinyCells.SIDE;
        final int part = part(spot);
        return part == 0 ? new BlockPos(x, y, z) : new BlockPos(2 * x + half(part, 0), 2 * y + half(part, 1), 2 * z + half(part, 2));
    }

    /** As a share of a tiny block. */
    public static double size(final int spot) {
        return small(spot) ? 0.5 : 1;
    }

    /** Its lowest corner, in tiny blocks. */
    public static Vec3 corner(final int spot) {
        return Vec3.atLowerCornerOf(place(spot)).scale(size(spot));
    }

    /** What is as large and stands beside it, or {@link #NONE}. */
    public static int beside(final int spot, final Direction to) {
        final BlockPos p = place(spot).relative(to);
        return of(p.getX(), p.getY(), p.getZ(), small(spot));
    }

    /** The same, counted in the next real block where this one ends. */
    public static int over(final int spot, final Direction to) {
        final int side = small(spot) ? 2 * TinyCells.SIDE : TinyCells.SIDE;
        final BlockPos p = place(spot).relative(to);
        return of(Math.floorMod(p.getX(), side), Math.floorMod(p.getY(), side), Math.floorMod(p.getZ(), side), small(spot));
    }

    /** Where it comes to lie as the real block is turned about its middle. */
    public static int turned(final int spot, final Rotation by) {
        final BlockPos p = place(spot);
        final int last = (small(spot) ? 2 * TinyCells.SIDE : TinyCells.SIDE) - 1;
        return switch (by) {
            case NONE -> spot;
            case CLOCKWISE_90 -> of(last - p.getZ(), p.getY(), p.getX(), small(spot));
            case CLOCKWISE_180 -> of(last - p.getX(), p.getY(), last - p.getZ(), small(spot));
            case COUNTERCLOCKWISE_90 -> of(p.getZ(), p.getY(), last - p.getX(), small(spot));
        };
    }
}
