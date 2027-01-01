package dev.acemagex.stint.client;

import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * A closer look at a piece of work: the world drawn larger, eased in and out, and the mouse slowed by as much (the third trial's zoom; the
 * pattern editor's until 0.31.0). Each user keeps one of its own and hands it these events. Client thread only.
 */
public final class Closer {

    private static final double[] STEPS = {2, 4, 8};

    private boolean on;
    private double strength = 4;
    private double now = 1;
    private long lastFrame;

    public boolean on() {
        return on;
    }

    public void toggle() {
        on = !on;
    }

    public void off() {
        on = false;
    }

    /** The strength now, or 0 with the closer look off. */
    public double strength() {
        return on ? strength : 0;
    }

    /** How many times larger the world looks this moment, 1 with no closer look. */
    public double magnified() {
        return now;
    }

    /** One step stronger or weaker. */
    public void step(final int by) {
        int i = 0;
        while (i < STEPS.length - 1 && STEPS[i] < strength) i++;
        strength = STEPS[Math.max(0, Math.min(STEPS.length - 1, i + by))];
    }

    /** Each frame, before the field of view is asked for. */
    public void frame(final boolean allowed) {
        final long at = System.nanoTime();
        final double dt = lastFrame == 0 ? 0 : Math.min(0.1, (at - lastFrame) / 1e9);
        lastFrame = at;
        final double target = on && allowed ? strength : 1;
        // eased in log space, a time constant of 0.08 s, so every strength takes the same time to reach
        now = Math.exp(Math.log(now) + (Math.log(target) - Math.log(now)) * (1 - Math.exp(-dt / 0.08)));
        if (Math.abs(now - target) < 0.001) now = target;
    }

    public void fov(final ViewportEvent.ComputeFov e) {
        if (now <= 1.0001 || !e.usedConfiguredFov()) return;
        e.setFOV(Math.toDegrees(2 * Math.atan(Math.tan(Math.toRadians(e.getFOV()) / 2) / now)));
    }

    /** The mouse turns slower by the same factor, so a hand's move carries the crosshair as far on the screen. */
    public void turn(final CalculatePlayerTurnEvent e) {
        if (now <= 1.0001) return;
        // the game turns by (s * 0.6 + 0.2)^3 * 8 for each unit of mouse movement
        final double base = e.getMouseSensitivity() * 0.6 + 0.2;
        e.setMouseSensitivity((Math.cbrt(1 / now) * base - 0.2) / 0.6);
    }
}
