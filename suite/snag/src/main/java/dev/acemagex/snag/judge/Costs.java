package dev.acemagex.snag.judge;

import dev.acemagex.snag.look.Beat;
import dev.acemagex.snag.look.Look;
import dev.acemagex.snag.look.Sampler;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Turns many looks over a stretch of play into milliseconds a frame and a tick for each mod. */
public final class Costs {

    /** @param mod a mod's ID, or null for Minecraft itself. The figures are milliseconds. */
    public record Row(String mod, double frame, double tick) {
    }

    /** Threads beside the game, by name without their numbers. */
    public record Helper(String name, double processors) {
    }

    /**
     * @param place     what the player called it, or null
     * @param at        clock time in milliseconds
     * @param frame     milliseconds a frame took, waits for a frame limit and the graphics card left out
     * @param stopped   the share of the time in which Java had stopped all threads, or -1 when not known
     * @param stops     how often in a second
     * @param asker     the mod whose profiler asks for such stops all the time, or null
     * @param frameStep what one single look is worth, times three: below it a figure says nothing
     */
    public record Table(String place, long at, double seconds, int looks, double frame, double tick, double frameStep, double tickStep, int processors, double stopped, double stops, String asker, List<Row> rows, List<Helper> helpers) {
    }

    /** The looks of one thread, counted by owner. Waits on purpose and for the card belong to nobody. */
    private static final class Counted {
        private final Map<String, Integer> owners = new HashMap<>();
        private int all;
        private int nobodys;

        private void add(final Judge.Sight sight) {
            all++;
            if (sight.why() == Verdict.Why.ON_PURPOSE || sight.why() == Verdict.Why.CARD) nobodys++;
            else owners.merge(sight.mod(), 1, Integer::sum);
        }
    }

    private final Judge judge;
    private final Counted picture = new Counted();
    private final Counted world = new Counted();

    public Costs(final Judge judge) {
        this.judge = judge;
    }

    public void add(final Beat.Kind kind, final Look look) {
        (kind == Beat.Kind.PICTURE ? picture : world).add(judge.understand(look));
    }

    /** The last three only go on it: a name or null, the clock time, and the mod whose profiler runs, or null. */
    public Table table(final Sampler.Result result, final String place, final long at, final String asker) {
        final Side picture = side(this.picture, result.picture());
        final Side world = side(this.world, result.world());
        final Map<String, double[]> rows = new HashMap<>();
        picture.ms.forEach((mod, ms) -> rows.computeIfAbsent(mod, k -> new double[2])[0] = ms);
        world.ms.forEach((mod, ms) -> rows.computeIfAbsent(mod, k -> new double[2])[1] = ms);
        final List<Row> list = new ArrayList<>();
        rows.forEach((mod, ms) -> list.add(new Row(mod, ms[0], ms[1])));
        list.sort(Comparator.comparingDouble(r -> -(r.frame() + r.tick())));
        final List<Helper> helpers = result.helpers().entrySet().stream().map(e -> new Helper(e.getKey(), e.getValue() / (result.seconds() * 1e9)))
                .filter(h -> h.processors() >= 0.02).sorted(Comparator.comparingDouble(h -> -h.processors())).limit(15).toList();
        return new Table(place, at, result.seconds(), this.picture.all + this.world.all, picture.total, world.total, picture.step, world.step, Runtime.getRuntime().availableProcessors(),
                result.stopped() < 0 ? -1 : result.stopped() / (result.seconds() * 1e9), result.stops() / result.seconds(), asker, list, helpers);
    }

    private record Side(Map<String, Double> ms, double total, double step) {
    }

    /** A look is worth the time the thread worked, shared out evenly over all looks. */
    private static Side side(final Counted looks, final Sampler.Part part) {
        final Map<String, Double> ms = new HashMap<>();
        if (part.beats() == 0 || looks.all == 0) return new Side(ms, 0, 0);
        final double worth = part.worked() / 1e6 / part.beats() / looks.all;
        looks.owners.forEach((mod, n) -> ms.put(mod, n * worth));
        return new Side(ms, (looks.all - looks.nobodys) * worth, 3 * worth);
    }
}
