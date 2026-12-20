package dev.acemagex.qualia.shape;

import dev.acemagex.qualia.api.Combines;
import dev.acemagex.qualia.api.Combining;
import dev.acemagex.qualia.api.Portion;
import dev.acemagex.qualia.api.Shape;
import java.util.List;
import java.util.Set;

/** What Qualia's three ordered shapes share: their combine rules, {@code weighted}, {@code lowest} and {@code highest}. */
abstract class OrderedShape implements Shape {

    private static final Set<String> COMBINES = Set.of(Combines.WEIGHTED, Combines.LOWEST, Combines.HIGHEST);

    @Override
    public final boolean ordered() {
        return true;
    }

    @Override
    public final Set<String> combines() {
        return COMBINES;
    }

    @Override
    public final int combine(final Combining combining, final List<Portion> portions) {
        final String rule = combining.rule();
        if (!COMBINES.contains(rule)) throw new IllegalArgumentException("the shape " + type() + " does not combine by " + rule);
        if (combining.hasShare() && !allowsMinShare(rule)) throw new IllegalArgumentException("the rule " + rule + " takes no minimum share");
        final int v = switch (rule) {
            case Combines.WEIGHTED -> Combines.weighted(portions);
            case Combines.LOWEST -> Combines.lowest(portions, combining.minShare());
            default -> Combines.highest(portions, combining.minShare());
        };
        return land(v);
    }
}
