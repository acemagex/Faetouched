package dev.acemagex.wicket.flight;

import java.util.List;

/**
 * The way of the eye from the picture to the player: a curve through places, each with its second, which begins and ends at rest.
 * Its last place is not written down: it is wherever the player's eyes are, so that nothing jumps when they take over.
 *
 * <p>Before second 0 the picture melts away, and the eye rests at the first place.
 */
public final class Way {

    /** A place and a look, in the game's degrees: yaw 180 is north, a pitch below 0 is up. */
    public record Eye(double x, double y, double z, double yaw, double pitch) {
    }

    /** From one second to another. */
    public record Span(double from, double to) {

        /** How much of it has passed, 0 to 1, slow at both ends. */
        double passed(final double second) {
            return smooth((second - from) / (to - from));
        }
    }

    private static final int PLACE = 6;

    /** Second, x, y, z, yaw, pitch. */
    private final double[][] keys;
    private final double melts;
    private final Span opens;
    private final int needs;

    /**
     * @param keys   the last of them only a second
     * @param melts  how long the picture takes to become the castle, in seconds
     * @param opens  when the gate does
     * @param needs  how many chunks around the player must be there before it begins
     */
    public Way(final List<double[]> keys, final double melts, final Span opens, final int needs) {
        final int n = keys.size();
        if (n < 2) throw new IllegalArgumentException("a way needs two keys");
        for (int i = 0; i < n; i++) {
            final double[] k = keys.get(i);
            if (k.length != (i == n - 1 ? 1 : PLACE)) throw new IllegalArgumentException("key " + i + " has " + k.length + " numbers");
            if (i > 0 && k[0] <= keys.get(i - 1)[0]) throw new IllegalArgumentException("key " + i + " is not later than the one before");
        }
        if (keys.getFirst()[0] != 0) throw new IllegalArgumentException("a way begins at second 0");
        if (!(melts > 0) || !(opens.to > opens.from)) throw new IllegalArgumentException("a span ends before it begins");
        this.keys = keys.stream().map(double[]::clone).toArray(double[][]::new);
        this.melts = melts;
        this.opens = opens;
        this.needs = needs;
    }

    /** From one place to the player: no picture melts before it, and no gate opens. */
    public static Way to(final Eye from, final double seconds) {
        return new Way(List.of(new double[] {0, from.x, from.y, from.z, from.yaw, from.pitch}, new double[] {seconds}), seconds, new Span(0, seconds), 0);
    }

    public double melts() {
        return melts;
    }

    /** How long the flight takes. */
    public double seconds() {
        return keys[keys.length - 1][0];
    }

    public int needs() {
        return needs;
    }

    /** How far the picture has become the castle, 0 to 1. */
    public double seen(final double second) {
        return smooth((second + melts) / melts);
    }

    /** How far the gate is open, 0 to 1. */
    public double gate(final double second) {
        return opens.passed(second);
    }

    /** How much of the way lies behind, 0 to 1, in time. */
    public double passed(final double second) {
        return smooth(second / seconds());
    }

    /**
     * @param pitch  how the eye looks at the first place instead of what is written there, or NaN: the painted picture's own look
     *               depends on the window's shape
     * @param player where the way ends
     */
    public Eye at(final double second, final double pitch, final Eye player) {
        final int n = keys.length;
        final double[][] k = keys.clone();
        if (!Double.isNaN(pitch)) {
            k[0] = k[0].clone();
            k[0][PLACE - 1] = pitch;
        }
        // 180 and -180 are the same look: the way there is the short one
        final double before = k[n - 2][4], yaw = player.yaw + 360 * Math.rint((before - player.yaw) / 360);
        k[n - 1] = new double[] {seconds(), player.x, player.y, player.z, yaw, player.pitch};
        if (second <= 0) return eye(k[0]);
        if (second >= seconds()) return eye(k[n - 1]);
        int i = 0;
        while (second > k[i + 1][0]) i++;
        final double whole = k[i + 1][0] - k[i][0], s = (second - k[i][0]) / whole;
        final double[] out = new double[PLACE];
        for (int c = 1; c < PLACE; c++) {
            out[c] = (1 + 2 * s) * (1 - s) * (1 - s) * k[i][c] + s * (1 - s) * (1 - s) * whole * speed(k, i, c)
                    + s * s * (3 - 2 * s) * k[i + 1][c] + s * s * (s - 1) * whole * speed(k, i + 1, c);
        }
        return eye(out);
    }

    /** At a key: as from the one before to the one after. */
    private static double speed(final double[][] k, final int i, final int c) {
        return i == 0 || i == k.length - 1 ? 0 : (k[i + 1][c] - k[i - 1][c]) / (k[i + 1][0] - k[i - 1][0]);
    }

    private static Eye eye(final double[] k) {
        return new Eye(k[1], k[2], k[3], k[4], k[5]);
    }

    static double smooth(final double x) {
        final double k = Math.clamp(x, 0, 1);
        return k * k * (3 - 2 * k);
    }
}
