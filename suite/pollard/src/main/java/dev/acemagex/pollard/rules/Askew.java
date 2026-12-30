package dev.acemagex.pollard.rules;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * How far beside its place a block of a leaning tree is seen: at its lower end and at its upper, straight in between. By it a
 * block is drawn, found under the crosshair and outlined, so the three agree.
 */
public record Askew(Vec3 low, Vec3 high) {

    public Vec3 at(final double up) {
        return low.lerp(high, up);
    }

    /** How far this high in the block is askew of its lower end. */
    public Vec3 slant(final double up) {
        return high.subtract(low).scale(up);
    }

    /** Where in the world, with the block as it stands here, a place is that is seen on it. What is straight stays straight. */
    public Vec3 stands(final Vec3 seen, final BlockPos at) {
        return seen.subtract(at(seen.y - at.getY()));
    }

    /** What moves the block as it stands, its lowest corner here, to where it is seen. */
    public Matrix4f about(final double x, final double y, final double z) {
        final Vec3 way = high.subtract(low);
        return new Matrix4f()
                .m10((float) way.x).m12((float) way.z)
                .m30((float) (low.x - way.x * y)).m32((float) (low.z - way.z * y));
    }
}
