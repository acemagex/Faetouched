package dev.acemagex.tendon.core;

/**
 * A value that follows a target smoothly and never overshoots it (a critically damped spring), worked out exactly for the
 * time passed, so 20 and 240 steps a second arrive at the same place. Internal.
 */
public final class Follow {

    private double value;
    private double speed;
    private double target;

    /** Stands still at {@code at}. */
    public void reset(final double at) {
        value = at;
        speed = 0;
        target = at;
    }

    /** Moves on by {@code dt} seconds toward a target that has been at {@code to} for all of them. */
    public double jump(final double to, final double dt, final double stiffness) {
        target = to;
        return ramp(to, dt, stiffness);
    }

    /** Moves on by {@code dt} seconds while the target slides evenly from where it was to {@code to}. */
    public double ramp(final double to, final double dt, final double stiffness) {
        if (dt <= 0) return value;
        final double slope = (to - target) / dt;
        final double lag = 2 * slope / stiffness;
        final double a = value - (target - lag);
        final double b = speed - slope + stiffness * a;
        final double fade = Math.exp(-stiffness * dt);
        value = to - lag + (a + b * dt) * fade;
        speed = slope + (b - stiffness * (a + b * dt)) * fade;
        target = to;
        return value;
    }

    /** Moves the value and its target together, as when what they are measured from moves. */
    public void carry(final double by) {
        value += by;
        target += by;
    }

    /** Keeps the value within {@code reach} of {@code middle}; a value stopped there loses the speed that carried it out. */
    public double hold(final double middle, final double reach) {
        if (value > middle + reach) {
            value = middle + reach;
            speed = Math.min(speed, 0);
        } else if (value < middle - reach) {
            value = middle - reach;
            speed = Math.max(speed, 0);
        }
        return value;
    }

    public double value() {
        return value;
    }
}
