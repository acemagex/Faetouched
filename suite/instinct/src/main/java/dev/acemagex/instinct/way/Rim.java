package dev.acemagex.instinct.way;

import java.util.random.RandomGenerator;

/**
 * Where the edge of an area shows itself: places on its sphere near an eye, picked by chance, thick beside it and thinner the farther
 * off, to none. Only where the sphere is the edge: beneath its floor nothing ends there.
 */
public final class Rim {
    /** Blocks from the eye beyond which there are none. */
    public static final double FAR = 24;
    /** New places a tick on each block of the sphere right beside the eye. With what stays there for two seconds and more, one on three blocks: with one on eight a player saw no edge. */
    private static final double NEW = 0.008;
    /** Blocks further in, where the area must be for the sphere to be its edge. */
    private static final double IN = 0.25;

    public interface Places {
        void at(double x, double y, double z);
    }

    private Rim() {
    }

    /**
     * The places of one tick. It looks at no more of the sphere than lies within {@link #FAR} blocks of the eye, so a large area costs
     * no more than a small one, and an eye that is far from the edge costs one distance.
     *
     * @param share how many of them, 1 for all
     */
    public static void pick(final Area area, final double ex, final double ey, final double ez, final double share, final RandomGenerator random, final Places to) {
        final double r = area.radius();
        final double off = Math.sqrt((ex - area.x()) * (ex - area.x()) + (ey - area.y()) * (ey - area.y()) + (ez - area.z()) * (ez - area.z()));
        if (Math.abs(off - r) >= FAR) return;
        // the cap of the sphere about the point nearest to the eye; the middle itself has no such point, and sees all of it alike
        final boolean middle = off < 1e-6;
        final double ax = middle ? 0 : (ex - area.x()) / off;
        final double ay = middle ? 1 : (ey - area.y()) / off;
        final double az = middle ? 0 : (ez - area.z()) / off;
        final double least = middle ? -1 : Math.max(-1, (r * r + off * off - FAR * FAR) / (2 * r * off));
        // two arrows across that direction
        final double flat = Math.hypot(ax, az);
        final double px = flat < 1e-6 ? 1 : az / flat;
        final double pz = flat < 1e-6 ? 0 : -ax / flat;
        final double qx = ay * pz;
        final double qy = az * px - ax * pz;
        final double qz = -ay * px;
        for (int i = (int) (NEW * share * 2 * Math.PI * r * r * (1 - least) + random.nextDouble()); i > 0; i--) {
            // the same height on a sphere holds the same share of its surface, so this is even over all of the cap
            final double along = least + (1 - least) * random.nextDouble();
            final double across = Math.sqrt(1 - along * along);
            final double turn = 2 * Math.PI * random.nextDouble();
            final double c = across * Math.cos(turn);
            final double s = across * Math.sin(turn);
            final double dx = along * ax + c * px + s * qx;
            final double dy = along * ay + s * qy;
            final double dz = along * az + c * pz + s * qz;
            final double x = area.x() + r * dx;
            final double y = area.y() + r * dy;
            final double z = area.z() + r * dz;
            final double far = Math.sqrt((x - ex) * (x - ex) + (y - ey) * (y - ey) + (z - ez) * (z - ez));
            if (random.nextDouble() * FAR < far) continue;
            final double in = Math.max(0, r - IN);
            if (area.holds(area.x() + in * dx, area.y() + in * dy, area.z() + in * dz)) to.at(x, y, z);
        }
    }
}
