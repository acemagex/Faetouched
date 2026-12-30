package dev.acemagex.stint.pattern;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * How the log is turned in front of the author: quarter turns, eased from one to the next
 * (knowledge/archive/suite-api-sketches/stint/api-sketch-patterns.md, section 4.6). Pure; the caller gives the time.
 */
public final class ViewTurn {

    /** How long a quarter turn takes, in seconds: the third trial's. */
    public static final double EASE = 0.3;
    /** Below this cosine of pitch the log is tipped a quarter, where yaw and roll turn about one line (under 0.006 degrees off it). */
    private static final double POLE = 1e-4;

    private final Quaternionf from = new Quaternionf();
    private final Quaternionf to = new Quaternionf();
    private double started = Double.NEGATIVE_INFINITY;

    /** A quarter turn (more, or negative ones) about a direction of the world, counter-clockwise seen from its tip. */
    public void turn(final Direction about, final int quarters, final double now) {
        from.set(at(now));
        to.premul(new Quaternionf().rotationAxis((float) (quarters * Math.PI / 2), about.getStepX(), about.getStepY(), about.getStepZ())).normalize();
        snap(to);
        started = now;
    }

    public boolean turning(final double now) {
        return now - started < EASE;
    }

    /** The turn now, eased in and out. */
    public Quaternionf at(final double now) {
        if (!turning(now)) return new Quaternionf(to);
        final double t = Math.max(0, (now - started) / EASE);
        return from.slerp(to, (float) (t * t * (3 - 2 * t)), new Quaternionf());
    }

    /** Where the log comes to rest. */
    public Quaternionf rest() {
        return new Quaternionf(to);
    }

    /** The direction of the log's own frame that points a way of the world, once at rest. */
    public Direction inLog(final Direction world) {
        final Vector3f v = new Quaternionf(to).conjugate().transform(new Vector3f(world.getStepX(), world.getStepY(), world.getStepZ()));
        return Direction.getNearest(v.x, v.y, v.z);
    }

    /** The world's direction nearest to a way. */
    public static Direction nearest(final Vec3 way) {
        return Direction.getNearest(way.x, way.y, way.z);
    }

    /** A rest is one of 24 turns: its matrix rounded to whole numbers, so no rounding gathers over many turns. */
    private static void snap(final Quaternionf q) {
        final Matrix3f m = q.get(new Matrix3f());
        q.setFromNormalized(new Matrix3f(Math.round(m.m00), Math.round(m.m01), Math.round(m.m02), Math.round(m.m10), Math.round(m.m11), Math.round(m.m12),
                Math.round(m.m20), Math.round(m.m21), Math.round(m.m22)));
    }

    /**
     * The turn as Heddle's pose takes it: degrees of pitch (x), yaw (y) and roll (z), applied yaw, then pitch, then roll.
     * JOML's own conversion gives wrong angles for a log tipped a quarter, where roll is taken as 0 and yaw is read from
     * the matrix's first column.
     */
    public static Vector3f angles(final Quaternionf turn) {
        // JOML names an element by column, then row: m21 is row 1 of column 2, which is -sin(pitch)
        final Matrix3f m = turn.get(new Matrix3f());
        final double cos = Math.hypot(m.m20, m.m22);
        // from both, not asin(sin): near a quarter the sine hardly changes, and a float of it is a fifth of a degree off
        final double pitch = Math.atan2(-m.m21, cos);
        final double yaw;
        final double roll;
        if (cos < POLE) {
            yaw = Math.atan2(-m.m02, m.m00);
            roll = 0;
        } else {
            yaw = Math.atan2(m.m20, m.m22);
            roll = Math.atan2(m.m01, m.m11);
        }
        return new Vector3f((float) Math.toDegrees(pitch), (float) Math.toDegrees(yaw), (float) Math.toDegrees(roll));
    }
}
