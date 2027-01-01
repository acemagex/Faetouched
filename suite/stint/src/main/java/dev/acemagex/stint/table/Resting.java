package dev.acemagex.stint.table;

import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.Direction;

/**
 * How a piece rests on a tracing table and how it turns there: flat, so that the side that is worked looks up, and rolled over a quarter
 * turn at a time toward one of the four ways of the compass. Nothing else knows that it lies and does not stand. Pure.
 */
public final class Resting {

    /** Where the side that is worked looks. */
    static final Direction WORKED = Direction.UP;
    /** A piece tipped onto its end is as tall as it is long, and nobody sees the top of a tall one: the ends of one up to so many cells are worked, half a block. */
    static final int ENDS_UP_TO = 8;

    private Resting() {
    }

    /** As it is set on by somebody who stands at a side of the table: lengthwise before them, its first side up and its foot at their left. */
    public static Lie laid(final Direction from) {
        Lie l = new Lie(Direction.UP, Direction.SOUTH);
        while (l.inPiece(right(from)) != Direction.UP) l = l.turned(Direction.UP, 1);
        return l;
    }

    /** A quarter turn over: its upper side goes that way, and the one behind comes up. */
    public static Lie rolled(final Lie lie, final Direction to) {
        return lie.turned(Lie.cross(WORKED, to), 1);
    }

    /** The ways it can be rolled that bring up a side with something to trace on. */
    public static List<Direction> ways(final PieceShape shape, final Lie lie) {
        return Stream.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST).filter(d -> shape.side(worked(rolled(lie, d))).isPresent()).toList();
    }

    /** The number of the side that is worked. */
    static int worked(final Lie lie) {
        return Lie.number(lie.inPiece(WORKED));
    }

    /** To the right of whoever stands at a side of the table. */
    static Direction right(final Direction from) {
        return Lie.cross(Direction.UP, from);
    }
}
