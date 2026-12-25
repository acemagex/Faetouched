package dev.acemagex.pollard.rules;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.AnchorFrames;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * The bark at a trunk's foot. Dynamic Trees draws a trunk as a square post about the middle of its block, thinner or
 * thicker than the block, so its bark lies on no block's face: every cut and every wedge is placed from here.
 *
 * @param base   the lowest trunk block
 * @param radius half the trunk's thickness, in pixels
 */
public record Bark(BlockPos base, int radius) {

    /** How high above the foot the notch's level cut is, in blocks. */
    public static final double FLOOR = 0.375;
    /** How high its sloping cut begins. */
    public static final double TOP = 0.75;
    /** How high the back cut is: a little above the level cut, so that a step of wood is left to hinge on. */
    public static final double BACK = 0.4375;

    private static final double PIXELS = 16;
    private static final double A_HAIR = 1e-3;

    /** From the middle of the trunk to its bark, in blocks. */
    public double half() {
        return radius / PIXELS;
    }

    /** From bark to bark. */
    public double wide() {
        return 2 * half();
    }

    /** The side of the trunk that somebody at this place stands before. */
    public Direction before(final Vec3 at) {
        final double east = at.x - (base.getX() + 0.5);
        final double south = at.z - (base.getZ() + 0.5);
        if (Math.abs(east) > Math.abs(south)) return east > 0 ? Direction.EAST : Direction.WEST;
        return south > 0 ? Direction.SOUTH : Direction.NORTH;
    }

    /**
     * A place at a side of the trunk.
     *
     * @param right how far to the right of its middle, seen by one who stands before it
     * @param up    how far above the foot
     * @param out   how far before the bark
     */
    public Vec3 at(final Direction side, final double right, final double up, final double out) {
        final Vec3 along = AnchorFrames.uAxis(side);
        final double far = half() + out;
        return new Vec3(base.getX() + 0.5 + side.getStepX() * far + along.x * right, base.getY() + up, base.getZ() + 0.5 + side.getStepZ() * far + along.z * right);
    }

    /**
     * A place on the bark as Heddle anchors things: on the face of the block it lies in.
     *
     * @param on     the point of that face
     * @param behind how far behind that face the bark lies
     */
    public record Place(Anchor.Face on, double behind) {
    }

    public Place place(final Direction side, final double right, final double up) {
        final BlockPos block = BlockPos.containing(at(side, right, up, -A_HAIR));
        final Vec3 bark = at(side, right, up, 0);
        final Anchor.Face on = AnchorFrames.faceAnchor(block, side, bark);
        final Vec3 gap = on.world().subtract(bark);
        return new Place(on, gap.x * side.getStepX() + gap.z * side.getStepZ());
    }
}
