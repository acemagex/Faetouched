package dev.acemagex.cantrip.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.cantrip.TestEnv;
import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.cantrip.engine.Bonus;
import dev.acemagex.cantrip.staff.MadeParts;
import dev.acemagex.cantrip.staff.PairWords;
import dev.acemagex.cantrip.staff.PartsValue;
import dev.acemagex.cantrip.station.Pages.Kind;
import dev.acemagex.cantrip.station.Pages.Page;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** A recipe viewer's pages over the slice: which there are, what each says, and what is only counted. */
class PagesTest {

    private static final Definitions DEFS = TestEnv.slice().definitions();
    private static final Pages.Sent SENT = new Pages.Sent(PartsValue.of(DEFS), PairWords.of(DEFS), MadeParts.of(DEFS));

    private static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath("cantrip_test", path);
    }

    private static Page page(final Kind kind, final String path) {
        return Pages.all(SENT).stream().filter(p -> p.kind() == kind && p.of().equals(id(path))).findFirst().orElseThrow();
    }

    private static List<String> says(final Page p, final Pages.Sent sent, final String... known) {
        return Pages.lines(p, sent, Arrays.stream(known).map(PagesTest::id).collect(Collectors.toSet())).stream().map(l -> "  ".repeat(l.depth()) + say(l.text())).toList();
    }

    /** A text as its keys and what fills them, for no mod's language file is read here. */
    private static String say(final Component c) {
        final StringBuilder b = new StringBuilder();
        if (c.getContents() instanceof TranslatableContents t) {
            b.append(t.getKey().replaceFirst("^cantrip[.]", ""));
            if (t.getArgs().length > 0) b.append('(').append(Arrays.stream(t.getArgs()).map(a -> a instanceof Component x ? say(x) : String.valueOf(a)).collect(Collectors.joining("|"))).append(')');
        } else if (c.getContents() instanceof PlainTextContents p) {
            b.append(p.text());
        }
        c.getSiblings().forEach(s -> b.append(say(s)));
        return b.toString();
    }

    @Test
    void thereIsAPageForEachPartWhoeverReads() {
        final Map<Kind, List<String>> all = Pages.all(SENT).stream().collect(Collectors.groupingBy(Page::kind, TreeMap::new, Collectors.mapping(p -> p.of().getPath(), Collectors.toList())));
        assertEquals(Map.of(Kind.CUT, List.of("s1", "s7", "s2", "s9", "s3", "s8", "s4", "s6", "s5"), Kind.FRAME, List.of("f1", "f2"), Kind.WOOD, List.of("w1", "w2"),
                Kind.ENCHANTMENT, List.of("n1", "n2", "n3"), Kind.GLYPH, List.of("l1", "l2", "l3", "l4", "l5", "l6")), all, "a gem type's cuts together, the lightest first");
        assertEquals(List.of(), Pages.all(new Pages.Sent(PartsValue.EMPTY, PairWords.EMPTY, MadeParts.EMPTY)));
        assertEquals(List.of(ResourceLocation.parse("minecraft:amethyst_shard")), page(Kind.CUT, "s1").from().orElseThrow().ids(), "its gem type uncut");
        assertEquals(2, page(Kind.WOOD, "w1").from().orElseThrow().ids().size(), "its logs");
        assertEquals(Optional.empty(), page(Kind.FRAME, "f1").from(), "a frame is no wood's");
    }

    @Test
    void aCutNotKnownIsNeverNamed() {
        for (final Page p : Pages.all(SENT)) {
            final String text = String.join(" ", says(p, SENT));
            assertFalse(text.contains("spell."), p + " names a cut to one who knows none: " + text);
        }
        assertEquals(List.of("page.not_found"), says(page(Kind.CUT, "s7"), SENT, "s1", "s2", "s3", "s4", "s5", "s6", "s8"));
        assertFalse(Pages.named(page(Kind.CUT, "s7"), Set.of(id("s1"))));
        assertTrue(Pages.named(page(Kind.CUT, "s7"), Set.of(id("s7"))));
        assertTrue(Pages.named(page(Kind.WOOD, "w1"), Set.of()), "only a cut is found");
    }

    @Test
    void aPagesOwnNameDoesNotGiveItsCutAway() {
        final List<Page> all = Pages.all(SENT);
        assertEquals(all.size(), all.stream().map(Pages::path).distinct().count(), "each has its own");
        all.stream().filter(p -> p.kind() == Kind.CUT).forEach(p -> {
            assertFalse(Pages.path(p).contains(p.of().getPath()), Pages.path(p));
            assertFalse(Pages.path(p).contains(p.of().getNamespace()), Pages.path(p));
        });
        assertEquals("cut/08812830-58e1-3aac-a809-291d1ea2e9de", Pages.path(page(Kind.CUT, "s1")), "a viewer keeps favourites by it, so it may not change");
        assertEquals("wood/cantrip_test/w1", Pages.path(page(Kind.WOOD, "w1")));
    }

    @Test
    void aKnownCutSaysItsTagsItsNumbersAndWhatEachGlyphDoes() {
        final List<String> s1 = says(page(Kind.CUT, "s1"), SENT, "s1");
        assertEquals(List.of("spell.cantrip_test.s1",
                "tag.cantrip_test.sorcery, tag.cantrip.projectile, tag.cantrip.fire",
                "station.number(stat.cantrip.damage|6), station.number(stat.cantrip.num_projectiles|1), station.number(stat.cantrip.range|32), station.number(stat.cantrip.max_charges|12), "
                        + "station.number(stat.cantrip.recovery|10), station.number(stat.cantrip.speed|1.5)",
                "glyph.cantrip_test.l1", "  words.change(-2|stat.cantrip.damage)", "  words.change(+2|stat.cantrip.num_projectiles)", "  words.setting(setting.spread|8)"), s1.subList(0, 7));
        assertEquals(List.of("glyph.cantrip_test.l1", "glyph.cantrip_test.l2", "glyph.cantrip_test.l4", "glyph.cantrip_test.l5"), s1.stream().filter(l -> l.startsWith("glyph.")).toList(),
                "each glyph that does something with it, and no other");
        assertEquals("codex.no_glyph", says(page(Kind.CUT, "s7"), SENT, "s7").get(3), "it has none");
    }

    @Test
    void aGlyphCountsEveryCutAndNamesTheKnown() {
        assertEquals(List.of("glyph.cantrip_test.l1",
                "station.of(gem.cantrip_test.j1|1|2)", "  station.does(spell.cantrip_test.s1|words.change(-2|stat.cantrip.damage); words.change(+2|stat.cantrip.num_projectiles); words.setting(setting.spread|8))",
                "station.of(gem.cantrip_test.j3|1|2)", "  station.not_found",
                "station.of(gem.cantrip_test.j5|1|2)", "  station.not_found"), says(page(Kind.GLYPH, "l1"), SENT, "s1"));
        final Pages.Sent alone = new Pages.Sent(new PartsValue(SENT.parts().spells(), SENT.parts().gems(), SENT.parts().glyphs(), Set.of()), PairWords.EMPTY, SENT.made());
        assertEquals(List.of("glyph.cantrip_test.l1", "page.no_cut"), says(page(Kind.GLYPH, "l1"), alone, "s1"));
    }

    @Test
    void aFrameAndAWoodSayWhatTheyGive() {
        assertEquals(List.of("wood.cantrip_test.w1", "words.bonus(tag.cantrip.fire|words.change(+25%|stat.cantrip.damage))", "words.bonus(tag.cantrip.ice|words.change(+1|stat.cantrip.radius))"),
                says(page(Kind.WOOD, "w1"), SENT));
        assertEquals("page.resists(tag.cantrip.fire 20%)", says(page(Kind.WOOD, "w2"), SENT).get(3));
        assertEquals(List.of("frame.cantrip_test.f1", "words.bonus(tag.cantrip_test.sorcery|words.change(+50%|stat.cantrip.damage))",
                "words.bonus(tag.cantrip_test.sorcery|words.change(+25%|stat.cantrip.range))"), says(page(Kind.FRAME, "f1"), SENT));
        final ResourceLocation fire = ResourceLocation.parse("cantrip:fire");
        final MadeParts made = new MadeParts(new TreeMap<>(), new TreeMap<>(Map.of(
                id("weak"), new MadeParts.Part(Optional.empty(), List.of(), new TreeMap<>(Map.of(fire, -25, ResourceLocation.parse("cantrip:ice"), 10))),
                id("idle"), new MadeParts.Part(Optional.empty(), List.of(), new TreeMap<>(Map.of(fire, 0))))), new TreeMap<>(), new TreeMap<>());
        final Pages.Sent sent = new Pages.Sent(PartsValue.EMPTY, PairWords.EMPTY, made);
        assertEquals(List.of("frame.cantrip_test.weak", "page.resists(tag.cantrip.ice 10%)", "page.weak(tag.cantrip.fire 25%)"), says(new Page(Kind.FRAME, id("weak"), Optional.empty()), sent));
        assertEquals(List.of("frame.cantrip_test.idle", "page.nothing"), says(new Page(Kind.FRAME, id("idle"), Optional.empty()), sent));
    }

    @Test
    void aBonusForOneCutNamesItOnlyToWhoKnowsIt() {
        final ResourceLocation damage = ResourceLocation.parse("cantrip:damage");
        final MadeParts made = new MadeParts(new TreeMap<>(), new TreeMap<>(Map.of(id("for_one"), new MadeParts.Part(Optional.empty(), List.of(
                new MadeParts.Gives(Bonus.Scope.SPELL, Optional.of(id("s1")), damage, 0, 3, false), new MadeParts.Gives(Bonus.Scope.GLOBAL, Optional.empty(), damage, 10, 0, true)), new TreeMap<>()))),
                new TreeMap<>(), new TreeMap<>());
        final Pages.Sent sent = new Pages.Sent(SENT.parts(), SENT.pairs(), made);
        final Page p = new Page(Kind.FRAME, id("for_one"), Optional.empty());
        final String every = "words.bonus(words.every_spell|words.varies(stat.cantrip.damage))";
        assertEquals(List.of("frame.cantrip_test.for_one", "words.bonus(station.not_found|words.change(+3|stat.cantrip.damage))", every), says(p, sent, "s2"));
        assertEquals(List.of("frame.cantrip_test.for_one", "words.bonus(spell.cantrip_test.s1|words.change(+3|stat.cantrip.damage))", every), says(p, sent, "s1"));
    }

    @Test
    void anEnchantmentSaysWhatABreakDoesAndHowOften() {
        assertEquals(List.of("enchantment.cantrip_test.n1", "page.on_break", "  piece.cantrip.damage"), says(page(Kind.ENCHANTMENT, "n1"), SENT));
        assertEquals(List.of("enchantment.cantrip_test.n2", "page.on_break", "  piece.cantrip.self", "  piece.cantrip.ward", "page.once_in(5)"), says(page(Kind.ENCHANTMENT, "n2"), SENT));
        final MadeParts made = new MadeParts(new TreeMap<>(), new TreeMap<>(), new TreeMap<>(), new TreeMap<>(Map.of(id("chill"), new MadeParts.Enchantment(30, List.of(id("cold")), List.of()))));
        assertEquals(List.of("enchantment.cantrip_test.chill", "page.on_break", "  words.leaves(status.cantrip_test.cold)", "page.once_in(1.5)"),
                says(new Page(Kind.ENCHANTMENT, id("chill"), Optional.empty()), new Pages.Sent(PartsValue.EMPTY, PairWords.EMPTY, made)));
    }
}
