package dev.acemagex.pollard.rules;

import java.util.OptionalDouble;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * A log pulled along the ground by one end. Its near end is a little behind whoever pulls it, and its far end comes after as a
 * trailer does. How far off that is never changes, however high it is: were it to swing in as it sinks, it would swing back into
 * the edge it hangs over and be lifted out again, for ever. Never changed: each tick of the way makes another.
 *
 * @param far    where the underside of its far end is
 * @param pull   the level way from there to its near end, one block long
 * @param length how long it is, in blocks
 */
public record Tow(Vec3 far, Vec3 pull, double length) {

    /** How far behind whoever pulls it its near end is. */
    public static final double BEHIND = 0.7;
    /** How far its far end rises in a tick at most, which is also the highest step it is pulled up; and how far it sinks. */
    public static final double RISES = 1.1;
    public static final double SINKS = 0.8;
    /** Ground so much lower than it and whoever pulls it is too low to sink to: it sticks out over that. */
    private static final double TOO_LOW = 3;
    private static final double NO_WAY = 1e-3;
    /** What it lies on is looked for from a little above it, or it would seem to be inside of that: to the game a ray begins a thousandth of its length on. */
    private static final double A_LITTLE = 0.1;

    /** What a level tells of the ground. */
    public interface Ground {
        /** How high the first ground is that lies no farther below this point than that; the point itself when it is inside of something. */
        OptionalDouble below(Vec3 from, double down);
    }

    /** Taken hold of where it lies, its far end here and its near end there. */
    public static Tow taken(final Vec3 far, final Vec3 near, final double length) {
        return new Tow(far, near.subtract(far).multiply(1, 0, 1).normalize(), length);
    }

    /** With whoever pulls it here, its far end as high as it was. */
    public Tow after(final Vec3 feet) {
        final Vec3 off = feet.subtract(far).multiply(1, 0, 1);
        // right above its far end it points the way it did
        final Vec3 way = off.length() < NO_WAY ? pull : off.normalize();
        final Vec3 end = feet.subtract(way.scale(length + BEHIND));
        return new Tow(end.with(Direction.Axis.Y, far.y), way, length);
    }

    /** A tick later, with whoever pulls it here: its far end lies on what is under it, and goes through what is in its way. */
    public Tow pulled(final Vec3 feet, final Ground ground) {
        final Tow next = after(feet);
        final double y = far.y;
        double to = next.under(RISES, feet, ground);
        // no step to go up here, but it may lie in a hollow too low for one
        if (Double.isNaN(to)) to = next.under(A_LITTLE, feet, ground);
        // in the middle of something it goes towards the height of whoever pulls it, until it comes out somewhere
        if (Double.isNaN(to)) to = feet.y;
        final double high = Mth.clamp(Mth.clamp(to, y - SINKS, y + RISES), feet.y - length, feet.y + length);
        return new Tow(next.far.with(Direction.Axis.Y, high), next.pull, length);
    }

    /** How high it would lie on what is under it, seen from so much above it; not a number when that is inside of something. */
    private double under(final double above, final Vec3 feet, final Ground ground) {
        final double low = Math.min(far.y, feet.y);
        final Vec3 from = far.add(0, above, 0);
        final OptionalDouble under = ground.below(from, from.y - low + TOO_LOW);
        if (under.isEmpty()) return low;
        return under.getAsDouble() < from.y ? under.getAsDouble() : Double.NaN;
    }

    /** Where its near end would lie, were it let go. */
    public Vec3 near() {
        return far.add(pull.scale(length));
    }
}
