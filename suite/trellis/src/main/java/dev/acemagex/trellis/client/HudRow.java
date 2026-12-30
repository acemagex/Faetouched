package dev.acemagex.trellis.client;

import dev.acemagex.trellis.core.rules.GardenView;
import dev.acemagex.trellis.core.rules.GardenView.Charges;
import dev.acemagex.trellis.core.rules.GardenView.Seeds;
import dev.acemagex.trellis.core.rules.Kinds.Mode;
import dev.acemagex.trellis.core.world.Names;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;

/**
 * What a gardener is told of their garden while they work, from its last view: two short lines. The first has the tier
 * (with its rounds where it has more than one), the mana, each charged mode's charges and the trowel's uses; the second
 * the seeds in hand, the one two quick clicks plant first and by name. The time left is not here: Stint shows it for every stint.
 */
record HudRow(List<Cell> tools, List<Cell> seeds) {

    /** Seeds shown before the rest are only counted. */
    static final int MOST_SEEDS = 6;

    /**
     * One thing in a line. {@code icon}: its picture's name, {@code seed/...} for a species' seed. {@code full} of
     * {@code cap} pips lit and {@code spares} beside them; a cap of 0 has none. {@code text} beside it, empty for nothing.
     * {@code chosen}: the mode in hand, or the seed planted last, which two quick clicks plant again.
     */
    record Cell(String icon, int full, int cap, int spares, Component text, boolean chosen) {
    }

    /** {@code gone}: ticks since the view came, which its charges have come nearer by. {@code mode}: the held tool's, or null. {@code last}: the species planted last, empty for none. */
    static HudRow of(final GardenView v, final long gone, final Mode mode, final String last) {
        final List<Cell> tools = new ArrayList<>();
        tools.add(text("tier", v.rounds() > 1
                ? Component.translatable("trellis.hud.tier_rounds", v.tier(), Math.min(v.bestRound(), v.rounds()), v.rounds())
                : Component.translatable("trellis.hud.tier", v.tier())));
        tools.add(text("mana", Component.literal(Integer.toString(v.mana()))));
        for (int i = 0; i < Mode.CHARGED.length && i < v.charges().size(); i++) {
            final Charges c = v.charges().get(i);
            final int spares = Math.min(c.spares(), c.available());
            tools.add(new Cell("mode/" + Mode.CHARGED[i].key(), c.available() - spares, c.cap(), spares, back(c, gone), Mode.CHARGED[i] == mode));
        }
        if (v.trowelUses() > 0) tools.add(new Cell("mode/" + Mode.TROWEL.key(), 0, 0, 0, Component.literal(Integer.toString(v.trowelUses())), mode == Mode.TROWEL));
        if (v.defence()) tools.add(text("defence", Component.translatable("trellis.hud.defence")));

        final List<Cell> seeds = new ArrayList<>();
        // one kind of seed is one cell, whichever rounds it was bred in: a click picks among those by itself
        final Map<Map.Entry<String, Boolean>, Seeds> kinds = new LinkedHashMap<>();
        for (final Seeds s : v.hand()) {
            if (s.count() > 0) kinds.merge(Map.entry(s.species(), s.bred()), s, (a, b) -> new Seeds(a.species(), a.bred(), b.round(), a.count() + b.count()));
        }
        // the one in the middle of the seed ring first, then bred seeds, each kind as the hand has it
        final List<Seeds> hand = kinds.values().stream().sorted(Comparator.comparing((Seeds s) -> !again(s, last)).thenComparing(s -> !s.bred())).toList();
        for (final Seeds s : hand.subList(0, Math.min(MOST_SEEDS, hand.size()))) {
            final boolean first = again(s, last);
            final Component count = Component.literal(Integer.toString(s.count()));
            seeds.add(new Cell((s.bred() ? "bred/" : "seed/") + s.species(), 0, 0, 0,
                    first ? Component.translatable("trellis.hud.next", Names.species(s.species()), s.count()) : count, first));
        }
        final int more = hand.stream().skip(MOST_SEEDS).mapToInt(Seeds::count).sum();
        if (more > 0) seeds.add(text("more", Component.translatable("trellis.hud.more", more)));
        return new HudRow(List.copyOf(tools), List.copyOf(seeds));
    }

    /** A bred seed never lies in the middle (core.rules.Rings), so it is never the one named. */
    private static boolean again(final Seeds s, final String last) {
        return !s.bred() && s.species().equals(last);
    }

    /** Seconds until the next spent charge is back, a started one counted whole; nothing while none is on its way. */
    private static Component back(final Charges c, final long gone) {
        final int next = c.returning().stream().mapToInt(Integer::intValue).min().orElse(-1);
        if (next < 0) return Component.empty();
        return Component.translatable("trellis.hud.seconds", (Math.max(1, next - gone) + 19) / 20);
    }

    private static Cell text(final String icon, final Component text) {
        return new Cell(icon, 0, 0, 0, text, false);
    }
}
