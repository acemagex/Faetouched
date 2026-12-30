package dev.acemagex.cantrip.workshop;

import dev.acemagex.cantrip.engine.Loadout;
import dev.acemagex.cantrip.staff.MadeParts;
import dev.acemagex.cantrip.staff.PairWords;
import dev.acemagex.cantrip.staff.PartsValue;
import dev.acemagex.cantrip.station.Codex;
import dev.acemagex.cantrip.station.StationView;
import dev.acemagex.cantrip.station.Words;
import dev.acemagex.cantrip.workshop.StandWords.Against;
import dev.acemagex.helve.api.Page;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

/**
 * What a part of a staff says to a player who looks closer: all that the three lines of {@link StandWords} leave out. Works out nothing
 * itself. A cut that its reader has not found is named only where a gem of it lies on the staff or in their hand.
 */
final class StandPages {

    /** What there is of glyphs and their designs, and the cuts that the reader has found. */
    record Known(PartsValue parts, PairWords pairs, Set<ResourceLocation> cuts) {

        /** Whether a spell is a cut that the reader has not found. */
        boolean secret(final ResourceLocation spell) {
            return parts.secret(spell, cuts);
        }
    }

    /** A column of numbers and what stands over it. */
    private record Column(Component head, Map<ResourceLocation, BigDecimal> stats) { }

    private StandPages() {
    }

    static List<Component> line(final Component text) {
        return List.of(text);
    }

    static MutableComponent grey(final Component text) {
        return Component.empty().append(text).withStyle(ChatFormatting.GRAY);
    }

    /** With more rows than a page may have, the last one says how many are missing. */
    static Page page(final Component title, final List<Component> heads, final List<List<Component>> rows) {
        if (rows.size() <= Page.MAX_ROWS) return new Page(title, heads, rows);
        final List<List<Component>> some = new ArrayList<>(rows.subList(0, Page.MAX_ROWS - 1));
        some.add(line(grey(Component.translatable("cantrip.station.more", rows.size() - some.size()))));
        return new Page(title, heads, some);
    }

    // ---- the staff as a whole ------------------------------------------------------------------------------------------------

    /** @param made what its wood gives and resists; empty without one, or if its file is gone */
    static Page shaft(final Component name, final StationView.Staff here, final Optional<MadeParts.Part> made, final Known known) {
        final List<List<Component>> rows = new ArrayList<>();
        rows.add(line(here.wood().<Component>map(w -> Component.translatable("cantrip.staff.wood", Words.name("wood", w))).orElseGet(() -> Component.translatable("cantrip.workshop.no_wood"))));
        if (here.wood().isPresent()) rows.addAll(gives(here, true, made, known, "cantrip.station.no_wood"));
        return page(here.yours() ? Component.translatable("cantrip.workshop.yours", name) : name, List.of(), rows);
    }

    /** The same of its frame. */
    static Page head(final StationView.Staff here, final Optional<MadeParts.Part> made, final Known known) {
        if (here.frame().isEmpty()) return Page.NOTHING;
        return page(Component.translatable("cantrip.staff.frame", Words.name("frame", here.frame().get())), List.of(), gives(here, false, made, known, "cantrip.workshop.frame_gives_nothing"));
    }

    /** Each bonus and how many faces it reaches, then what it has its bearer resist. */
    private static List<List<Component>> gives(final StationView.Staff here, final boolean wood, final Optional<MadeParts.Part> made, final Known known, final String none) {
        final List<List<Component>> rows = new ArrayList<>();
        for (final StationView.Reached r : here.bonuses()) {
            if (r.wood() != wood) continue;
            final MutableComponent reaches = Component.translatable("cantrip.station.reaches", r.faces(), Loadout.FACES);
            rows.add(List.of(Words.bonus(r, known::secret), r.faces() > 0 ? reaches : StandWords.marked("!", ChatFormatting.YELLOW, reaches)));
        }
        made.ifPresent(m -> Words.resists(m).forEach(l -> rows.add(line(l))));
        if (rows.isEmpty()) rows.add(line(grey(Component.translatable(none))));
        return rows;
    }

    static Page grip(final StationView.Staff here, final Optional<MadeParts.Enchantment> does) {
        if (here.enchantment().isEmpty()) return Page.NOTHING;
        final List<Component> said = StandWords.grip(here, does);
        return page(said.getFirst(), List.of(), said.stream().skip(1).map(StandPages::line).toList());
    }

    // ---- a face --------------------------------------------------------------------------------------------------------------

