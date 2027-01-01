package dev.acemagex.stint.replay;

import dev.acemagex.stint.api.ActForm;
import dev.acemagex.stint.api.Measure;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;

/** When a worker plays the acts of a recording: the ticks before each act of a run of one step's. Internal. */
public interface Timing {

    /** How much of a time limit the work may take: it is over well before the time is. */
    double SPARE = 0.75;

    /**
     * @param from where in the recording the run begins
     * @param acts the run
     * @param next the act of the run that comes next: those before it are played
     * @param left the ticks the step still has, where it has a limit
     */
    int[] gaps(int from, List<Object> acts, int next, OptionalLong left);

    /** As the player did them, pauses and all: for rows and trials that compare the two tick by tick. */
    static Timing recorded(final Recording rec) {
        return (from, acts, next, left) -> {
            final int[] out = new int[acts.size()];
            for (int i = 0; i < out.length; i++) out[i] = rec.acts().get(from + i).at() - (from + i == 0 ? 0 : rec.acts().get(from + i - 1).at());
            return out;
        };
    }

    /** At the rate of each kind of work (0.32.0): when the player did them is not read. {@code settings}: a step's, by its ID. */
    static Timing paced(final Recording rec, final Map<String, ResourceLocation> types, final Function<String, Object> settings, final Function<ResourceLocation, Pace> pace) {
        return (from, acts, next, left) -> {
            final String step = rec.acts().get(from).step();
            final ResourceLocation type = types.get(step);
            final ActForm<Object, Object> form = ActForms.of(type).orElseThrow();
            final Object s = settings.apply(step);
            final List<Measure> work = form.measure(s, acts);
            if (work.size() != acts.size()) throw new IllegalStateException(type + " measures " + work.size() + " of " + acts.size() + " acts");
            return gaps(work, pace.apply(type), form.strokeWithin(s), next, left);
        };
    }

    /** Whole ticks before each act. Squeezed where a stroke, or what is left of the step, would not be done in its time. */
    static int[] gaps(final List<Measure> work, final Pace pace, final OptionalInt strokeWithin, final int next, final OptionalLong left) {
        final int n = work.size();
        final double[] ticks = new double[n];
        for (int i = 0; i < n; i++) ticks[i] = work.get(i).work() * pace.ticks() + (work.get(i).stroke() ? pace.between() : 0);
        if (strokeWithin.isPresent()) {
            for (int a = 0, b; a < n; a = b) {
                b = a + 1;
                while (b < n && !work.get(b).stroke()) b++;
                // the clock of a stroke runs from its press
                squeeze(ticks, work, a + 1, b, SPARE * strokeWithin.getAsInt());
            }
        }
        if (left.isPresent()) squeeze(ticks, work, next, n, SPARE * Math.max(0, left.getAsLong()));
        final int[] out = new int[n];
        double sum = 0;
        long before = 0;
        for (int i = 0; i < n; i++) {
            sum += ticks[i] + work.get(i).waits();
            final long now = (long) Math.floor(sum + 1e-6);
            out[i] = (int) (now - before);
            before = now;
        }
        return out;
    }

    private static void squeeze(final double[] ticks, final List<Measure> work, final int from, final int to, final double most) {
        double sum = 0;
        int waits = 0;
        for (int i = from; i < to; i++) {
            sum += ticks[i];
            waits += work.get(i).waits();
        }
        if (sum + waits <= most) return;
        final double by = sum == 0 ? 0 : Math.max(0, most - waits) / sum;
        for (int i = from; i < to; i++) ticks[i] *= by;
    }
}
