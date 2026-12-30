package net.faetouched.fixes.fix.flight;

/**
 * How the air holds one who glides too fast. Near the limit they gain less and less speed, and what is over it goes little by
 * little, so that nothing ever stops them short: a dive still carries them on for a moment after they have pulled up.
 *
 * <p>The limit lies on an ellipse: what a flight has ahead and what it has upright are weighed apart. So no slant is faster ahead
 * than level flight, which is what keeps the making of new land in check. All speeds are blocks a tick.
 *
 * @param level  the most ahead
 * @param dive   the most downward
 * @param climb  the most upward
 * @param begins the share of the limit from which the air begins to hold
 * @param loses  the share of what is too much that goes in a tick
 */
public record AirBrake(double level, double dive, double climb, double begins, double loses) {

    /** How much of the limit a movement takes: 1 is exactly at it. */
    public double share(double ahead, double up) {
        return Math.hypot(ahead / level, up / (up < 0 ? dive : climb));
    }

    /**
     * How fast they may go on in the direction they go.
     *
     * @param last their speed in the tick before, as this method gave it
     * @return never more than they have
     */
    public double hold(double last, double ahead, double up) {
        final double now = Math.hypot(ahead, up);
        final double share = share(ahead, up);
        if (share <= begins) return now;
        final double most = now / share;
        double speed = now;
        if (now > last) {
            final double room = Math.clamp((most - last) / (most * (1 - begins)), 0.0, 1.0);
            speed = last + (now - last) * room;
        }
        if (speed <= most) return speed;
        // who was slower a moment ago has been pushed over the limit; who was not brings the speed along
        return last < most ? most : most + (speed - most) * (1 - loses);
    }

    /** The same air for a body whose every speed is this share of the usual. */
    public AirBrake at(double share) {
        return share == 1 ? this : new AirBrake(level * share, dive * share, climb * share, begins, loses);
    }
}
