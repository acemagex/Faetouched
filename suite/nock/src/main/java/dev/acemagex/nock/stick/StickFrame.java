package dev.acemagex.nock.stick;

import dev.acemagex.nock.rules.BowShape;
import dev.acemagex.nock.rules.BowShape.Spot;
import dev.acemagex.nock.rules.Limbs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Where a bow lies on a stick. The bow's own frame has its grip at the origin, x along the limbs, y up, and -z to the stick's
 * front; both sides place it in the world by this.
 */
public final class StickFrame {

    /** The grip's height over the stick's foot. */
    public static final double TOP = 25 / 16.0;
    /** The bow and its string lie this far before the post's middle. */
    public static final double BEFORE = 1.5 / 16.0;

    /** Where a part's middle is, how long it is, and its slope (degrees, up towards +x). */
    public record Place(double x, double y, double length, float slope) { }

    private StickFrame() {
    }

    /** The turn about the upright that brings the bow's frame to a stick facing this way, in degrees. */
    public static float yaw(final Direction facing) {
        return 180 - facing.toYRot();
    }

    /** A point of the bow's frame as an offset from the middle of the stick's foot. */
    public static Vec3 offset(final Direction facing, final double x, final double y, final double z) {
        final double a = Math.toRadians(yaw(facing));
        final double depth = z - BEFORE;
        return new Vec3(x * Math.cos(a) + depth * Math.sin(a), TOP + y, -x * Math.sin(a) + depth * Math.cos(a));
    }

    public static Vec3 world(final BlockPos foot, final Direction facing, final double x, final double y, final double z) {
        return Vec3.atBottomCenterOf(foot).add(offset(facing, x, y, z));
    }

    public static Place part(final Limbs limbs, final int part, final double draw) {
        final int side = part < Limbs.A_LIMB ? -1 : 1;
        final Spot[] s = BowShape.limb(limbs, side, draw);
        final int root = part % Limbs.A_LIMB * BowShape.PIECES;
        final Spot a = s[root];
        final Spot b = s[root + BowShape.PIECES];
        final double dx = (b.x() - a.x()) * side;
        final double dy = (b.y() - a.y()) * side;
        return new Place((a.x() + b.x()) / 2, (a.y() + b.y()) / 2, Math.hypot(dx, dy), (float) Math.toDegrees(Math.atan2(dy, dx)));
    }
}
