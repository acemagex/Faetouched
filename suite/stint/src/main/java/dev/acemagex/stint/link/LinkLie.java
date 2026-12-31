package dev.acemagex.stint.link;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PropPose;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * How a sheet lies on its board (0.29.0): flat, its first row away from whoever stands on the {@code facing} side, or upright
 * against the block behind it, its front to {@code facing}. The board is {@link #THICK} deep and the sheet lies on it, its middle on the
 * board's. Places on it are {@link LinkPath}'s, in rings from its top left. Plain, tested without a game.
 */
public record LinkLie(BlockPos pos, Direction facing, boolean upright) {

    public static final double THICK = 2 / 16.0;
    /** How far above the board the path is lit, over the rings, and so where a look is taken to meet the sheet. */
    public static final double LIFT = 0.03;

    public LinkLie {
        pos = pos.immutable();
        if (facing.getAxis().isVertical()) throw new IllegalArgumentException("a board faces a side, not " + facing);
    }

    /** Away from the board, towards whoever looks at it. */
    public Direction front() {
        return upright ? facing : Direction.UP;
    }

    private Vec3 normal() {
        return Vec3.atLowerCornerOf(front().getNormal());
    }

    private Vec3 right() {
        return Vec3.atLowerCornerOf(facing.getCounterClockWise().getNormal());
    }

    private Vec3 down() {
        return upright ? new Vec3(0, -1, 0) : Vec3.atLowerCornerOf(facing.getNormal());
    }

    /** The middle of the board's face. */
    public Vec3 middle() {
        return Vec3.atCenterOf(pos).add(normal().scale(THICK - 0.5));
    }

    /** Where a look meets the plane of the lit path, however far beyond the sheet: x and y in rings of {@code ring} blocks; null when it doesn't. */
    public double[] meets(final Vec3 eye, final Vec3 look, final LinkPath path, final double ring) {
        final double towards = look.dot(normal());
        final Vec3 off = middle().add(normal().scale(LIFT)).subtract(eye);
        if (towards > -1e-3 || off.dot(normal()) > 0) return null;
        final Vec3 at = look.scale(off.dot(normal()) / towards).subtract(off);
        return new double[] {at.dot(right()) / ring + path.columns() / 2.0, at.dot(down()) / ring + path.rows() / 2.0};
    }

    /** A place on the sheet in the world, lifted off the board by so many blocks. */
    public Vec3 world(final double x, final double y, final double lift, final LinkPath path, final double ring) {
        return middle().add(right().scale((x - path.columns() / 2.0) * ring)).add(down().scale((y - path.rows() / 2.0) * ring)).add(normal().scale(lift));
    }

    /** The face the board stands on, at its middle: of the block below it, or behind it. */
    public Anchor.Face anchor() {
        return new Anchor.Face(pos.relative(front().getOpposite()), front(), 0.5F, 0.5F);
    }

    /** The sheet in that face's frame: a model that lies in x (right) and z (down), a unit to a ring. */
    public PropPose pose(final LinkPath path, final double ring) {
        final float turn = upright ? 0 : switch (facing) {
            case EAST -> 90;
            case NORTH -> 180;
            case WEST -> -90;
            default -> 0;
        };
        return new PropPose(new Vec3(0, THICK, 0), new Vector3f(0, turn, 0), (float) ring, new Vec3(path.columns() / 2.0, 0, path.rows() / 2.0));
    }
}
