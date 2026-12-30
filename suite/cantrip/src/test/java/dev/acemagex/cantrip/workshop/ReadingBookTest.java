package dev.acemagex.cantrip.workshop;

import static dev.acemagex.cantrip.workshop.StandWordsTest.id;
import static dev.acemagex.cantrip.workshop.StandWordsTest.say;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.cantrip.engine.Curios;
import dev.acemagex.cantrip.staff.PartsValue;
import dev.acemagex.cantrip.station.StationView;
import dev.acemagex.cantrip.workshop.ReadingBook.Chapter;
import dev.acemagex.cantrip.workshop.ReadingBook.Leaf;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** The book on a reading stand: its leaves in order, and what each says to a reader who has found only some cuts. */
class ReadingBookTest {

    @SuppressWarnings("unused")
    private static final Object FIRST = StationView.TYPE;
    private static final Leaf GEM = new Leaf(Chapter.CUTS, Optional.of(id("red")));
    private static final Leaf GLYPH = new Leaf(Chapter.GLYPHS, Optional.of(id("l1")));
    private static final Leaf WORN = new Leaf(Chapter.WORN, Optional.empty());

    @Test
    void theLeavesAreCutsThenGlyphsThenWhatIsWorn() {
        final List<Leaf> all = ReadingBook.leaves(StandPagesTest.known(3).parts());
        assertEquals(List.of(GEM, GLYPH, WORN), all);
        assertEquals(Optional.of(GLYPH), ReadingBook.turned(all, GEM, 1));
        assertEquals(Optional.of(GEM), ReadingBook.turned(all, GLYPH, -1));
        assertEquals(Optional.empty(), ReadingBook.turned(all, GEM, -1), "before the first");
        assertEquals(Optional.empty(), ReadingBook.turned(all, WORN, 1), "after the last");
        assertEquals(Optional.of(GLYPH), ReadingBook.first(all, Chapter.GLYPHS));
    }

    @Test
    void aBookOfNothingHasStillItsLastLeaf() {
        final List<Leaf> all = ReadingBook.leaves(PartsValue.EMPTY);
        assertEquals(List.of(WORN), all);
        assertEquals(Optional.empty(), ReadingBook.first(all, Chapter.CUTS));
        assertTrue(ReadingBook.contents(Chapter.CUTS, new StandPages.Known(PartsValue.EMPTY, dev.acemagex.cantrip.staff.PairWords.EMPTY, java.util.Set.of()), List.of()).isEmpty());
    }

    @Test
    void aGemsLeafNamesOnlyTheCutsThatWereFound() {
        final StandPages.Known known = StandPagesTest.known(3, "c1");
        assertEquals("codex.gem(gem.t.red|1|3)", say(ReadingBook.title(GEM, known)));
        final List<String> said = StandPagesTest.rows(ReadingBook.page(GEM, known, List.of()));
        assertEquals("spell.t.c1", said.getFirst());
        assertTrue(said.get(1).startsWith("  does(glyph.t.l1|"), said.toString());
        assertEquals("codex.unknown(2)", said.getLast());
        assertEquals(3, said.size());
    }

    @Test
    void aGlyphsLeafNamesOnlyTheCutsThatWereFound() {
        final List<String> said = StandPagesTest.rows(ReadingBook.page(GLYPH, StandPagesTest.known(3, "c1"), List.of()));
        assertEquals("of(gem.t.red|3|3)", said.getFirst());
        assertTrue(said.get(1).startsWith("  does(spell.t.c1|"), said.toString());
        assertEquals("  codex.unknown(2)", said.getLast());
        assertEquals(3, said.size());
    }

    @Test
    void whatIsWornSaysWhichHalfIsMissing() {
        final StandPages.Known known = StandPagesTest.known(1);
        final List<String> said = StandPagesTest.rows(ReadingBook.page(WORN, known, List.of(new Curios.Worn(id("e1"), List.of(id("o1")), List.of(id("r1"))), new Curios.Worn(id("e2"), List.of(id("o2")), List.of()))));
        assertTrue(said.getFirst().startsWith("✔ "), said.toString());
        assertEquals(5, said.size(), "two effects and three things: " + said);
        assertTrue(said.get(3).startsWith("! "), said.toString());
        assertEquals(List.of("nothing_worn"), StandPagesTest.rows(ReadingBook.page(WORN, known, List.of())));
    }

    @Test
    void aBookmarkListsItsChapter() {
        final StandPages.Known known = StandPagesTest.known(3, "c1");
        assertEquals(List.of("codex.gem(gem.t.red|1|3)"), StandPagesTest.rows(ReadingBook.contents(Chapter.CUTS, known, List.of())));
        assertEquals(List.of("glyph.t.l1"), StandPagesTest.rows(ReadingBook.contents(Chapter.GLYPHS, known, List.of())));
        assertEquals(List.of("nothing_worn"), StandPagesTest.rows(ReadingBook.contents(Chapter.WORN, known, List.of())));
    }
}
