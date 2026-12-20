package dev.acemagex.stint.pattern;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.Vec3;

/**
 * The cells of each shape the pattern editor works with (docs/api-sketch-patterns.md, section 3), each clipped to the
 * log. Pure: what becomes of the cells (taken, added, selected) is the caller's.
 */
public final class PatternShapes {

    /** The shapes, in the order sneak and scroll steps through them. */
    public enum Shape {
        CELL(1), CUBE_2(2), CUBE_3(3), LINE(0), PLANE(0), BOX(0), PUSH(0);

        private final int side;

        Shape(final int side) {
            this.side = side;
        }

        /** A cube's side in cells; 0 for a shape that is no cube. */
        public int side() {
            return side;
        }

        /** Whether it begins with a point and then another: a box's base does, its depth comes after. */
        public boolean twoPoints() {
            return this == LINE || this == PLANE || this == BOX;
        }

        public Shape next(final int by) {
            return values()[Math.floorMod(ordinal() + by, values().length)];
        }
    }

    private PatternShapes() {
    }

    /** The two axes across a direction, in the order carving's lean names them: x -> (y, z), y -> (x, z), z -> (x, y). */
    static int[] across(final Direction.Axis axis) {
        return switch (axis) {
            case X -> new int[] {1, 2};
            case Y -> new int[] {0, 2};
            case Z -> new int[] {0, 1};
        };
    }

    /**
     * The cube of side {@code n} that starts at a cell and goes {@code n} cells along {@code going}: into the wood to
     * take or select, out of it to add. Across that direction it is centred on the cell, an even side leaning to the side
     * of the cell that {@code point} (in cells) is on, as carving's cubes do.
     */
    public static IntList cube(final Size size, final Vec3i start, final Direction going, final int n, final Vec3 point) {
        final int[] lo = corner(start, going, n, point);
        final IntArrayList out = new IntArrayList(n * n * n);
        for (int y = lo[1]; y < lo[1] + n; y++) {
            for (int z = lo[2]; z < lo[2] + n; z++) {
                for (int x = lo[0]; x < lo[0] + n; x++) if (size.inside(x, y, z)) out.add(size.index(x, y, z));
            }
        }
        return out;
    }

    private static int[] corner(final Vec3i start, final Direction going, final int n, final Vec3 point) {
        final int[] c = {start.getX(), start.getY(), start.getZ()};
        if (going.getAxisDirection() == Direction.AxisDirection.NEGATIVE) c[going.getAxis().ordinal()] -= n - 1;
        final double[] p = {point.x, point.y, point.z};
        for (final int a : across(going.getAxis())) {
            final boolean low = p[a] - Math.floor(p[a]) < 0.5;
            c[a] -= (n - 1) / 2 + (n % 2 == 0 && low ? 1 : 0);
        }
        return c;
    }

    /**
     * The thin line between two cells, both included: one cell for each step along its longest axis, the others rounded
     * to the nearest cell, so it is the same line from either end.
     */
    public static IntList line(final Size size, final int from, final int to) {
        // always worked out from the lower index, so a tie rounds alike whichever end was pressed first
        final Vec3i a = size.at(Math.min(from, to));
        final Vec3i b = size.at(Math.max(from, to));
        final int dx = b.getX() - a.getX();
        final int dy = b.getY() - a.getY();
        final int dz = b.getZ() - a.getZ();
        final int steps = Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)));
        final IntArrayList out = new IntArrayList(steps + 1);
        for (int i = 0; i <= steps; i++) {
            out.add(size.index(a.getX() + share(dx, i, steps), a.getY() + share(dy, i, steps), a.getZ() + share(dz, i, steps)));
        }
        return out;
    }

    /** {@code d * i / steps} rounded to the nearest whole number, in whole numbers. */
    private static int share(final int d, final int i, final int steps) {
        return steps == 0 ? 0 : Math.floorDiv(2 * d * i + steps, 2 * steps);
    }

    /** The box on a {@link #plane}'s rectangle, {@code n} layers of it going one way, the first its own; clipped to the log. */
    public static IntList box(final Size size, final IntList base, final Direction going, final int n) {
        final IntArrayList out = new IntArrayList(base.size() * n);
        for (int i = 0; i < base.size(); i++) {
            for (int k = 0; k < n; k++) {
                final Vec3i c = size.at(base.getInt(i)).relative(going, k);
                if (size.inside(c)) out.add(size.index(c));
            }
        }
        out.sort(null);
        return out;
    }

    /** How many layers there are from a cell to the log's edge, its own counted. */
    public static int toEdge(final Size size, final int cell, final Direction going) {
        final Vec3i c = size.at(cell);
        final int at = going.getAxis().choose(c.getX(), c.getY(), c.getZ());
        return going.getAxisDirection() == Direction.AxisDirection.POSITIVE ? size.along(going.getAxis().ordinal()) - at : at + 1;
    }

    /** The rectangle between two cells, one cell thick: {@code to}'s coordinate along {@code axis} is read as {@code from}'s. */
    public static IntList plane(final Size size, final int from, final int to, final Direction.Axis axis) {
        final Vec3i a = size.at(from);
        final Vec3i second = size.at(to);
        final Vec3i b = switch (axis) {
            case X -> new Vec3i(a.getX(), second.getY(), second.getZ());
            case Y -> new Vec3i(second.getX(), a.getY(), second.getZ());
            case Z -> new Vec3i(second.getX(), second.getY(), a.getZ());
        };
        final IntArrayList out = new IntArrayList();
        for (int y = Math.min(a.getY(), b.getY()); y <= Math.max(a.getY(), b.getY()); y++) {
            for (int z = Math.min(a.getZ(), b.getZ()); z <= Math.max(a.getZ(), b.getZ()); z++) {
                for (int x = Math.min(a.getX(), b.getX()); x <= Math.max(a.getX(), b.getX()); x++) out.add(size.index(x, y, z));
            }
        }
        return out;
    }
}
