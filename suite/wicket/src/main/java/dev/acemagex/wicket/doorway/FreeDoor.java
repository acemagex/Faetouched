package dev.acemagex.wicket.doorway;

/**
 * How a door looks from picture to picture that stands free in a world. It fades in where it stands, and at the end it shrinks to
 * a point. One that has begun to come always comes whole first: whoever runs on is two blocks away before it is half there.
 */
public final class FreeDoor {

    /** Seconds it takes to fade in, and to shrink. */
    static final double COMES = 1, SHRINKS = Feel.WHEEL_COMES;

    private double come, gone;

    /**
     * @param goes whether it was on its way out already when it was first seen: then it never shows
     * @param age  seconds since it came
     */
    public FreeDoor(final boolean goes, final double age) {
        come = Math.clamp(age / COMES, 0, 1);
        gone = goes ? 1 : 0;
    }

    /** All of it from now on: for somebody who looked through it at the step, or the hall would vanish before their eyes and come back. */
    public void whole() {
        come = 1;
    }

    /** One picture later. */
    public void step(final boolean goes, final double seconds) {
        final double dt = Math.clamp(seconds, 0, 0.1);
        if (come < 1) come = Math.min(1, come + dt / COMES);
        else if (goes) gone = Math.min(1, gone + dt / SHRINKS);
    }

    /** How much there is to be seen of it, 0 to 1. */
    public double there() {
        return Bloom.smooth(come);
    }

    /** About its middle, 1 for all of it. */
    public double size() {
        return 1 - Bloom.smooth(gone);
    }

    public boolean isGone() {
        return gone == 1;
    }
}
