package dev.acemagex.cantrip.workshop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.cantrip.workshop.CutArc.Mark;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The arc over a cutting block: every cut a player knows is on it once, and the ends turn pages only when they must. */
class CutArcTest {

    private static List<ResourceLocation> cuts(final int n) {
        return IntStream.range(0, n).mapToObj(i -> ResourceLocation.fromNamespaceAndPath("t", "s" + i)).toList();
    }

    @Test
    void aFewStandBesideEachOtherWithNoPages() {
        for (int known = 0; known <= CutArc.MOST; known++) for (final int unknown : new int[] {0, 3}) {
            if (known + (unknown > 0 ? 1 : 0) > CutArc.MOST) continue;
            final CutArc a = CutArc.of(cuts(known), unknown, 0);
            final List<Optional<Mark>> want = new ArrayList<>();
            cuts(known).forEach(s -> want.add(Optional.of(new Mark.Cut(s))));
            if (unknown > 0) want.add(Optional.of(new Mark.Unknown(3)));
            assertEquals(want, a.marks());
            assertEquals(1, a.pages());
        }
    }

    @Test
    void moreThanFitArePagedAndNoneIsLost() {
        for (int known = CutArc.MOST; known < 30; known++) for (final int unknown : new int[] {0, 4}) {
            if (known + (unknown > 0 ? 1 : 0) <= CutArc.MOST) continue;
            final List<ResourceLocation> seen = new ArrayList<>();
            int more = 0;
            int page = 0;
            final int pages = CutArc.of(cuts(known), unknown, 0).pages();
            for (int turn = 0; turn < pages; turn++) {
                final CutArc a = CutArc.of(cuts(known), unknown, page);
                assertEquals(CutArc.MOST, a.marks().size(), "the ends keep their places");
                assertEquals(page, a.page());
                for (final Optional<Mark> m : a.marks()) {
                    if (m.isPresent() && m.get() instanceof Mark.Cut c) seen.add(c.spell());
                    if (m.isPresent() && m.get() instanceof Mark.Unknown u) more += u.count();
                }
                final Mark.Turn on = (Mark.Turn) a.marks().getLast().orElseThrow();
                assertEquals(new Mark.Turn(page), CutArc.of(cuts(known), unknown, on.to()).marks().getFirst().orElseThrow(), "the left end leads back");
                page = on.to();
            }
            assertEquals(0, page, "the right end comes round");
            assertEquals(cuts(known), seen);
            assertEquals(unknown, more);
        }
    }

    @Test
    void aPageThatIsGoneBecomesTheLast() {
        final CutArc a = CutArc.of(cuts(11), 0, 9);
        assertEquals(a.pages() - 1, a.page());
        assertTrue(a.marks().stream().flatMap(Optional::stream).anyMatch(m -> m instanceof Mark.Cut), "a last page with nothing on it");
        assertEquals(0, CutArc.of(cuts(3), 0, 2).page());
    }

    @Test
    void theArcIsEvenRoundItsMiddle() {
        for (final int n : new int[] {1, 2, 5, 7}) {
            final CutArc a = CutArc.of(cuts(n), 0, 0);
            for (int i = 0; i < n; i++) assertEquals(-a.from(n - 1 - i), a.from(i), 1.0E-9);
        }
    }
}
