package dev.acemagex.stint.table;

import net.minecraft.core.Direction;

/** The four ways a piece is rolled over, as whoever stands at the table means them: its upper side goes left, right, away from them or toward them. Pure. */
public enum Way {
    LEFT, RIGHT, UP, DOWN;

    /** The way of the compass it is for somebody at a side of the table. */
    public Direction from(final Direction side) {
        return switch (this) {
            case LEFT -> Resting.right(side).getOpposite();
            case RIGHT -> Resting.right(side);
            case UP -> side.getOpposite();
            case DOWN -> side;
        };
    }
}
