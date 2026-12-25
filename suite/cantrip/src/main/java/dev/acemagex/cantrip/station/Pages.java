package dev.acemagex.cantrip.station;

import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.engine.Bonus;
import dev.acemagex.cantrip.staff.MadeParts;
import dev.acemagex.cantrip.staff.PairWords;
import dev.acemagex.cantrip.staff.PartsValue;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

/**
 * A recipe viewer's pages: one for each cut, frame, wood, enchantment and glyph. Names no recipe viewer. Which pages there are
 * is the files' to say; what one says depends on the cuts its reader knows, so that is asked each time it is opened. A cut they
 * do not know is counted and never named, as in {@link Codex}.
 */
public final class Pages {

    private Pages() {
    }

    public enum Kind { CUT, FRAME, WOOD, ENCHANTMENT, GLYPH }

    /** @param of   the spell, frame, wood, enchantment or glyph it is of
     *  @param from what is worked: the gem type's raw gems, the wood's logs; none where that is a staff */
    public record Page(Kind kind, ResourceLocation of, Optional<Defs.Things> from) { }

    /** What a client was sent of the pack's parts. */
    public record Sent(PartsValue parts, PairWords pairs, MadeParts made) { }

    /** How a line is meant: what the page or a part of it is of, what works, plain words, what is not there. */
    public enum Tone { HEAD, GOOD, PLAIN, DIM }

    /** @param depth how many steps it stands in */
    public record Line(Component text, int depth, Tone tone) { }

    /** Every page, each gem type's cuts together and the lightest first. */
    public static List<Page> all(final Sent sent) {
        final List<Page> out = new ArrayList<>();
        sent.parts().gems().forEach((gem, g) -> sent.parts().cuts(gem).forEach(s -> out.add(new Page(Kind.CUT, s, Optional.of(g.raw())))));
        sent.made().frames().forEach((id, p) -> out.add(new Page(Kind.FRAME, id, p.logs())));
        sent.made().woods().forEach((id, p) -> out.add(new Page(Kind.WOOD, id, p.logs())));
        sent.made().enchantments().keySet().forEach(id -> out.add(new Page(Kind.ENCHANTMENT, id, Optional.empty())));
        sent.parts().glyphs().forEach(id -> out.add(new Page(Kind.GLYPH, id, Optional.empty())));
        return List.copyOf(out);
    }

    /**
     * The page's own name for a viewer, which may show it to anyone (EMI does in a tooltip, on its reader's setting): a cut's is
     * made from its spell's ID and does not say it. The same in every game, for a viewer keeps its reader's favourites by it.
     */
    public static String path(final Page p) {
        final String of = p.kind() == Kind.CUT ? UUID.nameUUIDFromBytes(p.of().toString().getBytes(StandardCharsets.UTF_8)).toString() : p.of().getNamespace() + "/" + p.of().getPath();
        return p.kind().name().toLowerCase(Locale.ROOT) + "/" + of;
    }

    /** Whether the page may name what it is of. */
    public static boolean named(final Page p, final Set<ResourceLocation> known) {
        return p.kind() != Kind.CUT || known.contains(p.of());
    }

    /** What the page says to one who knows these cuts. */
    public static List<Line> lines(final Page p, final Sent sent, final Set<ResourceLocation> known) {
        final List<Line> out = new ArrayList<>();
        if (!named(p, known)) {
            out.add(new Line(Component.translatable("cantrip.page.not_found"), 0, Tone.DIM));
            return out;
        }
        out.add(new Line(Words.name(switch (p.kind()) {
            case CUT -> "spell";
            case FRAME -> "frame";
            case WOOD -> "wood";
            case ENCHANTMENT -> "enchantment";
            case GLYPH -> "glyph";
        }, p.of()), 0, Tone.HEAD));
        switch (p.kind()) {
            case CUT -> cut(out, sent, p.of());
            case FRAME -> part(out, sent, known, sent.made().frames().get(p.of()));
            case WOOD -> part(out, sent, known, sent.made().woods().get(p.of()));
            case ENCHANTMENT -> enchantment(out, p.of(), sent.made().enchantments().get(p.of()));
            case GLYPH -> {
                final List<Line> cuts = glyph(sent.parts(), sent.pairs(), known, p.of());
                out.addAll(cuts.isEmpty() ? List.of(new Line(Component.translatable("cantrip.page.no_cut"), 0, Tone.DIM)) : cuts);
            }
        }
        return out;
    }

