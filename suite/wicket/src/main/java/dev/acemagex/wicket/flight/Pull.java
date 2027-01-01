package dev.acemagex.wicket.flight;

import dev.acemagex.wicket.flight.Way.Eye;

/**
 * The way of an eye that is pulled to a place by force. It gathers speed until it is there, is turned to where it goes while it is
 * still slow, and comes in straight from the front, wherever it began.
 */
public final class Pull {

    /** The shortest and the longest, in seconds, and what is far: a distance in blocks or a turn in degrees that takes the longest. */
    private static final double SHORT = 0.25, LONG = 0.4, FAR = 20, TURN = 180;
    /** By this part of its time the eye looks where it goes. */
    private static final double TURNED = 0.6;

    private final Eye from, to;
    private final double seconds, blocks;

    public Pull(final Eye from, final Eye to) {
        // 180 and -180 are the same look: the way there is the short one
        this.from = from;
        this.to = new Eye(to.x(), to.y(), to.z(), to.yaw() + 360 * Math.rint((from.yaw() - to.yaw()) / 360), to.pitch());
        blocks = Math.sqrt(square(to.x() - from.x()) + square(to.y() - from.y()) + square(to.z() - from.z()));
        seconds = SHORT + (LONG - SHORT) * Math.min(1, Math.max(blocks / FAR, Math.abs(this.to.yaw() - from.yaw()) / TURN));
    }

    private static double square(final double x) {
        return x * x;
    }

    public double seconds() {
        return seconds;
    }

    /** From its beginning to its end, as the bird flies. */
    public double blocks() {
        return blocks;
    }

    public Eye at(final double second) {
        final double u = Math.clamp(second / seconds, 0, 1), look = Way.smooth(u / TURNED), r = Math.toRadians(to.yaw());
        return new Eye(along(u, from.x(), to.x(), -Math.sin(r)), along(u, from.y(), to.y(), 0), along(u, from.z(), to.z(), Math.cos(r)),
                from.yaw() + (to.yaw() - from.yaw()) * look, from.pitch() + (to.pitch() - from.pitch()) * look);
    }

    /** From rest to a speed of twice the way in its time, straight ahead. For somebody who stands right before the end that is an even push. */
    private double along(final double u, final double a, final double b, final double ahead) {
        return a + (b - a) * u * u * (3 - 2 * u) + 2 * blocks * ahead * u * u * (u - 1);
    }
}
