package dev.acemagex.instinct.way;

/**
 * The look of a player who is held. While the hold lasts it is turned to whoever holds them, and their mouse turns nothing. When it
 * ends, however it ends, their own look is given back, and what they turn meanwhile adds to it. Both ways it starts and stops
 * softly, in {@link #SETTLES} ticks, whatever the rate of the frames. Angles are in degrees, as the game has them.
 */
public final class View {
    /** Ticks in which nearly all of a turn is done. */
    public static final double SETTLES = 7;
    /** How hard it is pulled: a spring that never swings past. */
    private static final double PULL = 6 / SETTLES;
    /** Degrees beneath which the rest of a turn is done at once. */
    private static final double DONE = 0.05;
    /** Blocks beside straight above or below them within which a holder says nothing of which way to turn. */
    private static final double ABOVE = 0.3;

    /** What is left of one turn, and how fast it goes. */
    private static final class Rest {
        double left;
        double speed;

        /** Lets time go by, and gives how far it turned. */
        double go(final double ticks) {
            final double before = left;
            final double fades = Math.exp(-PULL * ticks);
            final double on = speed + PULL * left;
            left = (left + on * ticks) * fades;
            speed = (speed - PULL * on * ticks) * fades;
            if (Math.abs(left) < DONE && Math.abs(speed) < DONE) stop();
            return before - left;
        }

        void stop() {
            left = 0;
            speed = 0;
        }
    }

    private final Rest turn = new Rest();
    private final Rest tilt = new Rest();
    private boolean held;
    private double yaw;
    private double pitch;
    private double ownYaw;
    private double ownPitch;

    /** The look for this frame. */
    public float yaw() {
        return (float) yaw;
    }

    public float pitch() {
        return (float) pitch;
    }

    /** Whether there is something left to give back. */
    public boolean busy() {
        return held || turn.left != 0 || tilt.left != 0;
    }

    /**
     * A frame in which they are held.
     *
     * @param ticks since the last frame
     * @param nowYaw the look they have
     * @param dx from their eyes to those of whoever holds them, in blocks
     */
    public void hold(final double ticks, final double nowYaw, final double nowPitch, final double dx, final double dy, final double dz) {
        if (!held) {
            held = true;
            ownYaw = nowYaw + turn.left; // what a hold just before has not given back yet is theirs too
            ownPitch = nowPitch + tilt.left;
            yaw = nowYaw;
            pitch = nowPitch;
            turn.stop();
            tilt.stop();
        }
        final double flat = Math.sqrt(dx * dx + dz * dz);
        turn.left = flat < ABOVE ? 0 : wrap(Math.toDegrees(Math.atan2(-dx, dz)) - yaw);
        tilt.left = flat < ABOVE && Math.abs(dy) < ABOVE ? 0 : Math.toDegrees(-Math.atan2(dy, flat)) - pitch;
        yaw += turn.go(ticks);
        pitch = clamp(pitch + tilt.go(ticks));
    }

    /** A frame in which nobody holds them. */
    public void giveBack(final double ticks, final double nowYaw, final double nowPitch) {
        if (held) {
            held = false;
            turn.stop();
            tilt.stop();
            turn.left = wrap(ownYaw - yaw);
            tilt.left = ownPitch - pitch;
        }
        yaw = nowYaw + turn.go(ticks);
        pitch = clamp(nowPitch + tilt.go(ticks));
    }

    /** Whoever looks now is somebody else: nothing is theirs to be given back. */
    public void forget() {
        held = false;
        turn.stop();
        tilt.stop();
    }

    private static double clamp(final double pitch) {
        return Math.max(-90, Math.min(90, pitch));
    }

    /** The shorter way round, from -180 to 180. */
    private static double wrap(final double degrees) {
        return degrees - 360 * Math.rint(degrees / 360);
    }
}