    /** A glyph's list, at the workstation too: each gem type it works with, then what it does with each cut the reader knows. */
    public static List<Line> glyph(final PartsValue parts, final PairWords words, final Set<ResourceLocation> known, final ResourceLocation glyph) {
        final List<Line> out = new ArrayList<>();
        for (final Codex.GlyphLine l : Codex.glyph(parts, known, glyph)) {
            out.add(new Line(Component.translatable("cantrip.station.of", Words.name("gem", l.gem()), l.works(), l.of()), 0, Tone.GOOD));
            for (final Optional<ResourceLocation> cut : l.cuts()) {
                out.add(cut.map(s -> new Line(Component.translatable("cantrip.station.does", Words.name("spell", s), Words.joined(words.of(s, glyph).map(Words::pair).orElse(List.of()), "; ")), 1, Tone.PLAIN))
                        .orElseGet(() -> new Line(Component.translatable("cantrip.station.not_found"), 1, Tone.DIM)));
            }
        }
        return out;
    }

    private static void cut(final List<Line> out, final Sent sent, final ResourceLocation spell) {
        final MadeParts.Cut c = sent.made().cuts().get(spell);
        if (c != null) {
            out.add(new Line(Words.all("tag", c.tags()), 0, Tone.PLAIN));
            out.add(new Line(Words.joined(c.stats().keySet().stream().sorted(Words.STATS).map(s -> (Component) Component.translatable("cantrip.station.number", Words.stat(s), c.stats().get(s))).toList(), ", "),
                    0, Tone.PLAIN));
        }
        final List<ResourceLocation> glyphs = sent.parts().glyphs().stream().filter(g -> sent.parts().designed(spell, g)).toList();
        if (glyphs.isEmpty()) out.add(new Line(Component.translatable("cantrip.codex.no_glyph"), 0, Tone.DIM));
        for (final ResourceLocation g : glyphs) {
            out.add(new Line(Words.name("glyph", g), 0, Tone.GOOD));
            sent.pairs().of(spell, g).ifPresent(x -> Words.pair(x).forEach(line -> out.add(new Line(line, 1, Tone.PLAIN))));
        }
    }

    private static void part(final List<Line> out, final Sent sent, final Set<ResourceLocation> known, final MadeParts.Part p) {
        if (p == null) return;
        p.gives().forEach(g -> out.add(new Line(Words.bonus(g, g.scope() == Bonus.Scope.SPELL && g.of().filter(s -> sent.parts().cut(s).isPresent() && !known.contains(s)).isPresent()), 0, Tone.PLAIN)));
        resists(p, true).ifPresent(l -> out.add(new Line(Component.translatable("cantrip.page.resists", l), 0, Tone.PLAIN)));
        resists(p, false).ifPresent(l -> out.add(new Line(Component.translatable("cantrip.page.weak", l), 0, Tone.PLAIN)));
        if (out.size() == 1) out.add(new Line(Component.translatable("cantrip.page.nothing"), 0, Tone.DIM));
    }

    /** "Fire 50%, Ice 25%", of what it resists or of what it is weak to. */
    private static Optional<MutableComponent> resists(final MadeParts.Part p, final boolean more) {
        final List<Component> all = p.resists().entrySet().stream().filter(e -> more ? e.getValue() > 0 : e.getValue() < 0)
                .map(e -> (Component) Component.empty().append(Words.name("tag", e.getKey())).append(" " + Math.abs(e.getValue()) + "%")).toList();
        return all.isEmpty() ? Optional.empty() : Optional.of(Words.joined(all, ", "));
    }

    private static void enchantment(final List<Line> out, final ResourceLocation id, final MadeParts.Enchantment e) {
        if (e == null) return;
        out.add(new Line(Component.translatable("cantrip.page.on_break"), 0, Tone.GOOD));
        Words.enchantment(id, e).forEach(l -> out.add(new Line(l, 1, Tone.PLAIN)));
        if (e.cooldown() > 0) out.add(new Line(Component.translatable("cantrip.page.once_in", Words.seconds(e.cooldown())), 0, Tone.DIM));
    }
}
