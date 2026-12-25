package dev.acemagex.tendon.core;

import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The lie of the land under a creature that runs on four feet: the straight line that best fits the ground from where its
 * hands land to where its feet do, followed smoothly, and how the body is held to it. Two feet can be fitted by sinking for
 * the lower one; four cannot, since at a gallop hands and feet stand in turn and a body that sank for each would dive at every
 * landing. So the body leans with the line and keeps one height for it (the plan, knowledge/archive/proposals/ik-mod.md). Internal.
 */
final class Slope {

    private static final double LEVEL = 14;
    private static final double TILT = 12;
    private static final double DIP = 8;
    /** The most the body leans with the ground, and the most its front dips further for the hands, in radians. */
    private static final double MOST_TILT = 0.7;
    private static final double MOST_DIP = 0.3;
    private static final int POINTS = 9;
    /** How far past hips and shoulders the line is read, as a share of the thigh and the upper arm. */
    private static final double PAST = 0.8;
    /** The body's height is found for this much of a step, counted from its middle toward either end. */
    private static final double SPAN = 1.2;
    /** The body stays high enough that no joint which carries it must fold further than this, in radians. */
    private static final double TIGHT = Math.toRadians(130);

    private final Follow level = new Follow();
    private final Follow tilt = new Follow();
    private final Follow dip = new Follow();
    private double dips;
    private boolean found;
    private final Vector3d ahead = new Vector3d(0, 0, -1);
    private final Vector3d middle = new Vector3d();

    /** What the body asks of the ground line at one slope: how far it must come down for the feet and for the hands, and how far it may. */
    private record Asks(double feet, double hands, double most, double lever) {}

    /** Whether there was ground enough for a line at all: over a cliff's edge there is none. */
    boolean found() {
        return found;
    }

    /** The line's height under the middle of the body. */
    double level() {
        return level.value();
    }

    /** How far the body leans: its front up for more than 0, in radians. */
    double lean() {
        return tilt.value() - dip.value();
    }

    /** How much of that is the front coming down for the hands, beyond the slope itself. */
    double dip() {
        return dip.value();
    }

    /** The line's height at a place in the world. */
    double at(final double x, final double z) {
        return level.value() + Math.tan(tilt.value()) * ((x - middle.x) * ahead.x + (z - middle.z) * ahead.z);
    }

    /**
     * Reads the ground along the creature, and follows it.
     *
     * @param moved how far the creature came since the moment before: the line goes along with it, so a steady climb is
     *              followed without trailing
     */
    void follow(final Rig rig, final Pose pose, final Walker.Moment now, final Ground ground, final boolean fresh, final double dt, final double size, final Vector3d moved) {
        double hips = 0;
        double shoulders = 0;
        double thigh = 0;
        double arm = 0;
        for (final Rig.Leg l : rig.legs) {
            final Vector3d hip = pose.pivot(l.limb().upper(), new Vector3d());
            hips += hip.z / rig.legs.size();
            thigh = Math.max(thigh, hip.distance(pose.pivot(l.limb().lower(), new Vector3d())));
        }
        for (final Rig.Arm a : rig.arms) {
            final Vector3d shoulder = pose.pivot(a.limb().upper(), new Vector3d());
            shoulders += shoulder.z / rig.arms.size();
            arm = Math.max(arm, shoulder.distance(pose.pivot(a.limb().lower(), new Vector3d())));
        }
        final double from = shoulders - PAST * arm;
        final double to = hips + PAST * thigh;
        final double half = (hips + shoulders) / 2;
        final double[] along = new double[POINTS];
        final double[] heights = new double[POINTS];
        double sumAlong = 0;
        double sumHeights = 0;
        int got = 0;
        for (int i = 0; i < POINTS; i++) {
            final double z = from + (to - from) * i / (POINTS - 1);
            final Vector3d p = now.frame().transformPosition(new Vector3d(0, 0, z)).add(now.position());
            final double far = Math.abs(z) * size;
            final double top = ground.top(p.x, p.z, now.position().y + Walker.UP * size + far, now.position().y - Walker.DOWN * size - far);
            if (Double.isNaN(top)) continue;
            along[got] = z;
            heights[got] = top;
            sumAlong += z;
            sumHeights += top;
            got++;
        }
        double slope = 0;
        double high = now.position().y;
        // a cliff's edge or a wall leaves gaps; with less than half of it the line would be a guess
        found = got > POINTS / 2;
        if (found) {
            double both = 0;
            double square = 0;
            for (int i = 0; i < got; i++) {
                both += (along[i] - sumAlong / got) * (heights[i] - sumHeights / got);
                square += (along[i] - sumAlong / got) * (along[i] - sumAlong / got);
            }
            slope = square > 0 ? -both / square : 0;
            high = sumHeights / got - slope * (half - sumAlong / got);
        }
        final double angle = Math.clamp(Math.atan(slope / size), -MOST_TILT, MOST_TILT);
        now.frame().transformDirection(ahead.set(0, 0, -1)).normalize();
        now.frame().transformPosition(middle.set(0, 0, half)).add(now.position());
        if (fresh) {
            level.reset(high);
            tilt.reset(angle);
            dip.reset(0);
            return;
        }
        level.carry(Math.tan(tilt.value()) * (moved.x * ahead.x + moved.z * ahead.z));
        level.jump(high, dt, LEVEL);
        tilt.jump(angle, dt, TILT);
    }

