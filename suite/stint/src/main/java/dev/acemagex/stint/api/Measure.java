package dev.acemagex.stint.api;

/**
 * How much work an act is, for a worker who plays it at the work's own rate ({@link ActForm#measure}, 0.32.0).
 *
 * @param work   in the step type's own measure, which its pace file gives a rate for: blocks of a line, chips, or just 1 for one act
 * @param stroke whether the hand sets to anew with it, for which the pace file has a time of its own
 * @param waits  ticks that pass before it whatever the rate: for an act that came of time passing
 */
public record Measure(double work, boolean stroke, int waits) {

    public static final Measure ONE = of(1);

    public Measure {
        if (!(work >= 0) || Double.isInfinite(work) || waits < 0) throw new IllegalArgumentException("no measure of work: " + work + ", " + waits);
    }

    public static Measure of(final double work) {
        return new Measure(work, false, 0);
    }
}
