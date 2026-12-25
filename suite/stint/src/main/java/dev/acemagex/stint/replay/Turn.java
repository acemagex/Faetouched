package dev.acemagex.stint.replay;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.CellMask;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;

/** Quarter turns about the upright middle of a piece's block, seen from above: its cells, points near it and faces of blocks. Internal. */
public final class Turn {

    private Turn() {
    }

    /** The turn that undoes this one. */
    public static Rotation back(final Rotation r) {
        return switch (r) {
            case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90;
            case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90;
            default -> r;
        };
    }

    /** A cell's index in a grid that is {@code n} cells wide and deep. */
    public static int cell(final int cell, final int n, final Rotation r) {
        final int x = cell % n;
        final int z = cell / n % n;
        final int layer = cell - x - z * n;
        final int last = n - 1;
        return layer + switch (r) {
            case NONE -> z * n + x;
            case CLOCKWISE_90 -> x * n + last - z;
            case CLOCKWISE_180 -> (last - z) * n + last - x;
            case COUNTERCLOCKWISE_90 -> (last - x) * n + z;
        };
    }

    /** A whole piece's cells, as wide as it is deep. */
    public static CellMask cells(final CellMask m, final Rotation r) {
        if (m.nx() != m.nz()) throw new IllegalArgumentException("only cells as wide as they are deep can be turned, not " + m);
        final CellGrid g = CellGrid.empty(m.resolution(), m.nx(), m.ny(), m.nz());
        final IntArrayList on = new IntArrayList();
        for (int i = 0; i < m.size(); i++) if (m.has(i)) on.add(cell(i, m.nx(), r));
        g.add(on);
        return g.mask();
    }

    /** A point, in blocks from the low corner of the piece's block. */
    public static Vec3 point(final Vec3 p, final Rotation r) {
        return switch (r) {
            case NONE -> p;
            case CLOCKWISE_90 -> new Vec3(1 - p.z, p.y, p.x);
            case CLOCKWISE_180 -> new Vec3(1 - p.x, p.y, 1 - p.z);
            case COUNTERCLOCKWISE_90 -> new Vec3(p.z, p.y, 1 - p.x);
        };
    }

    /** A point on a block's face, the block counted from the piece's own. A side's two numbers run along it as seen from outside, so they stay. */
    public static Anchor.Face face(final Anchor.Face f, final Rotation r) {
        final BlockPos pos = f.pos().rotate(r);
        if (f.face().getAxis() != Direction.Axis.Y) return new Anchor.Face(pos, r.rotate(f.face()), f.u(), f.v());
        final Vec3 p = point(f.local(), r);
        final double v = f.face() == Direction.UP ? p.z : 1 - p.z;
        return new Anchor.Face(pos, f.face(), (float) p.x, (float) v);
    }
}
