package dev.acemagex.pollard.rules;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * A log pulled along the ground by one end. Its near end is a little behind whoever pulls it, and its far end comes after as a
 * trailer does, always as far off as the log is long. Never changed: each step of the way makes another.
 *
 * @param far    where its far end touches the ground
 * @param pull   the level way from there to its near end, one block long
 * @param length how long it is, in blocks
 */
public record Tow(Vec3 far, Vec3 pull, double length) {

    /** How far behind whoever pulls it its near end is. */
    public static final double BEHIND = 0.7;
    private static final double NO_WAY = 1e-3;

    /** Taken hold of where it lies, its far end here and its near end there. */
    public static Tow taken(final Vec3 far, final Vec3 near, final double length) {
        return new Tow(far, near.subtract(far).multiply(1, 0, 1).normalize(), length);
    }

    /** Whoever pulls it stands here now. The far end keeps its height: the ground there is the level's to tell ({@link #on}). */
    public Tow after(final Vec3 feet) {
        final Vec3 off = feet.subtract(far).multiply(1, 0, 1);
        // right above its far end it points the way it did
        final Vec3 way = off.length() < NO_WAY ? pull : off.normalize();
        final double rise = Mth.clamp(feet.y - far.y, -length, length);
        final double reach = Math.sqrt(length * length - rise * rise) + BEHIND;
        return new Tow(new Vec3(feet.x - way.x * reach, far.y, feet.z - way.z * reach), way, length);
    }

    /** With its far end on ground this high, or as near to it as the log is long. */
    public Tow on(final double ground, final Vec3 feet) {
        return new Tow(new Vec3(far.x, Mth.clamp(ground, feet.y - length, feet.y + length), far.z), pull, length);
    }

    /** Where its near end would lie, were it let go. */
    public Vec3 near() {
        return far.add(pull.scale(length));
    }
}
