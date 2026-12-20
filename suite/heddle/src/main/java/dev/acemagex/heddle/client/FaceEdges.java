package dev.acemagex.heddle.client;

import dev.acemagex.heddle.api.BlockFace;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * The edges of a set of block faces (0.15.0, B-185): each face's four sides as unit segments on the block grid, every
 * segment kept once however many faces share it. With {@code flatJoins} false, a segment shared by exactly two faces
 * facing the same way (two faces side by side in one plane) is left out, so what stays is the set's border and the
 * places its surface turns. Each kept segment is pushed a hair off the faces along the sum of their normals, so a line
 * never sits inside a block's face. Pure. Internal.
 */
final class FaceEdges {

    /** How far a line sits off the faces it borders: the same hair as a block outline's (0.002 of a block). */
    static final float LIFT = 0.002F;

    private FaceEdges() {
    }

    /** A segment from a lattice point one block along an axis (0 x, 1 y, 2 z), and the lift to draw it with. */
    record Edge(int x, int y, int z, int axis, float lx, float ly, float lz, int dirs) {
        int x1() {
            return x + (axis == 0 ? 1 : 0);
        }

        int y1() {
            return y + (axis == 1 ? 1 : 0);
        }

        int z1() {
            return z + (axis == 2 ? 1 : 0);
        }
    }

    private record Key(int x, int y, int z, int axis) { }

    /**
     * Whether an edge borders a face turned toward a point (the camera), in world units (0.17.0, B-196): a face is turned
     * to the point when the point lies on its outward side of its plane. The edge lies in the plane of every face that
     * shares it, so its own start point serves for each. An edge of {@code FaceOutline.Edges.FACING} is drawn when this
     * holds.
     */
    static boolean facing(final Edge e, final double cx, final double cy, final double cz) {
        for (int d = 0; d < 6; d++) {
            if ((e.dirs() & 1 << d) == 0) continue;
            final Direction n = Direction.from3DDataValue(d);
            if ((cx - e.x()) * n.getStepX() + (cy - e.y()) * n.getStepY() + (cz - e.z()) * n.getStepZ() > 0) return true;
        }
        return false;
    }

    /** The edges to draw for a set of faces. */
    static List<Edge> edges(final Collection<BlockFace> faces, final boolean flatJoins) {
        final Map<Key, List<Direction>> shared = new LinkedHashMap<>();
        for (final BlockFace f : faces) for (final Key k : sides(f)) shared.computeIfAbsent(k, x -> new ArrayList<>(2)).add(f.face());
        final List<Edge> out = new ArrayList<>(shared.size());
        for (final Map.Entry<Key, List<Direction>> e : shared.entrySet()) {
            final List<Direction> by = e.getValue();
            if (!flatJoins && by.size() == 2 && by.get(0) == by.get(1)) continue;
            int sx = 0;
            int sy = 0;
            int sz = 0;
            int dirs = 0;
            for (final Direction d : by) {
                sx += d.getStepX();
                sy += d.getStepY();
                sz += d.getStepZ();
                dirs |= 1 << d.get3DDataValue();
            }
            final Key k = e.getKey();
            out.add(new Edge(k.x(), k.y(), k.z(), k.axis(), Math.signum(sx) * LIFT, Math.signum(sy) * LIFT, Math.signum(sz) * LIFT, dirs));
        }
        return out;
    }

    /** A face's four sides: the face lies in the plane at its block's far side along its normal (near side for a negative one). */
    private static List<Key> sides(final BlockFace f) {
        final BlockPos p = f.pos();
        final Direction d = f.face();
        final int n = d.getAxis().ordinal();
        final int[] at = {p.getX(), p.getY(), p.getZ()};
        if (d.getAxisDirection() == Direction.AxisDirection.POSITIVE) at[n] += 1;
        final int a = (n + 1) % 3;
        final int b = (n + 2) % 3;
        final List<Key> out = new ArrayList<>(4);
        // two sides along axis a (at b and at b + 1), two along axis b (at a and at a + 1)
        for (int i = 0; i < 2; i++) {
            final int[] s = at.clone();
            s[b] += i;
            out.add(new Key(s[0], s[1], s[2], a));
        }
        for (int i = 0; i < 2; i++) {
            final int[] s = at.clone();
            s[a] += i;
            out.add(new Key(s[0], s[1], s[2], b));
        }
        return out;
    }
}
