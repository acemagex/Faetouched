package dev.acemagex.pollard.client;

import dev.acemagex.pollard.rules.Timber;
import dev.acemagex.pollard.rules.Tow;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * How a log is drawn: on the ground, on a shoulder, or pulled by one end.
 *
 * @param butt   the middle of its butt, in the level
 * @param points the way from there to its top, one block long
 */
record Lie(Vec3 butt, Vec3 points) {

    private static final double PIXELS = 16;
    /** From the middle of whoever carries it to its bark. */
    private static final double NECK = 0.2;
    /** How far the front end of one's own log is ahead of one's eyes: a longer end would hide what lies ahead. */
    private static final double IN_SIGHT = 0.3;
    /** How high the end that is pulled is held: its middle, or a thick log's underside. */
    private static final double HANDS = 0.8;
    private static final double OFF_THE_GROUND = 0.2;

    /** Lying on the ground, where a log stands in the level. */
    static Lie ground(final Vec3 at, final Timber log) {
        return new Lie(at.add(0, log.rests(), 0), Vec3.atLowerCornerOf(log.toward().getNormal()));
    }

    /**
     * On the right shoulder of whoever stands here and faces this way, its top ahead.
     *
     * @param high how high the shoulder is
     * @param own  whether it is seen with the eyes of whoever carries it
     */
    static Lie shoulder(final Vec3 feet, final double high, final float yaw, final Timber log, final boolean own) {
        final Vec3 ahead = Vec3.directionFromRotation(0, yaw);
        final Vec3 right = Vec3.directionFromRotation(0, yaw + 90);
        final double thick = thick(log);
        final double front = own ? IN_SIGHT : log.length() / 2.0;
        return new Lie(feet.add(0, high + thick, 0).add(right.scale(NECK + thick)).add(ahead.scale(front - log.length())), ahead);
    }

    /** One end in the hands of whoever stands here, the other towards its place on the ground: it is never drawn longer than it is. */
    static Lie pulled(final Vec3 feet, final Vec3 far, final Timber log, final boolean byButt) {
        final Vec3 off = feet.subtract(far).multiply(1, 0, 1);
        final Vec3 pull = off.lengthSqr() < 1e-6 ? Vec3.atLowerCornerOf(log.toward().getNormal()).scale(byButt ? -1 : 1) : off.normalize();
        final int top = log.length() - 1;
        final Vec3 near = feet.subtract(pull.scale(Tow.BEHIND)).add(0, Math.max(HANDS, log.radius(byButt ? 0 : top) / PIXELS + OFF_THE_GROUND), 0);
        final Vec3 way = near.subtract(far.add(0, log.radius(byButt ? top : 0) / PIXELS, 0));
        final Vec3 up = way.lengthSqr() < 1e-6 ? pull : way.normalize();
        return byButt ? new Lie(near, up.reverse()) : new Lie(near.subtract(up.scale(log.length())), up);
    }

    private static double thick(final Timber log) {
        int most = 0;
        for (int up = 0; up < log.length(); up++) most = Math.max(most, log.radius(up));
        return most / PIXELS;
    }

    /** Part of the way from this to another, 0 to 1. */
    Lie to(final Lie next, final double share) {
        final Vec3 way = points.lerp(next.points, share);
        // two that point against each other have no way between them
        return new Lie(butt.lerp(next.butt, share), way.lengthSqr() < 1e-6 ? next.points : way.normalize());
    }

    /** How far a log that would lie this way is turned about the upright, in radians. */
    float turned(final Direction from) {
        return (float) (Math.atan2(points.x, points.z) - Math.atan2(from.getStepX(), from.getStepZ()));
    }

    /** How steeply it rises towards its top, in degrees. */
    float rise() {
        return (float) Math.toDegrees(Math.asin(Mth.clamp(points.y, -1, 1)));
    }
}
