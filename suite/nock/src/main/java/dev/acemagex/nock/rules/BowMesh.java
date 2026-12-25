package dev.acemagex.nock.rules;

/**
 * The faces of a bow on the stick at a draw, in its own frame ({@link BowShape}; z to the back). The parts of a limb are told
 * apart by a shade, so a place on the bow can be named by the eye. No game class.
 */
public final class BowMesh {

    /** What a face is made of. */
    public enum Skin { WOOD, DARKER_WOOD, GRIP, STRING }

    /** Takes the faces. */
    @FunctionalInterface
    public interface Sink {
        /**
         * @param p four corners, x y z each, in order round the face
         * @param along where the face starts along the wood, in blocks, for a texture that runs with the grain
         * @param length how long it is
         */
        void quad(Skin skin, double[] p, double nx, double ny, double nz, double along, double length);
    }

    /** Half the string's thickness, and half the grip's. */
    private static final double STRING = 0.4 / 16;
    private static final double GRIP = 1.25 / 16;
    /** Half the loop at the end of a bowstring: the tip fits into it. */
    static final double LOOP = 0.8 / 16;

    private BowMesh() {
    }

    /** A bow drawn by the stick's own string. */
    public static void draw(final Limbs limbs, final double draw, final Sink out) {
        wood(limbs, draw, out);
        for (int side = -1; side <= 1; side += 2) {
            final BowShape.Spot tip = tip(limbs, side, draw);
            string(out, tip.x(), tip.y(), 0, -BowShape.hook(draw));
        }
    }

    /** A bow bent for its bowstring, which is fast to the first tip; its loop hangs still where the other tip will be once the bow is bent to {@code brace}. */
    public static void strung(final Limbs limbs, final double draw, final double brace, final Sink out) {
        wood(limbs, draw, out);
        final BowShape.Spot fast = tip(limbs, -1, draw);
        final BowShape.Spot loop = tip(limbs, 1, brace);
        string(out, fast.x(), fast.y(), loop.x() - LOOP, loop.y());
        ring(out, loop.x(), loop.y());
    }

    private static BowShape.Spot tip(final Limbs limbs, final int side, final double draw) {
        return BowShape.limb(limbs, side, draw)[BowShape.POINTS - 1];
    }

    private static void wood(final Limbs limbs, final double draw, final Sink out) {
        for (int side = -1; side <= 1; side += 2) limb(limbs, side, draw, out);
        final double g = BowShape.GRIP;
        final double t = GRIP;
        tube(out, Skin.GRIP, new double[] {-g, t}, new double[] {g, t}, new double[] {g, -t}, new double[] {-g, -t}, t, t, 0);
        out.quad(Skin.GRIP, new double[] {-g, t, -t, -g, t, t, -g, -t, t, -g, -t, -t}, -1, 0, 0, 0, 2 * t);
        out.quad(Skin.GRIP, new double[] {g, t, -t, g, t, t, g, -t, t, g, -t, -t}, 1, 0, 0, 0, 2 * t);
    }

    private static void limb(final Limbs limbs, final int side, final double draw, final Sink out) {
        final BowShape.Spot[] s = BowShape.limb(limbs, side, draw);
        final int last = s.length - 1;
        for (int i = 0; i < last; i++) {
            final double t0 = BowShape.thick(limbs, side, i);
            final double t1 = BowShape.thick(limbs, side, i + 1);
            final Skin skin = i / BowShape.PIECES % 2 == 0 ? Skin.WOOD : Skin.DARKER_WOOD;
            tube(out, skin, up(s[i], side, t0), up(s[i + 1], side, t1), up(s[i + 1], side, -t1), up(s[i], side, -t0), BowShape.wide(i), BowShape.wide(i + 1), i * BowShape.PART / BowShape.PIECES);
        }
        final double t = BowShape.thick(limbs, side, last);
        final double w = BowShape.wide(last);
        final double[] b = up(s[last], side, t);
        final double[] c = up(s[last], side, -t);
        out.quad(Skin.DARKER_WOOD, new double[] {b[0], b[1], -w, b[0], b[1], w, c[0], c[1], w, c[0], c[1], -w}, side * Math.cos(s[last].lean()), -Math.sin(s[last].lean()), 0, 0, 2 * w);
    }

    /** A place this far above the limb's middle line, square to the wood. */
    private static double[] up(final BowShape.Spot s, final int side, final double by) {
        return new double[] {s.x() + side * Math.sin(s.lean()) * by, s.y() + Math.cos(s.lean()) * by};
    }

    /** The loop: four sides round an opening. */
    private static void ring(final Sink out, final double x, final double y) {
        final double r = LOOP;
        for (int k = -1; k <= 1; k += 2) {
            string(out, x - r, y + k * r, x + r, y + k * r);
            string(out, x + k * r, y - r, x + k * r, y + r);
        }
    }

    private static void string(final Sink out, final double x0, final double y0, final double x1, final double y1) {
        final double d = Math.hypot(x1 - x0, y1 - y0);
        final double px = -(y1 - y0) / d * STRING;
        final double py = (x1 - x0) / d * STRING;
        tube(out, Skin.STRING, new double[] {x0 + px, y0 + py}, new double[] {x1 + px, y1 + py}, new double[] {x1 - px, y1 - py}, new double[] {x0 - px, y0 - py}, STRING, STRING, 0);
    }

    /** Four faces round a stretch: a to b along one edge, d to c along the other, w0 and w1 the half widths at its ends. */
    private static void tube(final Sink out, final Skin skin, final double[] a, final double[] b, final double[] c, final double[] d, final double w0, final double w1, final double along) {
        final double length = Math.hypot(b[0] - a[0], b[1] - a[1]);
        out.quad(skin, new double[] {a[0], a[1], -w0, b[0], b[1], -w1, c[0], c[1], -w1, d[0], d[1], -w0}, 0, 0, -1, along, length);
        out.quad(skin, new double[] {a[0], a[1], w0, b[0], b[1], w1, c[0], c[1], w1, d[0], d[1], w0}, 0, 0, 1, along, length);
        edge(out, skin, a, b, d, w0, w1, along, length);
        edge(out, skin, d, c, a, w0, w1, along, length);
    }

    /** The face along p to q, looking away from {@code other}. */
    private static void edge(final Sink out, final Skin skin, final double[] p, final double[] q, final double[] other, final double w0, final double w1, final double along, final double length) {
        final double nx = -(q[1] - p[1]);
        final double ny = q[0] - p[0];
        final double d = Math.hypot(nx, ny);
        final double away = nx * (p[0] - other[0]) + ny * (p[1] - other[1]) >= 0 ? 1 / d : -1 / d;
        out.quad(skin, new double[] {p[0], p[1], -w0, q[0], q[1], -w1, q[0], q[1], w1, p[0], p[1], w0}, nx * away, ny * away, 0, along, length);
    }
}
