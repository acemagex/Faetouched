package dev.acemagex.tendon.core;

import org.joml.Vector3d;

/**
 * How one limb carries the body, remembered from its last step: where its hip or shoulder and its end were while it stood.
 * {@link Slope} finds the body's height from it, so the body need not dive for each landing. In the animation's own pose, in
 * model blocks, heights over the model's floor, "behind" toward the creature's back. Internal.
 */
final class Stance {

    /** The hip or shoulder, over and behind the point the body leans about, and that point's height. */
    double over;
    double behind;
    double middle;
    /** How far ahead of that point the limb's end stood in the middle of the step, half the way it went, and how far to the side. */
    double ahead;
    double half;
    double aside;
    /** How much lower than its middle height the hip or shoulder came, and how far the limb's end is over the ground. */
    double dipped;
    double ankle;
    /** Whether there is anything to go by yet. */
    boolean known;

    private boolean whole;
    private int count;
    private double sumOver;
    private double sumBehind;
    private double sumMiddle;
    private double sumAhead;
    private double sumAside;
    private double first;
    private double last;
    private double lowest;

    /**
     * Takes in one moment. The step just ended is kept until the next one ends; only in the very first is it read as it goes.
     *
     * @param about the point the body leans about
     * @param joint the hip or shoulder
     * @param end   the limb's end (an ankle, a wrist), and {@code sole} what it stands on
     */
    void add(final boolean planted, final Vector3d about, final Vector3d joint, final Vector3d end, final Vector3d sole) {
        if (planted) {
            count++;
            sumOver += joint.y - about.y;
            sumBehind += joint.z - about.z;
            sumMiddle += about.y;
            sumAhead += about.z - end.z;
            sumAside += Math.abs(joint.x - end.x);
            last = about.z - end.z;
            if (count == 1) first = last;
            lowest = count == 1 ? joint.y : Math.min(lowest, joint.y);
            ankle = end.y - sole.y;
        }
        if (count == 0 || planted && whole) return;
        over = sumOver / count;
        behind = sumBehind / count;
        middle = sumMiddle / count;
        ahead = sumAhead / count;
        aside = sumAside / count;
        half = Math.abs(first - last) / 2;
        dipped = over + middle - lowest;
        known = true;
        if (planted) return;
        whole = true;
        count = 0;
        sumOver = 0;
        sumBehind = 0;
        sumMiddle = 0;
        sumAhead = 0;
        sumAside = 0;
    }
}
