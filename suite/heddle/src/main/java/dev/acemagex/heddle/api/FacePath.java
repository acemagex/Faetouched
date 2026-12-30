package dev.acemagex.heddle.api;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Ribbons over block faces (H6; suite/heddle/docs/scenes-props-and-drawings.md), worked out from a question about blocks only, so it runs
 * on either side and in a plain test. The turn at a face's edge is the drawing trial's rule (seen in the game): a block
 * diagonally in front (beside the next cell, out from the face) is a concave corner and the path climbs that block's
 * face; a block straight ahead continues on the same face; neither is a convex corner and the path wraps over the edge.
 * A corner is two points at one world position on two faces, so {@link Drawing.Ribbon} trims or extends each strip there.
 * Implemented by Heddle only.
 *
 * <p>Since 0.10.0.
 */
public final class FacePath {

    /** The most turns a walk takes. */
    public static final int MAX_TURNS = 64;
    /** The most face cells a search for {@link #between} visits. */
    public static final int MAX_CELLS = 4096;

    private FacePath() {
    }

    /** What a path asks of the world. Implemented by a mod (or a lambda); only default methods are ever added. */
    public interface Surface {
        /** Whether the block hides a face beside it (a full opaque block, in the game's words). */
        boolean opaque(BlockPos pos);

        /** Whether the path may run over this block's faces; by default every opaque block. */
        default boolean carries(final BlockPos pos) {
            return opaque(pos);
        }
    }

    /**
     * From a face point, {@code length} blocks across the surface in {@code heading} (a direction across the face, not
     * along its normal), turning at edges. Stops early after {@link #MAX_TURNS} turns, or where the next face may not
     * carry it.
     */
    public static List<RibbonPoint> walk(final Surface surface, final Anchor.Face start, final Direction heading, final double length) {
        Objects.requireNonNull(surface, "surface");
        Objects.requireNonNull(start, "start");
        if (heading.getAxis() == start.face().getAxis()) throw new IllegalArgumentException("a walk heads across its face, not along " + heading);
        final List<RibbonPoint> out = new ArrayList<>();
        out.add(new RibbonPoint(start));
        BlockPos b = start.pos();
        Direction n = start.face();
        Direction d = heading;
        Vec3 p = start.world();
        double left = length;
        for (int i = 0; i <= MAX_TURNS && left > 1e-9; i++) {
            final double coord = component(p, d);
            final double edge = d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? component(b, d) + 1 : component(b, d);
            final double toEdge = Math.abs(edge - coord);
            if (toEdge >= left) {
                out.add(new RibbonPoint(AnchorFrames.faceAnchor(b, n, p.add(step(d, left)))));
                break;
            }
            final Vec3 e = p.add(step(d, toEdge));
            left -= toEdge;
            final Cell next = next(surface, b, n, d);
            if (next == null) {
                out.add(new RibbonPoint(AnchorFrames.faceAnchor(b, n, e)));
                break;
            }
            out.add(new RibbonPoint(AnchorFrames.faceAnchor(b, n, e)));
            if (next.face != n) out.add(new RibbonPoint(AnchorFrames.faceAnchor(next.pos, next.face, e)));
            b = next.pos;
            n = next.face;
            d = next.heading;
            p = e;
        }
        return List.copyOf(out);
    }

