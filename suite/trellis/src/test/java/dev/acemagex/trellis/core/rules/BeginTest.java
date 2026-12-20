package dev.acemagex.trellis.core.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.trellis.FakeHost;
import dev.acemagex.trellis.TestData;
import dev.acemagex.trellis.core.data.TrellisReaders;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The begin check (the contract's "Beginning: the four seeds and the tier"). */
class BeginTest {

    private static String refused(final List<String> four, final int w, final int d) {
        return BeginCheck.check(four, w, d, TestData.data()).refused();
    }

    @Test
    void exactlyFourDifferentLoadedSpecies() {
        assertEquals("trellis.refuse.begin.four", refused(TestData.ids("dewcap", "glimmerbean", "hushmoss"), 12, 12));
        assertEquals("trellis.refuse.begin.four", refused(TestData.ids("dewcap", "glimmerbean", "hushmoss", "thimbleroot", "emberpod"), 12, 12));
        assertEquals("trellis.refuse.begin.different", refused(TestData.ids("dewcap", "dewcap", "dewcap", "dewcap"), 12, 12));
        assertEquals("trellis.refuse.begin.unknown", refused(TestData.ids("dewcap", "glimmerbean", "hushmoss", "nettle"), 12, 12));
    }

    @Test
    void theInteriorIsFourToTwentyFourASide() {
        final List<String> four = TestData.ids("dewcap", "glimmerbean", "thimbleroot", "hushmoss");
        assertEquals("trellis.refuse.begin.small", refused(four, 5, 12));
        assertEquals("trellis.refuse.begin.large", refused(four, 12, 27));
        assertTrue(BeginCheck.check(four, 6, 26, TestData.data()).ok());
    }

    @Test
    void theTierIsTheHighestSeedsAndItsRoundMustBeReachable() {
        final BeginCheck.Result r = BeginCheck.check(TestData.ids("emberpod", "dewcap", "glimmerbean", "thimbleroot"), 12, 12, TestData.data());
        assertTrue(r.ok());
        assertEquals(3, r.plan().tier());
        assertEquals(1 + 5 + 2 + 2, r.plan().combinedDifficulty());
        // tier 9 asks two rounds: Ashblossom with Glimmerbean, Brindlewort and Dewcap reaches Wyrdrose
        assertEquals(9, BeginCheck.check(TestData.ids("ashblossom", "glimmerbean", "brindlewort", "dewcap"), 12, 12, TestData.data()).plan().tier());
        // Ashblossom with three that reach only round 1 cannot
        assertEquals("trellis.refuse.begin.unreachable", refused(TestData.ids("ashblossom", "dewcap", "glimmerbean", "thimbleroot"), 12, 12));
        // four with no pair at all
        assertEquals("trellis.refuse.begin.unreachable", refused(TestData.ids("saltreed", "ghostcap", "owlclover", "bramblethorn"), 12, 12));
        // tier 11: three rounds
        assertEquals(3, BeginCheck.bestRound(TestData.ids("glimmerbean", "brindlewort", "ashblossom", "starglass"), TestData.data()));
    }

    @Test
    void aCrossbreedIsBroughtOnlyByWhoHasUnlockedIt() {
        final List<String> bred = TestData.ids("moonbell", "dewcap", "glimmerbean", "hushmoss");
        assertTrue(BeginCheck.locked(bred, Set.of(), TestData.data()));
        assertTrue(BeginCheck.locked(bred, Set.of(TestData.id("fernwhistle")), TestData.data()), "another's unlock is not its own");
        assertFalse(BeginCheck.locked(bred, Set.of(TestData.id("moonbell")), TestData.data()));
        assertFalse(BeginCheck.locked(TestData.ids("dewcap", "glimmerbean", "thimbleroot", "hushmoss"), Set.of(), TestData.data()), "no pair gives these");
    }

    @Test
    void theRowsQuickSpeciesLoadAndReachTheirRound() {
        final TrellisReaders.Loaded l = TrellisReaders.read(TestData.withQuick());
        assertEquals(List.of(), l.refused());
        assertEquals(List.of(), l.warnings());
        assertEquals(1, BeginCheck.check(List.of("trellis_test_quick:ash", "trellis_test_quick:bell", "trellis_test_quick:clover", "trellis_test_quick:dill"),
                12, 12, l.data()).plan().tier());
    }

    @Test
    void aTierWithNoFileIsRefused() {
        final TrellisReaders.Files f = TestData.files();
        f.tiers().remove(TestData.id("tier3"));
        final GardenData data = TrellisReaders.read(f).data();
        assertEquals("trellis.refuse.begin.no_tier",
                BeginCheck.check(TestData.ids("emberpod", "dewcap", "glimmerbean", "thimbleroot"), 12, 12, data).refused());
    }

    @Test
    void beginPlacesEveryTileAndStartsWithTheHandAndMana() {
        final FakeHost host = new FakeHost();
        final GardenSession.Begun b = GardenSession.begin(TestData.ids("dewcap", "glimmerbean", "thimbleroot", "hushmoss"), 12, 14, 9, TestData.data(), host);
        assertTrue(b.ok());
        assertEquals(12 * 14, host.board.size());
        assertEquals(12 * 14, host.placements.size(), "each tile once");
        assertEquals(10, b.session().mana());
        final GardenView v = host.views.get(0);
        assertEquals(4, v.hand().size());
        assertTrue(v.hand().stream().allMatch(s -> s.count() == 2 && !s.bred()));
        assertEquals(List.of(3, 4, 3), v.charges().stream().map(GardenView.Charges::cap).toList());
    }
}
