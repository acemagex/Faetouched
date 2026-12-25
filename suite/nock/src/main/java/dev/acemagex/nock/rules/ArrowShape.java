package dev.acemagex.nock.rules;

/**
 * An arrow turning on two rests, as faces in blocks. It lies along x, its tail at the low end and its tip at the high one, and turns about
 * x. Each part that is off swings only its own stretch of the arrow: the head before the front rest, the wood between the rests, the
 * feathers behind the back one. No game class.
 */
public final class ArrowShape {

    private static final double PIXEL = 1 / 16.0;
    private static final int PIXELS = 22;
    public static final double LENGTH = PIXELS * PIXEL;
    /** Where the rests stand, as a share of the way from the tail to the tip. */
    static final double BACK_REST = 0.27;
    static final double FRONT_REST = 0.73;
    /** The tip stands a little past the end of the wood. */
    private static final double TIP = 1.03;

    public enum Skin { WOOD, HEAD, FEATHER, COCK_FEATHER, REST }

    /** Takes the faces: four corners of three numbers each, then the way the face looks. */
    @FunctionalInterface
    public interface Sink {
        void face(Skin skin, double[] corners, double nx, double ny, double nz);
    }

    private final Truing truing;
    private final double angle;
    private final Sink out;

    private ArrowShape(final Truing truing, final double angle, final Sink out) {
        this.truing = truing;
        this.angle = angle;
        this.out = out;
    }

    /** How much of a part's fault shows at {@code s}, a share of the way from the tail to the tip: 0 where the part is not, 1 at its worst. */
    public static double share(final Truing.Part part, final double s) {
        return switch (part) {
            case HEAD -> s <= FRONT_REST ? 0 : (s - FRONT_REST) / (1 - FRONT_REST);
            case WOOD -> s <= BACK_REST || s >= FRONT_REST ? 0 : 0.5 - 0.5 * Math.cos(2 * Math.PI * (s - BACK_REST) / (FRONT_REST - BACK_REST));
            case FEATHERS -> s >= BACK_REST ? 0 : (BACK_REST - s) / BACK_REST;
        };
    }

    /** Where a part's stretch of the arrow has its middle, and how long it is, along x. */
    public static double middle(final Truing.Part part) {
        return (from(part) + to(part)) / 2;
    }

    public static double length(final Truing.Part part) {
        return to(part) - from(part);
    }

    private static double from(final Truing.Part part) {
        return x(switch (part) {
            case HEAD -> FRONT_REST;
            case WOOD -> BACK_REST;
            case FEATHERS -> 0;
        });
    }

    private static double to(final Truing.Part part) {
        return x(switch (part) {
            case HEAD -> TIP;
            case WOOD -> FRONT_REST;
            case FEATHERS -> BACK_REST;
        });
    }

    private static double x(final double s) {
        return (s - 0.5) * LENGTH;
    }

    /** The whole arrow, turned so far. */
    public static void arrow(final Truing truing, final double angle, final Sink out) {
        new ArrowShape(truing, angle, out).arrow();
    }

    private void arrow() {
        final double half = 0.5 * PIXEL;
        for (int i = 0; i < PIXELS - 2; i++) wood(i / (double) PIXELS, (i + 1) / (double) PIXELS, half);
        // the head: a four-sided point
        final double base = (PIXELS - 2.6) / PIXELS;
        final double wide = (PIXELS - 1.9) / PIXELS;
        head(base, wide, half, 1.4 * PIXEL);
        head(wide, TIP, 1.4 * PIXEL, 0);
        // three feathers, one of another colour, so that the turning is seen too
        for (int f = 0; f < 3; f++) {
            for (int i = 0; i < 6; i++) feather(f == 0 ? Skin.COCK_FEATHER : Skin.FEATHER, angle + f * 2 * Math.PI / 3, 0.02 + i * 0.035, 0.02 + (i + 1) * 0.035, height(i / 6.0), height((i + 1) / 6.0));
        }
    }

    private static double height(final double t) {
        return PIXEL * (t < 0.7 ? 2.9 : 2.9 - (t - 0.7) / 0.3 * 2.2);
    }