    /**
     * A face: how its gem and glyph stand, what the pair does, every number beside those it is compared with, its tags, and all that its
     * glyph works with.
     *
     * @param strange whether its gem is one the game can't read
     * @param gem     the gem in the reader's hand; empty with none, or if this face can't take it
     */
    static Page face(final int face, final StationView.Staff here, final boolean strange, final Optional<StationView.Considered> gem, final Optional<Against> against, final Known known) {
        final StationView.Face f = here.faces().get(face);
        if (strange) {
            final List<Component> said = StandWords.strange(face, f);
            return page(said.getFirst(), List.of(), List.of(line(said.getLast())));
        }
        final List<List<Component>> rows = new ArrayList<>();
        if (f.spell().isPresent()) rows.add(line(StandWords.state(StandWords.would(f.design()), f.glyph())));
        else f.glyph().ifPresent(g -> rows.add(line(StandWords.waits(g))));
        f.spell().flatMap(s -> f.glyph().flatMap(g -> known.pairs().of(s, g))).ifPresent(p -> rows.add(line(Words.pairLine(p))));
        gem.ifPresent(g -> {
            final Component pair = Component.translatable("cantrip.workshop.with_gem", Words.name("spell", g.spell()));
            rows.add(line(Component.translatable("cantrip.station.does", pair, StandWords.state(g.faces().get(face).would(), f.glyph()))));
            f.glyph().flatMap(x -> known.pairs().of(g.spell(), x)).ifPresent(p -> rows.add(line(Words.pairLine(p))));
        });

        final List<Column> columns = new ArrayList<>(List.of(new Column(Component.translatable("cantrip.workshop.now"), f.stats())));
        gem.ifPresent(g -> columns.add(new Column(Component.translatable("cantrip.workshop.with_gem", Words.name("spell", g.spell())), g.faces().get(face).stats())));
        against.ifPresent(a -> columns.add(new Column(Component.translatable(a.inHand() ? "cantrip.workshop.the_hand" : "cantrip.workshop.the_stand"), a.staff().faces().get(face).stats())));
        columns.removeIf(c -> c.stats().isEmpty());
        final List<Component> heads = new ArrayList<>();
        if (columns.size() > 1 || columns.size() == 1 && f.stats().isEmpty()) {                // numbers that are not its own say whose they are
            heads.add(Component.empty());
            columns.forEach(c -> heads.add(c.head()));
        }
        if (!columns.isEmpty()) rows.addAll(numbers(columns, f.stats()));
        if (!f.elements().isEmpty()) rows.add(line(grey(Component.translatable("cantrip.workshop.elements", Words.all("tag", f.elements())))));
        final List<ResourceLocation> tags = f.tags().stream().filter(t -> !f.elements().contains(t)).toList();
        if (!tags.isEmpty()) rows.add(line(grey(Component.translatable("cantrip.workshop.tags", Words.all("tag", tags)))));
        f.glyph().ifPresent(g -> rows.addAll(glyph(g, here, known)));
        if (rows.isEmpty()) rows.add(line(grey(Component.translatable("cantrip.workshop.no_glyph"))));
        return page(StandWords.title(face, StandWords.pair(f)), heads, rows);
    }

    /** Every number of any column, with its difference to now. */
    private static List<List<Component>> numbers(final List<Column> columns, final Map<ResourceLocation, BigDecimal> now) {
        final Set<ResourceLocation> all = new TreeSet<>(Words.STATS);
        columns.forEach(c -> all.addAll(c.stats().keySet()));
        final List<List<Component>> rows = new ArrayList<>();
        for (final ResourceLocation stat : all) {
            final List<Component> row = new ArrayList<>(List.of(Words.stat(stat)));
            for (final Column c : columns) row.add(c.stats().containsKey(stat) ? StandWords.number(c.stats(), now, stat) : grey(Component.literal("–")));
            rows.add(row);
        }
        return rows;
    }

    /** All that a glyph works with: the staff's own gems first, then gem type by gem type. A cut not found yet is only counted. */
    private static List<List<Component>> glyph(final ResourceLocation glyph, final StationView.Staff here, final Known known) {
        final List<List<Component>> rows = new ArrayList<>();
        final Component name = Words.name("glyph", glyph);
        final List<Component> own = new ArrayList<>();
        for (int i = 0; i < here.faces().size(); i++) {
            final StationView.Face f = here.faces().get(i);
            if (f.spell().isEmpty()) continue;
            final boolean works = known.parts().designed(f.spell().get(), glyph);
            own.add(StandWords.marked(works ? "✔" : "○", works ? ChatFormatting.GREEN : ChatFormatting.YELLOW, Component.literal(String.valueOf(i + 1))));
        }
        if (!own.isEmpty()) rows.add(line(Component.translatable("cantrip.workshop.own_gems", name, Words.joined(own, "  "))));
        final List<List<Component>> works = works(glyph, known);
        if (!works.isEmpty()) rows.add(line(Component.translatable("cantrip.station.glyph", name)));
        rows.addAll(works);
        return rows;
    }

    /** Gem type by gem type, what a glyph works with. */
    static List<List<Component>> works(final ResourceLocation glyph, final Known known) {
        final List<List<Component>> rows = new ArrayList<>();
        for (final Codex.GlyphLine l : Codex.glyph(known.parts(), known.cuts(), glyph)) {
            rows.add(line(Component.translatable("cantrip.station.of", Words.name("gem", l.gem()), l.works(), l.of())));
            for (final Optional<ResourceLocation> cut : l.cuts()) cut.ifPresent(s -> known.pairs().of(s, glyph).ifPresent(p ->
                    rows.add(line(Component.literal("  ").append(Component.translatable("cantrip.station.does", Words.name("spell", s), Words.pairLine(p)))))));
            final long unknown = l.cuts().stream().filter(Optional::isEmpty).count();
            if (unknown > 0) rows.add(line(Component.literal("  ").append(grey(Component.translatable("cantrip.codex.unknown", unknown)))));
        }
        return rows;
    }
}
