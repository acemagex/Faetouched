package dev.acemagex.stint.table;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

/**
 * How a piece lies on a tracing table: which of its own directions points south and which up. That names each of the 24 ways it can
 * lie exactly, so no rounding gathers over many turns. In its own frame its first side faces south and its top up. Pure.
 */
public record Lie(Direction south, Direction up) {

    /** A piece's sides by number, from 1: the four round it, seen one after the other as it turns to the left, then its two ends. */
    private static final List<Direction> SIDES = List.of(Direction.SOUTH, Direction.EAST, Direction.NORTH, Direction.WEST, Direction.UP, Direction.DOWN);
    public static final int COUNT = SIDES.size();

    public static final Codec<Lie> CODEC = RecordCodecBuilder.<Lie>create(i -> i.group(
            Direction.CODEC.optionalFieldOf("south", Direction.SOUTH).forGetter(Lie::south),
            Direction.CODEC.optionalFieldOf("up", Direction.UP).forGetter(Lie::up)).apply(i, Lie::of));

    public Lie {
        if (south.getAxis() == up.getAxis()) throw new IllegalArgumentException("a piece cannot lie with its " + south + " to the south and its " + up + " up");
    }

    private static Lie of(final Direction south, final Direction up) {
        return south.getAxis() == up.getAxis() ? new Lie(Direction.SOUTH, Direction.UP) : new Lie(south, up);
    }

    /** Upright, its first side toward a direction of the compass. */
    public static Lie facing(final Direction toward) {
        Lie l = new Lie(Direction.SOUTH, Direction.UP);
        while (l.inPiece(toward) != Direction.SOUTH) l = l.turned(Direction.UP, 1);
        return l;
    }

    static int number(final Direction side) {
        return SIDES.indexOf(side) + 1;
    }

    static Direction side(final int number) {
        return SIDES.get(number - 1);
    }

    /** The direction square to both, as the thumb of the right hand. */
    static Direction cross(final Direction a, final Direction b) {
        return Direction.getNearest(a.getStepY() * b.getStepZ() - a.getStepZ() * b.getStepY(), a.getStepZ() * b.getStepX() - a.getStepX() * b.getStepZ(),
                a.getStepX() * b.getStepY() - a.getStepY() * b.getStepX());
    }

    private Direction east() {
        return cross(up, south);
    }

    /** The piece's own direction that points a way of the world. */
    public Direction inPiece(final Direction world) {
        final Direction plus = switch (world.getAxis()) {
            case X -> east();
            case Y -> up;
            case Z -> south;
        };
        return world.getAxisDirection() == Direction.AxisDirection.POSITIVE ? plus : plus.getOpposite();
    }

    /** The way of the world one of the piece's own directions points. */
    public Direction inWorld(final Direction piece) {
        for (final Direction d : Direction.values()) if (inPiece(d) == piece) return d;
        throw new IllegalStateException(this + " has no " + piece);
    }

    /** A way from the piece's middle, in its own frame, as it points in the world. */
    public Vec3 inWorld(final Vec3 piece) {
        return new Vec3(along(piece, east()), along(piece, up), along(piece, south));
    }

    private static double along(final Vec3 v, final Direction d) {
        return v.x * d.getStepX() + v.y * d.getStepY() + v.z * d.getStepZ();
    }

    /** Quarter turns about a way of the world, counter-clockwise seen from its tip. */
    public Lie turned(final Direction about, final int quarters) {
        Lie l = this;
        for (int n = Math.floorMod(quarters, 4); n > 0; n--) l = new Lie(l.inPiece(before(Direction.SOUTH, about)), l.inPiece(before(Direction.UP, about)));
        return l;
    }

    /** What a quarter turn about a way brings to where {@code d} points. */
    private static Direction before(final Direction d, final Direction about) {
        return d.getAxis() == about.getAxis() ? d : cross(d, about);
    }

    /** The turn from the piece's own frame into the world's. */
    public Quaternionf rotation() {
        final Direction e = east();
        return new Quaternionf().setFromNormalized(new Matrix3f(e.getStepX(), up.getStepX(), south.getStepX(), e.getStepY(), up.getStepY(), south.getStepY(),
                e.getStepZ(), up.getStepZ(), south.getStepZ()));
    }
}
