package dev.acemagex.cantrip.workshop;

import static dev.acemagex.cantrip.workshop.StandWordsTest.face;
import static dev.acemagex.cantrip.workshop.StandWordsTest.id;
import static dev.acemagex.cantrip.workshop.StandWordsTest.say;
import static dev.acemagex.cantrip.workshop.StandWordsTest.staff;
import static dev.acemagex.cantrip.workshop.StandWordsTest.stats;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.data.Look;
import dev.acemagex.cantrip.engine.Bonus;
import dev.acemagex.cantrip.engine.ResolvedSpell.Design;
import dev.acemagex.cantrip.staff.MadeParts;
import dev.acemagex.cantrip.staff.PairWords;
import dev.acemagex.cantrip.staff.PartsValue;
import dev.acemagex.cantrip.station.StationView;
import dev.acemagex.cantrip.workshop.StandWords.Against;
import dev.acemagex.helve.api.Page;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The page of a part: every number in columns, and a glyph's list that names only what its reader has found. */
class StandPagesTest {

    @SuppressWarnings("unused")
    private static final Object FIRST = StationView.TYPE;
    private static final StandPages.Known NOTHING = new StandPages.Known(PartsValue.EMPTY, PairWords.EMPTY, Set.of());

    private static List<String> rows(final Page page) {
        return page.rows().stream().map(StandPagesTest::cells).toList();
    }

    private static String cells(final List<Component> row) {
        return row.stream().map(StandWordsTest::say).collect(Collectors.joining(" = "));
    }

    /** One gem type with so many cuts, c0 and on, and the glyph l1 that works with each. */
    private static StandPages.Known known(final int cuts, final String... found) {
        final SortedMap<ResourceLocation, PartsValue.Spell> spells = new TreeMap<>();
        final Map<String, PairWords.Pair> pairs = new HashMap<>();
        for (int i = 0; i < cuts; i++) {
            spells.put(id("c" + i), new PartsValue.Spell(1, Optional.of(id("red")), 1, Look.NONE));
            pairs.put("t:c" + i + "|t:l1", new PairWords.Pair(id("c" + i + "_l1"), List.of(new PairWords.Change(id("damage"), 0, i + 1, false)), List.of(), List.of(), List.of(), List.of(), List.of(), false));
        }
        final SortedMap<ResourceLocation, PartsValue.Gem> gems = new TreeMap<>(Map.of(id("red"), new PartsValue.Gem(new Defs.Things(List.of(id("raw")), Optional.empty()), id("cut"), 0)));
        final Set<ResourceLocation> of = new HashSet<>();
        for (final String s : found) of.add(id(s));
        return new StandPages.Known(new PartsValue(spells, gems, new TreeSet<>(Set.of(id("l1"))), pairs.keySet()), new PairWords(pairs), of);
    }

    @Test
    void everyNumberStandsBesideThoseItIsComparedWith() {
        final StationView.Staff here = staff(face("s1", "l1", Design.DESIGNED, stats("7", "12")));
        final StationView.Staff other = staff(face("s1", "", Design.NO_GLYPH, stats("8", "10")));
        final StationView.If then = new StationView.If(StationView.Would.SLEEPS, stats("9", "12"));
        final StationView.Considered gem = new StationView.Considered(id("s2"), List.of(then, then, then, then));
        final Page all = StandPages.face(0, here, false, Optional.of(gem), Optional.of(new Against(other, false)), NOTHING);
        assertEquals(" = now = with_gem(spell.t.s2) = the_stand", cells(all.heads()));
        assertTrue(rows(all).contains("stat.cantrip.damage = 7 = 9 (+2) = 8 (+1)"), rows(all).toString());
        assertTrue(rows(all).contains("stat.cantrip.range = 12 = 12 = 10 (-2)"), rows(all).toString());

        final Page alone = StandPages.face(0, here, false, Optional.empty(), Optional.empty(), NOTHING);
        assertTrue(alone.heads().isEmpty(), "one column needs no head");
        assertEquals(List.of("✔ works(glyph.t.l1)", "stat.cantrip.damage = 7", "stat.cantrip.range = 12"), rows(alone).subList(0, 3));
    }

