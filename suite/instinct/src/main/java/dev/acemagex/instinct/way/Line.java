package dev.acemagex.instinct.way;

import java.util.ArrayList;
import java.util.List;

/** A straight way over the land, walked in thought: how far a body's whole box stays clear, up and down what it can step. */
public final class Line {
    private Line() {
    }

    /** The land under and round one body, asked by the middle of its box. */
    public interface Land {
        /**
         * The highest ground under the box from {@code down} below y to {@code up} above it; NaN where there is none.
         */
        double ground(double x, double y, double z, double up, double down);

        /** Whether the box stands there clear of blocks, water and lava. */
        boolean room(double x, double y, double z);
    }

    /**
     * What is steep: a rise or fall of {@code rise} blocks within {@code within} of the way. {@code ahead} is how many blocks
     * before a steep stretch a body must know of it, and once on one it is off it again when fewer than {@code level} blocks
     * of rise are left within that length.
     */
    public record Steep(double rise, double within, double level, double ahead) {
        public static final Steep NEVER = new Steep(1e9, 8, 0, 0);
    }

    /** How far it is clear, the height there, blocks to its first steep stretch (999 for none), and the rise or fall at its start. */
    public record Seen(double far, double y, double steep, double climb) {
    }

    /**
     * @param dx,dz the way, of length one
     * @param step  how high the body steps up, and at most how far down it goes in one step
     * @param pace  blocks between two looks
     */
    public static Seen look(final Land land, final double x, final double y, final double z, final double dx, final double dz, final double most, final double step, final double pace, final Steep steep) {
        double far = 0;
        double at = y;
        double first = 999;
        final List<double[]> been = new ArrayList<>();
        been.add(new double[] {0, y});
        while (far < most) {
            final double go = Math.min(pace, most - far);
            final double nx = x + dx * (far + go);
            final double nz = z + dz * (far + go);
            final double ground = land.ground(nx, at, nz, step, Math.max(1, step));
            if (Double.isNaN(ground) || !land.room(nx, ground, nz)) break;
            // lifted by the step it stands on before it goes over it
            if (ground > at + 0.01 && !land.room(nx - dx * go, ground, nz - dz * go)) break;
            at = ground;
            far += go;
            been.add(new double[] {far, at});
            if (first == 999) {
                double[] back = been.get(0);
                for (int i = been.size() - 1; i >= 0 && far - been.get(i)[0] <= steep.within() + 0.01; i--) back = been.get(i);
                if (Math.abs(at - back[1]) >= steep.rise()) first = back[0];
            }
        }
        double begins = y;
        for (final double[] b : been) if (b[0] <= steep.within() + 0.01) begins = b[1];
        return new Seen(far, at, first, Math.abs(begins - y));
    }
}
