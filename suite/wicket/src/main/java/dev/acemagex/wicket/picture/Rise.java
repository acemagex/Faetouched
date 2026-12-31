package dev.acemagex.wicket.picture;

/**
 * How far the castle seems to be, out of how far it says it is. What it says comes in jumps, stands still for long and may go
 * back; what is seen always goes forward, without a jolt, and creeps on a little while nothing new is heard.
 */
public final class Rise {

    /** About how long a jump takes to be caught up with, in seconds. */
    static final double EASE = 0.6;
    /** How far it may run ahead of what is known, and how long it takes for most of that, in seconds. Never all the way: 1 means that the castle stands. */
    static final double AHEAD = 0.10, PATIENCE = 14;
    /** The longest step that is taken at once: after a hitch the picture goes on from where it stood. */
    static final double LONGEST = 0.1;

    /** So near that nobody sees the rest of the way. */
    private static final double NEAR = 0.002;

    private double told, aim, shown, speed, still;

    /** One picture later. {@code progress} is what the castle says, {@code seconds} the time since the last picture. */
    public double step(final double progress, final double seconds) {
        final double dt = Math.clamp(seconds, 0, LONGEST);
        if (progress > told) {
            told = Math.min(progress, 1);
            still = 0;
        } else {
            still += dt;
        }
        aim = Math.max(aim, told >= 1 ? 1 : told + Math.min(AHEAD, (1 - told) / 3) * (1 - Math.exp(-still / PATIENCE)));
        // a damped spring, which is exact for any step
        final double w = 2 / EASE, x = w * dt, e = Math.exp(-x), away = shown - aim, pull = (speed + w * away) * dt;
        final double next = aim + (away + pull) * e;
        speed = Math.max(0, (speed - w * pull) * e);
        if (next >= aim || aim - next < NEAR) {
            shown = aim;
            speed = 0;
        } else {
            shown = Math.max(shown, next);
        }
        return shown;
    }

    public double shown() {
        return shown;
    }
}
