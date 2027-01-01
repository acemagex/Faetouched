package dev.acemagex.wicket.doorway;

import net.minecraft.world.phys.Vec3;

/**
 * Where the parts of the menu for a new world are, and which of them somebody looks at. It stands in the wheel's place, upright
 * before its reader, with the map in the middle and the rest about it.
 *
 * @param stand where the wheel stood
 * @param out   how far out from the wheel's axis it stands
 * @param size  how large everything on it is drawn
 * @param map   whether there is a map. Without one the rest moves together
 */
public record Board(Stand stand, double out, double size, boolean map) {

    /** It stands as far out as the wheel's buttons do, but no nearer to its reader than this, and never behind the axis. */
    private static final double FARTHEST = Feel.BUTTON_OUT, FROM_READER = 1.35, LEAST = 0.1;
    /** What counts as the menu beside its parts: nothing happens on a click there. */
    private static final double ASIDE = 0.78, MARGIN = 0.14;
    /**
     * Without a map it is larger by this. Read from farther away than that it grows with the way to it, so that it fills the wheel's
     * place for somebody across the room too, but no further than this: wider, it would reach into the way through the door.
     */
    private static final double ALONE = 1.2, READ_FROM = 2.4, LARGEST = 1.35;

    /** Lengths in metres, from the wheel's middle: to the right and up, and half of how wide and high the part is. */
    public enum Part {
        NAME(0.5, 0.08, 0, 0.72, 0, 0.36),
        MAP(0.42, 0.42, 0.15, 0.1, Double.NaN, Double.NaN),
        MODE(0.21, 0.14, -0.53, 0.38, -0.42, 0.08),
        DIFFICULTY(0.21, 0.14, -0.53, 0.08, 0, 0.08),
        COMMANDS(0.21, 0.14, -0.53, -0.22, 0.42, 0.08),
        SEED(0.36, 0.055, 0.08, -0.56, -0.06, -0.24),
        ROLL(0.07, 0.07, 0.53, -0.56, 0.4, -0.24),
        MAKE(0.3, 0.08, 0, -0.78, 0, -0.46),
        BACK(0.08, 0.08, -0.5, -0.78, -0.5, -0.46),
        MORE(0.08, 0.08, 0.5, -0.78, 0.5, -0.46);

        public final double wide, high;
        private final double right, up, rightAlone, upAlone;

        Part(final double wide, final double high, final double right, final double up, final double rightAlone, final double upAlone) {
            this.wide = wide;
            this.high = high;
            this.right = right;
            this.up = up;
            this.rightAlone = rightAlone;
            this.upAlone = upAlone;
        }
    }

    /**
     * What is looked at.
     *
     * @param part null: the menu beside its parts
     * @param right where on the part, from its middle: -1 is its left edge, 1 its right one
     * @param up    -1 is its lower edge, 1 its upper one
     */
    public record Spot(Part part, double right, double up, double far) {
    }

    /** Before an eye there, for somebody who has the wheel before them. */
    public static Board before(final Stand stand, final Vec3 eye, final boolean map) {
        final double far = stand.ray(eye, Vec3.ZERO).o(), out = Math.clamp(far - FROM_READER, LEAST, FARTHEST), least = map ? 1 : ALONE;
        return new Board(stand, out, Math.clamp(least * (far - out) / READ_FROM, least, LARGEST), map);
    }

    /** The same menu, when its map turns out not to be there. */
    public Board withoutMap() {
        return new Board(stand, out, map ? Math.min(size * ALONE, LARGEST) : size, false);
    }

    public double right(final Part p) {
        return (map ? p.right : p.rightAlone) * size;
    }

    public double up(final Part p) {
        return (map ? p.up : p.upAlone) * size;
    }

    public boolean has(final Part p) {
        return map || p != Part.MAP;
    }

    /** A part's middle while so much of the menu has grown out of the wheel's, 0 to 1. */
    public Vec3 middle(final Part p, final double there) {
        return stand.point(right(p) * there, up(p) * there, out * there);
    }

    /** Null for whatever is no part of the menu at all. {@code look} has the length 1. */
    public Spot spot(final Vec3 eye, final Vec3 look) {
        final Stand.Ray ray = stand.ray(eye, look);
        final double far = ray.to(out);
        if (far <= 0) return null;
        final double x = ray.right(far), y = ray.up(far);
        for (final Part p : Part.values()) {
            final Spot s = has(p) ? on(p, x, y, far) : null;
            if (s != null && Math.abs(s.right()) <= 1 && Math.abs(s.up()) <= 1) return s;
        }
        return Math.abs(x) <= ASIDE * size && y <= up(Part.NAME) + MARGIN * size && y >= up(Part.MAKE) - MARGIN * size ? new Spot(null, 0, 0, far) : null;
    }

    /** Where the look meets the plane of a part, also beside it: a hand that drags something may go beyond its edge. Null if it doesn't. */
    public Spot on(final Part p, final Vec3 eye, final Vec3 look) {
        final Stand.Ray ray = stand.ray(eye, look);
        final double far = ray.to(out);
        return far <= 0 ? null : on(p, ray.right(far), ray.up(far), far);
    }

    private Spot on(final Part p, final double x, final double y, final double far) {
        return new Spot(p, (x - right(p)) / (p.wide * size), (y - up(p)) / (p.high * size), far);
    }
}
