package dev.acemagex.trellis.core.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.trellis.core.rules.GardenAct.Buy;
import dev.acemagex.trellis.core.rules.GardenView.Seeds;
import dev.acemagex.trellis.core.rules.Kinds.Mode;
import dev.acemagex.trellis.core.rules.Kinds.Purchase;
import dev.acemagex.trellis.core.rules.Rings.Offer;
import dev.acemagex.trellis.core.rules.Rings.SeedChoice;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** What the two rings offer, in which order, and what is grey. */
class RingsTest {

    private static final List<Seeds> HAND = List.of(new Seeds("mypack:moonbell", false, 0, 1), new Seeds("mypack:dewcap", true, 1, 2),
            new Seeds("mypack:dewcap", true, 2, 1), new Seeds("mypack:dewcap", false, 0, 4));

    private static List<String> said(final List<SeedChoice> ring) {
        return ring.stream().map(c -> (c.bred() ? "bred " : "") + c.species() + " x" + c.left() + (c.middle() ? " middle" : "")).toList();
    }

    @Test
    void eachKindIsOneChoiceBroughtOnesFirst() {
        assertEquals(List.of("mypack:dewcap x4", "mypack:moonbell x1", "bred mypack:dewcap x3"), said(Rings.seeds(HAND, null)), "whichever rounds a kind was bred in, and no middle before the first planting");
        assertEquals(List.of(), Rings.seeds(List.of(), "mypack:dewcap"));
    }

    @Test
    void theKindPlantedLastLiesInTheMiddleAndABredOneNever() {
        assertEquals(List.of("mypack:dewcap x4 middle", "mypack:moonbell x1", "bred mypack:dewcap x3"), said(Rings.seeds(HAND, "mypack:dewcap")));
        assertTrue(Rings.seeds(HAND, "mypack:gone").stream().noneMatch(SeedChoice::middle), "none is left of it");
        assertTrue(Rings.seeds(List.of(new Seeds("mypack:elder", true, 1, 1)), "mypack:elder").stream().noneMatch(SeedChoice::middle), "only a bred one is left");
    }

    @Test
    void anOpenRingKeepsItsChoicesAndCountsAnew() {
        final List<SeedChoice> open = Rings.seeds(HAND, "mypack:dewcap");
        final List<SeedChoice> now = Rings.again(open, List.of(new Seeds("mypack:dewcap", true, 2, 1), new Seeds("mypack:new", false, 0, 9), new Seeds("mypack:dewcap", false, 0, 3)));
        assertEquals(List.of("mypack:dewcap x3 middle", "mypack:moonbell x0", "bred mypack:dewcap x1"), said(now), "none goes, none comes, none moves");
        assertEquals(open.stream().map(SeedChoice::key).toList(), now.stream().map(SeedChoice::key).toList());
    }

    @Test
    void aRingHoldsNineAndEveryNameIsOneHelveTakes() {
        final List<Seeds> many = IntStream.range(0, 14).mapToObj(i -> new Seeds("mypack:a_very_long_species-name/that.goes.on_" + i, i % 2 == 1, 0, 1)).toList();
        final List<SeedChoice> ring = Rings.seeds(many, null);
        assertEquals(Rings.MOST, ring.size());
        assertEquals(Rings.MOST, ring.stream().map(SeedChoice::key).distinct().count(), "names cut short stay apart");
        for (final SeedChoice c : ring) assertTrue(c.key().matches("[a-z0-9_]{1,32}"), c.key());
        assertNotEquals(Rings.key("seed", "one:dewcap"), Rings.key("seed", "other:dewcap"));
    }

    private static Map<String, Offer> offers(final Boards b) {
        return b.s.offers().stream().collect(Collectors.toMap(Offer::key, Function.identity()));
    }

    @Test
    void aTierOffersOnlyWhatItSells() {
        final List<String> first = List.of("summon", "raise_mattock", "raise_watering_can", "raise_scythe");
        assertEquals(first, Boards.tier1().s.offers().stream().map(Offer::key).toList());
        assertEquals(List.of("summon", "raise_mattock", "raise_watering_can", "raise_scythe", "trowel", "spare_mattock", "spare_watering_can", "spare_scythe"),
                Boards.tier5().s.offers().stream().map(Offer::key).toList());
    }

    @Test
    void whatWaitingWillNotMendIsSaidFirst() {
        final Boards b = Boards.tier5();
        b.s.mana = 0;
        assertEquals("trellis.refuse.mana", offers(b).get("summon").why());
        assertEquals("trellis.refuse.spare.have", offers(b).get("spare_scythe").why(), "a charge that is there before the mana that is not");
        b.s.charges[0].cap = b.s.settings.maxCap();
        assertEquals("trellis.refuse.raise.max", offers(b).get("raise_mattock").why(), "the highest cap before the mana");
        assertEquals("trellis.refuse.mana", offers(b).get("raise_scythe").why());
    }

    @Test
    void aRaiseCostsMoreEachTime() {
        final Boards b = Boards.tier5();
        b.s.mana = 1000;
        final int first = offers(b).get("raise_scythe").price();
        assertTrue(b.act(new Buy(Purchase.RAISE, Mode.SCYTHE)).applied());
        assertEquals(2 * first, offers(b).get("raise_scythe").price());
        assertEquals(first, offers(b).get("raise_mattock").price(), "each tool has its own");
    }

    /** The ring's grey and its price are the purchase's own: one that is not grey is bought at the price shown, a grey one refused for the reason shown. */
    @Test
    void theRingSaysWhatThePurchaseDoes() {
        for (final double mana : new double[] { 0, 7, 11.5, 1000 }) {
            for (final boolean spent : new boolean[] { false, true }) {
                for (final Offer shown : Boards.tier5().s.offers()) {
                    final Boards b = Boards.tier5();
                    b.s.mana = mana;
                    if (spent) for (int k = 0; k < 3; k++) while (b.s.spend(k)) { }
                    final Offer o = offers(b).get(shown.key());
                    final GardenAct.Outcome out = b.act(new Buy(o.what(), o.mode()));
                    assertEquals(o.why(), out.reason(), o.key() + " with " + mana);
                    assertEquals(mana - (o.why() == null ? o.price() : 0), b.s.mana, 1e-6, o.key() + " with " + mana);
                }
            }
        }
    }
}
