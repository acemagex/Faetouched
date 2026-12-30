package dev.acemagex.pollard.rules;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * The line round a square piece of wood where it is cut through.
 *
 * @param middle the middle of the cut
 * @param along  the way the wood runs
 * @param half   half its thickness, in blocks
 */
public record Girth(Vec3 middle, Direction along, double half) {

    /** A point of the line, and the way the face it is on looks. */
    public record Point(Vec3 at, Direction faces) {
    }

    /** The side a cut goes in from: from above, and into a piece that stands up from one side. */
    private Direction top() {
        return along.getAxis().isVertical() ? Direction.NORTH : Direction.UP;
    }

    private Direction side() {
        return top().getClockWise(along.getAxis());
    }

    /** All the way round, two points to a face. */
    public List<Point> round() {
        final List<Point> out = new ArrayList<>(8);
        Direction face = top();
        for (int n = 0; n < 4; n++) {
            final Direction next = face.getClockWise(along.getAxis());
            out.add(new Point(middle.relative(face, half).relative(next, -half), face));
            out.add(new Point(middle.relative(face, half).relative(next, half), face));
            face = next;
        }
        return out;
    }

    /** What is seen of a cut that is through this share of the wood, 0 to 1: right across the top, and as far down on both sides. */
    public List<Point> through(final double share) {
        final Direction top = top();
        final Direction side = side();
        final double down = half * (1 - 2 * Math.clamp(share, 0, 1));
        return List.of(
                new Point(middle.relative(side, -half).relative(top, down), side.getOpposite()),
                new Point(middle.relative(side, -half).relative(top, half), side.getOpposite()),
                new Point(middle.relative(top, half).relative(side, -half), top),
                new Point(middle.relative(top, half).relative(side, half), top),
                new Point(middle.relative(side, half).relative(top, half), side),
                new Point(middle.relative(side, half).relative(top, down), side));
    }
}