    /** A place at {@code s}, {@code r} from the arrow's middle in the direction {@code a} round it. */
    private double[] at(final double s, final double r, final double a) {
        double up = 0;
        double side = 0;
        for (final Truing.Part part : Truing.Part.values()) {
            final double share = share(part, s);
            if (share == 0) continue;
            final Truing.Off off = truing.drawn(part);
            up += share * off.up();
            side += share * off.side();
        }
        return new double[] {
                x(s),
                (up * Math.cos(angle) - side * Math.sin(angle)) * PIXEL + r * Math.cos(a),
                (up * Math.sin(angle) + side * Math.cos(angle)) * PIXEL + r * Math.sin(a)};
    }

    private void head(final double s0, final double s1, final double r0, final double r1) {
        for (int k = 0; k < 4; k++) {
            final double a = angle + k * Math.PI / 2;
            final double b = a + Math.PI / 2;
            final double m = a + Math.PI / 4;
            face(out, Skin.HEAD, at(s0, r0, a), at(s1, r1, a), at(s1, r1, b), at(s0, r0, b), (r0 - r1) * 4, Math.cos(m), Math.sin(m));
        }
    }

    private void wood(final double s0, final double s1, final double half) {
        final double r = half * Math.sqrt(2);
        for (int k = 0; k < 4; k++) {
            final double a = angle + Math.PI / 4 + k * Math.PI / 2;
            final double b = a + Math.PI / 2;
            final double m = a + Math.PI / 4;
            face(out, Skin.WOOD, at(s0, r, a), at(s1, r, a), at(s1, r, b), at(s0, r, b), 0, Math.cos(m), Math.sin(m));
        }
        if (s0 == 0) face(out, Skin.WOOD, at(0, r, angle + Math.PI / 4), at(0, r, angle + 3 * Math.PI / 4), at(0, r, angle + 5 * Math.PI / 4), at(0, r, angle + 7 * Math.PI / 4), -1, 0, 0);
    }

    private void feather(final Skin skin, final double a, final double s0, final double s1, final double h0, final double h1) {
        final double root = 0.4 * PIXEL;
        face(out, skin, at(s0, root, a), at(s1, root, a), at(s1, h1, a), at(s0, h0, a), 0, -Math.sin(a), Math.cos(a));
    }

    /** The two forked rests, down to {@code floor} below the arrow's line. */
    public static void rests(final double floor, final Sink out) {
        final double thick = 0.6 * PIXEL;
        for (final double s : new double[] {BACK_REST, FRONT_REST}) {
            final double x = x(s);
            block(out, x - thick, -floor, -thick, x + thick, -0.9 * PIXEL, thick);
            block(out, x - thick, -1.6 * PIXEL, -2.2 * PIXEL, x + thick, -0.7 * PIXEL, 2.2 * PIXEL);
            block(out, x - thick, -0.7 * PIXEL, -2.2 * PIXEL, x + thick, 0.8 * PIXEL, -1.1 * PIXEL);
            block(out, x - thick, -0.7 * PIXEL, 1.1 * PIXEL, x + thick, 0.8 * PIXEL, 2.2 * PIXEL);
        }
    }

    private static void block(final Sink out, final double x0, final double y0, final double z0, final double x1, final double y1, final double z1) {
        out.face(Skin.REST, new double[] {x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0}, 0, 0, -1);
        out.face(Skin.REST, new double[] {x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1}, 0, 0, 1);
        out.face(Skin.REST, new double[] {x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0}, -1, 0, 0);
        out.face(Skin.REST, new double[] {x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1}, 1, 0, 0);
        out.face(Skin.REST, new double[] {x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0}, 0, 1, 0);
    }

    private static void face(final Sink out, final Skin skin, final double[] a, final double[] b, final double[] c, final double[] d, final double nx, final double ny, final double nz) {
        final double l = Math.sqrt(nx * nx + ny * ny + nz * nz);
        out.face(skin, new double[] {a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], d[0], d[1], d[2]}, nx / l, ny / l, nz / l);
    }
}
