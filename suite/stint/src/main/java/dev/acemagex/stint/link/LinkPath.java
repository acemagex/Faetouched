package dev.acemagex.stint.link;

/**
 * The order in which a sheet's links are closed (0.29.0, docs/linking.md), and which of them a moving look closes. The rings lie in
 * rows, every second row half a ring further along, so each ring holds two of the row above and two of the row below. The path
 * runs along the gap between the first two rows, back along the next gap, and so on; how far a sheet has come is one number, the
 * links closed so far. Lengths are in rings: x along a row from the sheet's left, y down from its top. Plain, tested without a game.
 */
public record LinkPath(int columns, int rows) {

    public static final int MAX_SIDE = 32;
    /** How far short of a link a look may be and close it: half the way from one link to the next. */
    private static final double SHORT = 0.25;
    /** How far past the next link a look may be and still close it, with every link up to where it is: a drag need not begin exactly on it. */
    private static final double PAST = 1.2;
    /** How far above a new row's path a look may be and begin it: half the way down from the last one, so that no drag begins two, nor one back along the old line the next. */
    private static final double BEGIN = 0.5;

    public LinkPath {
        if (columns < 2 || columns > MAX_SIDE || rows < 2 || rows > MAX_SIDE) throw new IllegalArgumentException("a sheet has 2 to " + MAX_SIDE + " columns and rows, not " + columns + " by " + rows);
    }

    /** The links between two rows. */
    public int perGap() {
        return 2 * columns - 1;
    }

    public int total() {
        return perGap() * (rows - 1);
    }

    /** The gap a link lies in; gap 0 is between the first two rows. */
    public int gap(final int link) {
        return link / perGap();
    }

    /** Whether the path runs from left to right at a link. */
    public boolean rightward(final int link) {
        return gap(link) % 2 == 0;
    }

    public double x(final int link) {
        final int k = link % perGap();
        return 0.5 + (rightward(link) ? k : perGap() - 1 - k) / 2.0;
    }

    public double y(final int link) {
        return gap(link) + 1;
    }

    /**
     * Which rings are drawn closed after so many links, row by row: the first row from the start, any other once it holds the
     * row above. A link changes one ring at most, in the row below its gap.
     */
    public boolean closed(final int column, final int row, final int done) {
        if (row == 0) return true;
        final int before = (row - 1) * perGap();
        if (done <= before) return false;
        if (done >= before + perGap()) return true;
        // the links from left to right that hold it: an odd row's ring c lies between links 2c and 2c + 1, an even one's between 2c - 1 and 2c
        final int right = row % 2 == 1 ? Math.min(2 * column + 1, perGap() - 1) : 2 * column;
        final int left = row % 2 == 1 ? 2 * column : Math.max(2 * column - 1, 0);
        final int along = done - before;
        return rightward(before) ? right < along : perGap() - 1 - left < along;
    }

    /**
     * How many links are closed once the look has gone straight from one place to another: the next ones, in order, that it
     * passed on the way. {@code halfBand}: how far above or below the path it may be. A look that rests is one that goes nowhere.
     */
    public int sweep(final int done, final double x0, final double y0, final double x1, final double y1, final double halfBand) {
        int now = done;
        double t = 0;
        while (now < total()) {
            final double way = rightward(now) ? 1 : -1;
            final double x = x(now);
            // measured along the path, from the link: at least so far short of it, at most so far past it
            final double[] along = between((x0 - x) * way, (x1 - x) * way, -SHORT, PAST);
            final double[] across = between(y0 - y(now), y1 - y(now), now > 0 && now % perGap() == 0 ? -Math.min(BEGIN, halfBand) : -halfBand, halfBand);
            final double from = Math.max(t, Math.max(along[0], across[0]));
            if (from > Math.min(1, Math.min(along[1], across[1]))) break;
            t = from;
            now++;
        }
        return now;
    }

    /** From when to when, of a way from {@code a} at 0 to {@code b} at 1, the value lies between two others; the wrong way round for never. */
    private static double[] between(final double a, final double b, final double low, final double high) {
        final double by = b - a;
        if (Math.abs(by) < 1e-12) return a >= low && a <= high ? new double[] {Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY} : new double[] {1, 0};
        final double p = (low - a) / by;
        final double q = (high - a) / by;
        return p < q ? new double[] {p, q} : new double[] {q, p};
    }
}
