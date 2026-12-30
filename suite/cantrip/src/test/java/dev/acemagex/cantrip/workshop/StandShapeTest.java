package dev.acemagex.cantrip.workshop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

/** Where the parts of a staff stand are: apart from each other, and each face on the side it is said to be on. */
class StandShapeTest {

    private static final List<Direction> SIDES = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);

    @Test
    void noPartHidesInAnother() {
        final List<AABB> all = new ArrayList<>(List.of(StandShape.ring(), StandShape.grip(), StandShape.shaft(false), StandShape.head()));
        SIDES.forEach(s -> all.add(StandShape.socket(s)));
        for (int i = 0; i < all.size(); i++) for (int o = 0; o < i; o++) {
            // A socket stands out from the column, and only its inner edge may lie within it: so a click from its side meets it first.
            final AABB both = all.get(i).intersect(all.get(o));
            assertFalse(all.get(i).intersects(all.get(o)) && both.getXsize() * both.getYsize() * both.getZsize() > 0.002, "parts " + i + " and " + o + " share " + both);
        }
        all.forEach(b -> assertTrue(b.minY >= StandShape.TOP - 1.0E-9 && b.maxY <= StandShape.TIP + 1.0E-9, "a part outside the staff's height: " + b));
        assertEquals(StandShape.TOP, StandShape.shaft(true).minY, 1.0E-9);
        assertEquals(StandShape.TIP, StandShape.shaft(true).maxY, 1.0E-9);
    }

    @Test
    void theFacesGoRoundFromTheFront() {
        assertEquals(List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST), List.of(StandShape.side(Direction.NORTH, 0), StandShape.side(Direction.NORTH, 1),
                StandShape.side(Direction.NORTH, 2), StandShape.side(Direction.NORTH, 3)));
        for (final Direction front : SIDES) {
            assertEquals(front, StandShape.side(front, 0), "the first face is the front");
            final Set<Direction> all = EnumSet.noneOf(Direction.class);
            for (int i = 0; i < 4; i++) {
                all.add(StandShape.side(front, i));
                assertEquals(StandShape.side(front, i).getClockWise(), StandShape.side(front.getClockWise(), i), "a turn takes every face on by one side");
            }
            assertEquals(4, all.size());
        }
    }

    @Test
    void aFacePointsWhereItsGemStands() {
        for (final Direction side : SIDES) {
            assertTrue(StandShape.gem(side).x * side.getStepX() + StandShape.gem(side).z * side.getStepZ() > 0.1, "the gem of " + side);
            // A prop's front looks south; turned by yaw about the upright axis, south goes to (sin, cos).
            final double yaw = Math.toRadians(StandShape.yaw(side));
            assertEquals(side.getStepX(), Math.sin(yaw), 1.0E-6, "yaw of " + side);
            assertEquals(side.getStepZ(), Math.cos(yaw), 1.0E-6, "yaw of " + side);
        }
    }

    @Test
    void aPartsNameSaysItsFace() {
        for (int i = 0; i < 4; i++) assertEquals(OptionalInt.of(i), StandShape.face(StandShape.face(i)));
        for (final String part : List.of("shaft", "head", "grip", "turn", "face_", "face_10", "")) assertEquals(OptionalInt.empty(), StandShape.face(part), part);
    }
}
