package dev.acemagex.cantrip.workshop;

import dev.acemagex.cantrip.engine.Curios;
import dev.acemagex.cantrip.staff.PartsValue;
import dev.acemagex.cantrip.station.Codex;
import dev.acemagex.cantrip.station.Words;
import dev.acemagex.cantrip.workshop.StandPages.Known;
import dev.acemagex.helve.api.Page;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * What stands in the book on a reading stand, and in which order: a leaf for each gem type that has cuts, one for each glyph, and one for
 * what its reader wears. A cut they have not found is counted and never named.
 */
final class ReadingBook {

    enum Chapter {
        CUTS("cantrip.workshop.chapter_cuts"), GLYPHS("cantrip.workshop.chapter_glyphs"), WORN("cantrip.station.worn");

        private final String key;

        Chapter(final String key) {
            this.key = key;
        }

        Component title() {
            return Component.translatable(key);
        }
    }

    /** @param of the gem type or glyph it is about; none for what is worn */
    record Leaf(Chapter chapter, Optional<ResourceLocation> of) { }

    private ReadingBook() {
    }

    /** Every leaf in order. There is always the last one. */
    static List<Leaf> leaves(final PartsValue parts) {
        final List<Leaf> out = new ArrayList<>();
        for (final ResourceLocation gem : parts.gems().keySet()) if (!parts.cuts(gem).isEmpty()) out.add(new Leaf(Chapter.CUTS, Optional.of(gem)));
        for (final ResourceLocation glyph : parts.glyphs()) out.add(new Leaf(Chapter.GLYPHS, Optional.of(glyph)));
        out.add(new Leaf(Chapter.WORN, Optional.empty()));
        return List.copyOf(out);
    }

    /** The leaf so many further on; none past either end. */
    static Optional<Leaf> turned(final List<Leaf> all, final Leaf now, final int by) {
        final int to = all.indexOf(now) + by;
        return to < 0 || to >= all.size() ? Optional.empty() : Optional.of(all.get(to));
    }

    static Optional<Leaf> first(final List<Leaf> all, final Chapter chapter) {
        return all.stream().filter(l -> l.chapter() == chapter).findFirst();
    }

    private static Codex.GemPage cuts(final ResourceLocation gem, final Known known) {
        return Codex.pages(known.parts(), known.cuts()).stream().filter(p -> p.gem().equals(gem)).findFirst().orElse(new Codex.GemPage(gem, List.of(), 0));
    }

    /** "Red gem: 2 of 5". */
    static Component title(final Leaf leaf, final Known known) {
        if (leaf.of().isEmpty()) return leaf.chapter().title();
        if (leaf.chapter() == Chapter.GLYPHS) return Words.name("glyph", leaf.of().get());
        final Codex.GemPage g = cuts(leaf.of().get(), known);
        return Component.translatable("cantrip.codex.gem", Words.name("gem", g.gem()), g.cuts().size(), g.cuts().size() + g.unknown());
    }

    static Page page(final Leaf leaf, final Known known, final List<Curios.Worn> worn) {
        final List<List<Component>> rows = switch (leaf.chapter()) {
            case CUTS -> cuts(cuts(leaf.of().orElseThrow(), known), known);
            case GLYPHS -> StandPages.works(leaf.of().orElseThrow(), known);
            case WORN -> worn(worn);
        };
        if (rows.isEmpty()) rows.add(StandPages.line(StandPages.grey(Component.translatable("cantrip.workshop.glyph_nothing"))));
        return StandPages.page(title(leaf, known), List.of(), rows);
    }

    /** Each known cut of a gem type, and under it what each glyph does with it. */
    private static List<List<Component>> cuts(final Codex.GemPage page, final Known known) {
        final List<List<Component>> rows = new ArrayList<>();
        for (final Codex.Cut c : page.cuts()) {
            rows.add(StandPages.line(Words.name("spell", c.spell()).withStyle(ChatFormatting.AQUA)));
            if (c.glyphs().isEmpty()) rows.add(StandPages.line(Component.literal("  ").append(StandPages.grey(Component.translatable("cantrip.codex.no_glyph")))));
            for (final ResourceLocation glyph : c.glyphs()) {
                final Component name = Words.name("glyph", glyph);
                rows.add(StandPages.line(Component.literal("  ").append(known.pairs().of(c.spell(), glyph)
                        .<Component>map(p -> Component.translatable("cantrip.station.does", name, Words.pairLine(p))).orElse(name))));
            }
        }
        if (page.unknown() > 0) rows.add(StandPages.line(StandPages.grey(Component.translatable("cantrip.codex.unknown", page.unknown()))));
        return rows;
    }

    /** Each effect that something worn belongs to, whether it is whole, and what the pack says of each thing. */
    private static List<List<Component>> worn(final List<Curios.Worn> all) {
        final List<List<Component>> rows = new ArrayList<>();
        for (final Curios.Worn w : all) {
            rows.add(StandPages.line(StandWords.marked(w.whole() ? "✔" : "!", w.whole() ? ChatFormatting.GREEN : ChatFormatting.YELLOW, Words.worn(w))));
            for (final ResourceLocation id : w.sources()) rows.add(List.of(Component.literal("  ").append(Words.name("curio_source", id)), Words.curioLine(true, id)));
            for (final ResourceLocation id : w.results()) rows.add(List.of(Component.literal("  ").append(Words.name("curio_result", id)), Words.curioLine(false, id)));
        }
        if (rows.isEmpty()) rows.add(StandPages.line(StandPages.grey(Component.translatable("cantrip.station.nothing_worn"))));
        return rows;
    }

    /** What a chapter holds, for who looks at its bookmark. */
    static Page contents(final Chapter chapter, final Known known, final List<Curios.Worn> worn) {
        if (chapter == Chapter.WORN) return page(new Leaf(Chapter.WORN, Optional.empty()), known, worn);
        final List<List<Component>> rows = new ArrayList<>();
        for (final Leaf l : leaves(known.parts())) if (l.chapter() == chapter) rows.add(StandPages.line(title(l, known)));
        return StandPages.page(chapter.title(), List.of(), rows);
    }
}
