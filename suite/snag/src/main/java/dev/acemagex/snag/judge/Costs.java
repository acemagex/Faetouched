package dev.acemagex.snag.judge;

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
     * @param at        clock time in milliseconds
     * @param frame     milliseconds a frame took, waits for a frame limit and the graphics card left out
     * @param frameStep what one single look is worth, times three: below it a figure says nothing
     */
    public record Table(long at, double seconds, int looks, double frame, double tick, double frameStep, double tickStep, int processors, List<Row> rows, List<Helper> helpers) {
    }

    private Costs() {
    }

    public static Table table(final Sampler.Result result, final long at, final Judge judge) {
        final Side picture = side(result.picture(), judge);
        final Side world = side(result.world(), judge);
        final Map<String, double[]> rows = new HashMap<>();
        picture.ms.forEach((mod, ms) -> rows.computeIfAbsent(mod, k -> new double[2])[0] = ms);
        world.ms.forEach((mod, ms) -> rows.computeIfAbsent(mod, k -> new double[2])[1] = ms);
        final List<Row> list = new ArrayList<>();
        rows.forEach((mod, ms) -> list.add(new Row(mod, ms[0], ms[1])));
        list.sort(Comparator.comparingDouble(r -> -(r.frame() + r.tick())));
        final List<Helper> helpers = result.helpers().entrySet().stream().map(e -> new Helper(e.getKey(), e.getValue() / (result.seconds() * 1e9)))
                .filter(h -> h.processors() >= 0.02).sorted(Comparator.comparingDouble(h -> -h.processors())).limit(15).toList();
        return new Table(at, result.seconds(), result.picture().looks().size() + result.world().looks().size(), picture.total, world.total, picture.step, world.step, Runtime.getRuntime().availableProcessors(), list, helpers);
    }

    private record Side(Map<String, Double> ms, double total, double step) {
    }

    /** A look is worth the time the thread worked, shared out evenly over all looks. Waits on purpose and for the card are looks that belong to nobody. */
    private static Side side(final Sampler.Part part, final Judge judge) {
        final Map<String, Double> ms = new HashMap<>();
        if (part.beats() == 0 || part.looks().isEmpty()) return new Side(ms, 0, 0);
        final double worth = part.worked() / 1e6 / part.beats() / part.looks().size();
        double total = 0;
        for (final Look look : part.looks()) {
            final Judge.Sight sight = judge.understand(look);
            if (sight.why() == Verdict.Why.ON_PURPOSE || sight.why() == Verdict.Why.CARD) continue;
            ms.merge(sight.mod(), worth, Double::sum);
            total += worth;
        }
        return new Side(ms, total, 3 * worth);
    }
}
