package dev.acemagex.tendon.core;

import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Puts the end of a two-bone limb on a point: the law of cosines, so exact and in one go. The limb bends in the plane its
 * animation gave it (the upper bone's own side-to-side axis), always to the side the creature's file names, so a straight leg
 * and a target passing through straight are no special case. A point out of reach is pointed at; no bone is ever stretched.
 * An end bone (a foot) keeps the turn the animation gave it in the model. Internal.
 */
public final class TwoBone {

    /** The most a limb may straighten, as a share of its length: dead straight, the knee has no side to bend to. */
    static final double STRAIGHTEST = 0.999;
    /** The most a joint may fold, in radians. */
    static final double TIGHTEST = Math.toRadians(150);

    /** A limb of a pose. {@code end} is -1 when the limb has no end bone. {@code tip} is the point that is placed, in pixels; {@code fold} the most the joint may bend, in radians; {@code own} whether it bends in the plane its animation has it in. */
    public record Limb(int upper, int lower, int end, Vector3d tip, boolean forward, double fold, boolean own) {
        /** A limb that folds as far as a leg may. */
        public Limb(final int upper, final int lower, final int end, final Vector3d tip, final boolean forward) {
            this(upper, lower, end, tip, forward, TIGHTEST, false);
        }
    }

    private TwoBone() {}

    /** The joint that carries the limb's tip. */
    static int last(final Limb limb) {
        return limb.end >= 0 ? limb.end : limb.lower;
    }

    /** Where the limb's own end is: its end bone's pivot, or the tip itself when it has none. */
    static Vector3d wrist(final Pose pose, final Limb limb, final Vector3d to) {
        return limb.end >= 0 ? pose.pivot(limb.end, to) : pose.point(limb.lower, limb.tip, to);
    }

    /**
     * Turns the limb so its {@link #wrist} is at {@code target}; {@code pose} must be placed, and is placed again after.
     * Returns how far short of the target it stays (0 when reached).
     */
    public static double solve(final Pose pose, final Limb limb, final Vector3d target, final Quaterniond endTurn) {
        final Vector3d a = pose.pivot(limb.upper, new Vector3d());
        final Vector3d b = pose.pivot(limb.lower, new Vector3d());
        final Vector3d c = wrist(pose, limb, new Vector3d());
        final double upper = a.distance(b);
        final double lower = b.distance(c);
        final Vector3d k = new Vector3d(target).sub(a);
        final double asked = k.length();
        if (upper < 1e-6 || lower < 1e-6 || asked < 1e-6) return 0;
        k.div(asked);
        // as far as it may fold, or as its animation has it folded already
        final double most = (upper + lower) * STRAIGHTEST;
        final double least = Math.min(Math.min(a.distance(c), most), Math.sqrt(upper * upper + lower * lower + 2 * upper * lower * Math.cos(limb.fold)));
        final double r = Math.clamp(asked, least, most);

        final Quaterniond upperTurn = pose.turn(limb.upper, new Quaterniond());
        final Quaterniond lowerTurn = pose.turn(limb.lower, new Quaterniond());
        // the hinge: the upper bone's own X axis, made square to the line from hip to target
        final Vector3d hinge = upperTurn.transform(new Vector3d(1, 0, 0));
        if (limb.own) own(hinge, new Vector3d(b).sub(a), new Vector3d(c).sub(b));
        final Vector3d side = square(hinge, k);
        if (side == null) return 0;
        // with the hinge to +X and the limb hanging down, hinge x line points to -Z, the creature's front
        final Vector3d out = new Vector3d(side).cross(k);
        if (!limb.forward) out.negate();

        final double cos = Math.clamp((upper * upper + r * r - lower * lower) / (2 * upper * r), -1, 1);
        final double sin = Math.sqrt(1 - cos * cos);
        final Vector3d knee = new Vector3d(k).mul(cos * upper).fma(sin * upper, out).add(a);
        final Vector3d end = new Vector3d(k).mul(r).add(a);

        final Quaterniond first = between(new Vector3d(b).sub(a), hinge, new Vector3d(knee).sub(a), side);
        if (first == null) return 0;
        final Vector3d shank = first.transform(new Vector3d(c).sub(b));
        final Quaterniond second = between(shank, side, new Vector3d(end).sub(knee), side);
        if (second == null) return 0;

        pose.turnTo(limb.upper, new Quaterniond(first).mul(upperTurn));
        pose.turnTo(limb.lower, new Quaterniond(second).mul(first).mul(lowerTurn));
        if (limb.end >= 0) pose.turnTo(limb.end, endTurn);
        return asked > r ? asked - r : 0;
    }

    /**
     * Turns the hinge to the one the limb is bent about as it stands, as far as it is bent at all: a straight limb has no such
     * plane. An arm hangs a little out of the plane of its bones, and the upper bone's own axis would move its elbow at once.
     */
    private static void own(final Vector3d hinge, final Vector3d first, final Vector3d second) {
        final Vector3d across = new Vector3d(first).cross(second).div(first.length() * second.length());
        final double bent = across.length();
        if (bent < 0.03) return;
        across.div(bent);
        if (across.dot(hinge) < 0) across.negate();
        final double s = Math.clamp((bent - 0.03) / 0.07, 0, 1);
        hinge.lerp(across, s * s * (3 - 2 * s)).normalize();
    }

    /** {@code v} less its part along {@code unit}, one long; null when nothing is left. */
    private static Vector3d square(final Vector3d v, final Vector3d unit) {
        final Vector3d s = new Vector3d(v).fma(-v.dot(unit), unit);
        return s.lengthSquared() < 1e-12 ? null : s.normalize();
    }

    /** The turn that takes one direction and the hinge beside it to another direction and its hinge. */
    private static Quaterniond between(final Vector3d from, final Vector3d fromHinge, final Vector3d to, final Vector3d toHinge) {
        // each as three axes: along the bone, its hinge, and square to both; the turn takes the one three to the other
        final Vector3d a = new Vector3d(from).normalize();
        final Vector3d b = square(fromHinge, a);
        final Vector3d c = new Vector3d(to).normalize();
        final Vector3d d = square(toHinge, c);
        if (b == null || d == null) return null;
        final Vector3d e = new Vector3d(a).cross(b);
        final Vector3d f = new Vector3d(c).cross(d);
        return Pose.rotation(
            c.x * a.x + d.x * b.x + f.x * e.x, c.x * a.y + d.x * b.y + f.x * e.y, c.x * a.z + d.x * b.z + f.x * e.z,
            c.y * a.x + d.y * b.x + f.y * e.x, c.y * a.y + d.y * b.y + f.y * e.y, c.y * a.z + d.y * b.z + f.y * e.z,
            c.z * a.x + d.z * b.x + f.z * e.x, c.z * a.y + d.z * b.y + f.z * e.y, c.z * a.z + d.z * b.z + f.z * e.z,
            new Quaterniond());
    }
}