    /**
     * How far below the line's own place the body runs, in model blocks: low enough for every limb to reach the line through its
     * step, and no lower than the one with the least room left to fold allows. What the hands still lack then, the front dips
     * for. All of it counted from the flat, where the animation is right as it is.
     */
    double height(final Rig rig, final Stance[] feet, final double[] footLengths, final Stance[] palms, final double[] palmLengths, final boolean fresh, final double dt) {
        final Asks flat = asks(rig, feet, footLengths, palms, palmLengths, 0);
        final Asks here = asks(rig, feet, footLengths, palms, palmLengths, tilt.value());
        final double most = here.most - Math.min(0, flat.most);
        final double forFeet = Math.max(0, here.feet - Math.max(0, flat.feet));
        final double forHands = Math.max(0, here.hands - Math.max(0, flat.hands));
        final double sinks = Math.min(Walker.soft(Math.max(forFeet, forHands), rig.file.crouch()), most);
        // it leans about its middle: the shoulders come down by the lever and the hips up by it, so it sinks by as much again
        dips = here.lever > 0.1 ? Math.min(Math.asin(Math.min(1, Math.max(0, forHands - sinks) / 2 / here.lever)), MOST_DIP) : 0;
        if (fresh) dip.reset(dips);
        else dip.jump(dips, dt, DIP);
        return sinks + Math.sin(dips) * here.lever;
    }

    private static Asks asks(final Rig rig, final Stance[] feet, final double[] footLengths, final Stance[] palms, final double[] palmLengths, final double turn) {
        double forFeet = Double.NEGATIVE_INFINITY;
        double forHands = Double.NEGATIVE_INFINITY;
        double most = Double.POSITIVE_INFINITY;
        double lever = 0;
        final double cos = Math.cos(turn);
        final double sin = Math.sin(turn);
        final double tan = sin / cos;
        for (int i = 0; i < feet.length + palms.length; i++) {
            final boolean hand = i >= feet.length;
            final Stance s = hand ? palms[i - feet.length] : feet[i];
            if (s == null || !s.known) continue;
            final TwoBone.Limb limb = hand ? rig.arms.get(i - feet.length).limb() : rig.legs.get(i).limb();
            final double all = hand ? palmLengths[i - feet.length] : footLengths[i];
            final double length = all * Walker.REACH;
            final double y = s.middle + s.over * cos - s.behind * sin - s.ankle;
            final double z = s.over * sin + s.behind * cos;
            // a foot's landing and its lift, but a hand's landing only: at its end a hand lifts a little sooner, and nothing shows
            for (int end = hand ? 1 : -1; end <= 1; end += 2) {
                final double at = s.ahead + end * SPAN * s.half;
                final double away = (z + at) * (z + at) + s.aside * s.aside;
                final double down = y - tan * at - Math.sqrt(Math.max(0.01 * length * length, length * length - away));
                if (hand) forHands = Math.max(forHands, down);
                else forFeet = Math.max(forFeet, down);
            }
            if (hand) lever = Math.max(lever, Math.abs(s.behind));
            final double away = (z + s.ahead) * (z + s.ahead) + s.aside * s.aside;
            final double least = all * Math.cos(Math.min(limb.fold(), TIGHT) / 2);
            most = Math.min(most, y - s.dipped - tan * s.ahead - Math.sqrt(Math.max(0, least * least - away)));
        }
        return new Asks(forFeet, forHands, most, lever);
    }

    /** The point the body leans about: between hips and shoulders. */
    static Vector3d about(final Rig rig, final Pose pose) {
        final Vector3d about = new Vector3d();
        for (final Rig.Leg l : rig.legs) about.add(pose.pivot(l.limb().upper(), new Vector3d()).div(2.0 * rig.legs.size()));
        for (final Rig.Arm a : rig.arms) about.add(pose.pivot(a.limb().upper(), new Vector3d()).div(2.0 * rig.arms.size()));
        about.x = 0;
        return about;
    }

    /**
     * Turns all that sinks with the body about {@link #about}, its front up for an angle over 0; {@code pose} must be placed, and is
     * placed again after. The legs hang as the slope alone has them: the dip is for the hands, and would throw the feet up behind.
     */
    static void lean(final Rig rig, final Pose pose, final double angle, final double dipped) {
        // on the flat there is nothing to turn
        if (angle == 0 && dipped <= 0) return;
        final Vector3d about = about(rig, pose);
        final Quaterniond by = about(angle);
        for (final int i : rig.lowered) {
            final Vector3d was = pose.pivot(i, new Vector3d());
            final Quaterniond turn = pose.turn(i, new Quaterniond());
            final Vector3d go = by.transform(new Vector3d(was).sub(about)).add(about).sub(was);
            pose.moveTo(i, go, turn.premul(by));
        }
        if (dipped <= 0) return;
        final Quaterniond upright = about(dipped);
        for (final Rig.Leg l : rig.legs) pose.turnTo(l.limb().upper(), new Quaterniond(upright).mul(pose.turn(l.limb().upper(), new Quaterniond())));
    }

    /** A turn about the creature's own sideways axis. Not JOML's {@code rotationX}: the 1.10.5 the game ships puts its numbers in the wrong places, and it mirrors the body. */
    private static Quaterniond about(final double angle) {
        return new Quaterniond(Math.sin(angle / 2), 0, 0, Math.cos(angle / 2));
    }
}