    /**
     * The shortest path over faces from one face point to another (breadth first over face cells, through faces whose
     * block may carry the path and is not hidden by the block beside it), or empty when there is none within
     * {@link #MAX_CELLS} cells or {@code maxLength} blocks. The path runs from the start point to the middle of each cell
     * edge it crosses, then to the end point; at a corner the edge point is given on both faces.
     */
    public static Optional<List<RibbonPoint>> between(final Surface surface, final Anchor.Face from, final Anchor.Face to, final double maxLength) {
        Objects.requireNonNull(surface, "surface");
        final Cell start = new Cell(from.pos(), from.face(), null);
        final Cell goal = new Cell(to.pos(), to.face(), null);
        if (!exposed(surface, start) || !exposed(surface, goal)) return Optional.empty();
        final Map<Cell, Cell> cameFrom = new HashMap<>();
        final Map<Cell, Direction> cameBy = new HashMap<>();
        final ArrayDeque<Cell> queue = new ArrayDeque<>();
        final Cell s0 = key(start);
        cameFrom.put(s0, s0);
        queue.add(s0);
        final int maxSteps = (int) Math.ceil(Math.max(0, maxLength)) + 1;
        final Map<Cell, Integer> depth = new HashMap<>();
        depth.put(s0, 0);
        Cell found = null;
        while (!queue.isEmpty() && cameFrom.size() <= MAX_CELLS) {
            final Cell c = queue.poll();
            if (c.equals(key(goal))) {
                found = c;
                break;
            }
            if (depth.get(c) >= maxSteps) continue;
            for (final Direction d : Direction.values()) {
                if (d.getAxis() == c.face.getAxis()) continue;
                final Cell n = next(surface, c.pos, c.face, d);
                if (n == null) continue;
                final Cell k = key(n);
                if (cameFrom.containsKey(k)) continue;
                cameFrom.put(k, c);
                cameBy.put(k, d);
                depth.put(k, depth.get(c) + 1);
                queue.add(k);
            }
        }
        if (found == null) return Optional.empty();
        final List<Cell> cells = new ArrayList<>();
        for (Cell c = found; ; c = cameFrom.get(c)) {
            cells.add(0, c);
            if (cameFrom.get(c).equals(c)) break;
        }
        final List<RibbonPoint> out = new ArrayList<>();
        out.add(new RibbonPoint(from));
        for (int i = 1; i < cells.size(); i++) {
            final Cell a = cells.get(i - 1);
            final Cell c = cells.get(i);
            final Direction d = cameBy.get(c);
            final Vec3 edge = edgeMiddle(a.pos, a.face, d);
            out.add(new RibbonPoint(AnchorFrames.faceAnchor(a.pos, a.face, edge)));
            if (c.face != a.face) out.add(new RibbonPoint(AnchorFrames.faceAnchor(c.pos, c.face, edge)));
        }
        out.add(new RibbonPoint(to));
        if (length(out) > maxLength + 1e-6) return Optional.empty();
        return Optional.of(List.copyOf(out));
    }

    /** A ribbon's length in blocks, through its points' world positions (face points only; other anchors count as 0). */
    public static double length(final List<RibbonPoint> points) {
        double sum = 0;
        for (int i = 1; i < points.size(); i++) {
            if (points.get(i - 1).at() instanceof Anchor.Face a && points.get(i).at() instanceof Anchor.Face b) sum += a.world().distanceTo(b.world());
        }
        return sum;
    }

    /** A face cell, and the heading the path leaves it in (unused in keys). */
    private record Cell(BlockPos pos, Direction face, Direction heading) { }

    private static Cell key(final Cell c) {
        return new Cell(c.pos, c.face, null);
    }

    private static boolean exposed(final Surface s, final Cell c) {
        return s.carries(c.pos) && !s.opaque(c.pos.relative(c.face));
    }

    /** The cell the path reaches crossing the edge of face {@code n} of block {@code b} in heading {@code d}, or null. */
    private static Cell next(final Surface s, final BlockPos b, final Direction n, final Direction d) {
        final BlockPos ahead = b.relative(d);
        final BlockPos diagonal = ahead.relative(n);
        if (s.opaque(diagonal)) {
            return s.carries(diagonal) ? new Cell(diagonal, d.getOpposite(), n) : null;   // concave: climb the block in front
        }
        if (s.opaque(ahead)) {
            return s.carries(ahead) ? new Cell(ahead, n, d) : null;                       // straight on
        }
        return new Cell(b, d, n.getOpposite());                                          // convex: over the edge
    }

    /** The middle of the edge of face {@code n} of block {@code b} in heading {@code d}. */
    private static Vec3 edgeMiddle(final BlockPos b, final Direction n, final Direction d) {
        final Vec3 centre = Vec3.atCenterOf(b);
        return centre.add(n.getStepX() * 0.5, n.getStepY() * 0.5, n.getStepZ() * 0.5).add(d.getStepX() * 0.5, d.getStepY() * 0.5, d.getStepZ() * 0.5);
    }

    private static Vec3 step(final Direction d, final double len) {
        return new Vec3(d.getStepX() * len, d.getStepY() * len, d.getStepZ() * len);
    }

    private static double component(final Vec3 v, final Direction d) {
        return switch (d.getAxis()) {
            case X -> v.x;
            case Y -> v.y;
            case Z -> v.z;
        };
    }

    private static int component(final BlockPos b, final Direction d) {
        return switch (d.getAxis()) {
            case X -> b.getX();
            case Y -> b.getY();
            case Z -> b.getZ();
        };
    }
}
