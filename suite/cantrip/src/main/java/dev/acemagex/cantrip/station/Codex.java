package dev.acemagex.cantrip.station;

import dev.acemagex.cantrip.staff.PartsValue;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * What the codex and a glyph's list say [contract 3.8], from the parts and the cuts a player knows. A cut they do not know is
 * counted and never named: the list says what carving commits to without giving a dungeon's find away. Names no game.
 */
public final class Codex {

    private Codex() {
    }

    /**
     * A gem type in a glyph's list.
     *
     * @param cuts the cuts of it the glyph works with, the lightest first; empty for one the player does not know
     * @param of   how many cuts the gem type has in all
     */
    public record GlyphLine(ResourceLocation gem, List<Optional<ResourceLocation>> cuts, int of) {
        public int works() {
            return cuts.size();
        }
    }

    /** Every gem type a glyph works with, learned or not ("148 - A", the author, 2026-12-16), in the order of their IDs. */
    public static List<GlyphLine> glyph(final PartsValue parts, final Set<ResourceLocation> known, final ResourceLocation glyph) {
        final List<GlyphLine> out = new ArrayList<>();
        for (final ResourceLocation gem : parts.gems().keySet()) {
            final List<ResourceLocation> cuts = parts.cuts(gem);
            final List<Optional<ResourceLocation>> works = cuts.stream().filter(s -> parts.designed(s, glyph)).map(s -> Optional.of(s).filter(known::contains)).toList();
            if (!works.isEmpty()) out.add(new GlyphLine(gem, works, cuts.size()));
        }
        return List.copyOf(out);
    }

    /** A known cut, and the glyphs that have a design for it. */
    public record Cut(ResourceLocation spell, List<ResourceLocation> glyphs) { }

    /** @param unknown how many of its cuts the player does not know */
    public record GemPage(ResourceLocation gem, List<Cut> cuts, int unknown) { }

    /** The codex: a page for each gem type that has cuts, known or not, in the order of their IDs. */
    public static List<GemPage> pages(final PartsValue parts, final Set<ResourceLocation> known) {
        final List<GemPage> out = new ArrayList<>();
        for (final Map.Entry<ResourceLocation, PartsValue.Gem> g : parts.gems().entrySet()) {
            final List<ResourceLocation> cuts = parts.cuts(g.getKey());
            if (cuts.isEmpty()) continue;
            final List<Cut> mine = cuts.stream().filter(known::contains).map(s -> new Cut(s, parts.glyphs().stream().filter(x -> parts.designed(s, x)).toList())).toList();
            out.add(new GemPage(g.getKey(), mine, cuts.size() - mine.size()));
        }
        return List.copyOf(out);
    }
}