    /** A face of nothing beside one with numbers: those are shown, with nothing to differ from. */
    @Test
    void anEmptyFaceShowsWhatItIsComparedWith() {
        final Page p = StandPages.face(0, staff(), false, Optional.empty(), Optional.of(new Against(staff(face("s1", "", Design.NO_GLYPH, stats("8", "10"))), true)), NOTHING);
        assertEquals(List.of("stat.cantrip.damage = 8", "stat.cantrip.range = 10"), rows(p));
        assertEquals(" = the_hand", cells(p.heads()), "numbers that are not its own say whose they are");
        assertEquals(List.of("no_glyph"), rows(StandPages.face(0, staff(), false, Optional.empty(), Optional.empty(), NOTHING)));
    }

    @Test
    void aGlyphsListNamesOnlyTheCutsThatWereFound() {
        final Page p = StandPages.face(1, staff(face("c2", "", Design.NO_GLYPH, Map.of()), face("", "l1", Design.NO_GLYPH, Map.of())), false, Optional.empty(), Optional.empty(), known(3, "c1"));
        final String said = String.join(" / ", rows(p));
        assertTrue(said.contains("own_gems(glyph.t.l1|✔ 1)"), said);
        assertTrue(said.contains("of(gem.t.red|3|3)"), said);
        assertTrue(said.contains("does(spell.t.c1|"), said);
        assertTrue(said.contains("codex.unknown(2)"), said);
        assertTrue(!said.contains("spell.t.c0") && !said.contains("spell.t.c2"), "a cut not found is named: " + said);
    }

    @Test
    void aListLongerThanAPageSaysHowMuchIsMissing() {
        final String[] all = new String[200];
        for (int i = 0; i < all.length; i++) all[i] = "c" + i;
        final Page p = StandPages.face(0, staff(face("", "l1", Design.NO_GLYPH, Map.of())), false, Optional.empty(), Optional.empty(), known(200, all));
        assertEquals(Page.MAX_ROWS, p.rows().size());
        assertEquals("more(76)", say(p.rows().getLast().getFirst()), "3 lines before 200 cuts, 127 of them all shown");
    }

    @Test
    void aGlyphThatNothingIsDesignedForWaitsAllTheSame() {
        assertEquals(List.of("○ waits(glyph.t.l9)"), rows(StandPages.face(0, staff(face("", "l9", Design.NO_GLYPH, Map.of())), false, Optional.empty(), Optional.empty(), NOTHING)));
    }

    /** With no numbers of its own a face has no "now", so nothing may look like a difference to it. */
    @Test
    void numbersOfOthersAreNotComparedWithEachOther() {
        final StationView.If then = new StationView.If(StationView.Would.PLAIN, stats("9", "12"));
        final StationView.Considered gem = new StationView.Considered(id("s2"), List.of(then, then, then, then));
        final Page p = StandPages.face(0, staff(), false, Optional.of(gem), Optional.of(new Against(staff(face("s1", "", Design.NO_GLYPH, stats("8", "10"))), false)), NOTHING);
        assertTrue(rows(p).contains("stat.cantrip.damage = 9 = 8"), rows(p).toString());
    }

    @Test
    void aBonusForACutThatIsNotFoundDoesNotNameIt() {
        final StationView.Reached one = new StationView.Reached(true, Bonus.Scope.SPELL, Optional.of(id("c0")), id("damage"), 0, 3, false, 1);
        final StationView.Staff s = new StationView.Staff(false, Optional.empty(), Optional.of(id("w1")), Optional.empty(), staff().faces(), List.of(one));
        final Optional<MadeParts.Part> made = Optional.of(new MadeParts.Part(Optional.empty(), List.of(), new TreeMap<>(Map.of(id("fire"), 20))));
        final List<String> found = rows(StandPages.shaft(Component.literal("Staff"), s, made, known(1, "c0")));
        final List<String> not = rows(StandPages.shaft(Component.literal("Staff"), s, made, known(1)));
        assertTrue(found.get(1).contains("spell.t.c0"), found.toString());
        assertTrue(not.get(1).contains("not_found") && !not.toString().contains("c0"), not.toString());
        assertEquals("page.resists(tag.t.fire 20%)", not.getLast(), "what a wood resists is something it gives");
    }

    @Test
    void aGemThatCantBeReadSaysSo() {
        assertEquals(List.of("strange"), rows(StandPages.face(0, staff(), true, Optional.empty(), Optional.empty(), NOTHING)));
    }
}
