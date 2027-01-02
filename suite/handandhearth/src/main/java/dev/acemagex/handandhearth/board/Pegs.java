package dev.acemagex.handandhearth.board;

import dev.acemagex.handandhearth.surface.Grid;
import dev.acemagex.heddle.api.PropPose;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Where a board's six pegs are, measured from the middle of its block's floor: three side by side in two rows. The first is at the top on
 * the left, as somebody who stands before the board sees it.
 *
 * @param front    the side it is looked at from
 * @param standing on feet of its own, in the middle of its block; otherwise it hangs at the back of it
 */
record Pegs(Direction front, boolean standing) {

    static final int COUNT = 6;
    private static final int ACROSS = 3;

    /** How thick the board is. */
    static final double THICK = 0.125;
    private static final double WIDE = 0.3125;
    private static final double TOP_ROW = 0.74;
    private static final double LOW_ROW = 0.3;
    /** What the crosshair meets: a little less than the room there is, so that none touches the next. */
    private static final double BOX_WIDE = 0.3;
    private static final double BOX_HIGH = 0.4;
    private static final double BOX_DEEP = 0.15;
    /** A pattern's own size, and the picked one's: from the front its size is what tells it from the others, three blocks away. */
    private static final float SIZE = 0.3F;
    private static final float PICKED_SIZE = 0.42F;
    /** How far the middle of a pattern is before the board, flat on it and pulled forward. */
    private static final double FLAT = 0.03;
    private static final double PULLED = 0.18;
    private static final float TIPPED = 20;
    private static final Vec3 MIDDLE = new Vec3(0.5, 0.5, 0.5);

    /** How far before the middle of the block the board's face is. */
    double face() {
        return standing ? THICK / 2 : THICK - 0.5;
    }

    private Vec3 at(final int peg, final double before) {
        return Grid.turned((peg % ACROSS - 1) * WIDE, peg < ACROSS ? TOP_ROW : LOW_ROW, face() + before, front);
    }

    AABB box(final int peg) {
        return Grid.box(at(peg, BOX_DEEP / 2).subtract(0, BOX_HIGH / 2, 0), BOX_WIDE, BOX_DEEP, BOX_HIGH, front);
    }

    /** Flat on the board, or for the picked one pulled forward, with its top toward whoever looks. */
    PropPose pose(final int peg, final boolean picked) {
        return new PropPose(at(peg, picked ? PULLED : FLAT), new Vector3f(picked ? TIPPED : 0, -front.toYRot(), 0), picked ? PICKED_SIZE : SIZE, MIDDLE);
    }
}
