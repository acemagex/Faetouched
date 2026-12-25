package dev.acemagex.nock.rules;

/**
 * How a bow on the tillering stick is drawn: where each place of its limbs stands at a draw, larger than life so that a flat
 * place and a kink can be told by eye. In blocks, seen from the front: x to the side, y up, the middle of the grip at (0, 0).
 * No game class.
 */
public final class BowShape {

    private static final double PIXEL = 1 / 16.0;
    /** Half the grip, which never bends. */
    public static final double GRIP = 2.5 * PIXEL;
    /** The length of one part of a limb. */
    public static final double PART = 3.5 * PIXEL;
    /** Straight pieces to a part. */
    public static final int PIECES = 4;
    /** Points along one limb: its root at the grip, then the end of each piece. */
    public static final int POINTS = Limbs.A_LIMB * PIECES + 1;
    /** How far one part of an even bow turns at a full draw, in radians. */
    private static final double TURN = Math.toRadians(19);
    /** A bend is shown by this power of itself, so that small differences show. */
    private static final double LARGER = 2.2;
    /** A shallow draw is shown deeper than it is, or the first notches would show nothing. */
    private static final double SHALLOW = 0.55;
    /** How far below the grip the string hangs when slack, and at a full draw. */
    private static final double SLACK = 5 * PIXEL;
    private static final double FULL = 19 * PIXEL;

    /** A place on a limb's middle line: where it is, and which way the limb runs there (radians below level, going out). */
    public record Spot(double x, double y, double lean) { }

    private BowShape() {
    }

    /** The draw at which a bow looks bent by this share of what it does at another: the share goes on evenly for the eye. */
    public static double evenly(final double share, final double deep) {
        return deep * Math.pow(Math.max(0, share), 1 / SHALLOW);
    }

    /** The places along one limb, from the grip out: {@code side} -1 for the left limb (parts 0 to 3), 1 for the right. */
    public static Spot[] limb(final Limbs limbs, final int side, final double draw) {
        final Spot[] out = new Spot[POINTS];
        double x = GRIP;
        double y = 0;
        double lean = 0;
        out[0] = new Spot(side * x, y, 0);
        final double deep = Math.pow(Math.max(0, draw), SHALLOW);
        for (int i = 1; i < POINTS; i++) {
            final int part = (i - 1) / PIECES + (side < 0 ? 0 : Limbs.A_LIMB);
            final double turn = TURN * deep * Math.min(2.6, Math.pow(limbs.bend(part), LARGER)) / PIECES;
            final double along = lean + turn / 2;
            lean += turn;
            x += Math.cos(along) * PART / PIECES;
            y -= Math.sin(along) * PART / PIECES;
            out[i] = new Spot(side * x, y, lean);
        }
        return out;
    }

    /** Half the thickness of the wood at a place, {@code i} counted as in {@link #limb}: a stiff part is thicker too, as wood is. */
    public static double thick(final Limbs limbs, final int side, final int i) {
        final int part = Math.min(Limbs.A_LIMB - 1, Math.max(0, i - 1) / PIECES) + (side < 0 ? 0 : Limbs.A_LIMB);
        final double out = (double) i / (POINTS - 1);
        return PIXEL * (0.95 - 0.45 * out) * Math.cbrt(limbs.stiffness().get(part));
    }

    /** Half the width of the wood at a place. */
    public static double wide(final int i) {
        return PIXEL * (1.1 - 0.5 * i / (POINTS - 1));
    }

    /** How far below the grip the string is held at a draw. */
    public static double hook(final double draw) {
        return SLACK + (FULL - SLACK) * draw;
    }
}
