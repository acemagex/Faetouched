package dev.acemagex.wicket.others;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.wicket.doorway.Doorway;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class PorchTest {

    private static final UUID ANN = new UUID(0, 1), BEN = new UUID(0, 2), CLEO = new UUID(0, 3);
    private static final Vec3 SILL = new Vec3(10, 64, 10);

    private final Porch porch = new Porch();

    private static Porch.Person at(final UUID id, final double x, final double z) {
        return new Porch.Person(id, "overworld", new Vec3(x, 64, z), true, true);
    }

    private static Porch.Person ann() {
        return at(ANN, 10, 10);
    }

    private static Porch.Person far(final UUID id, final double blocks) {
        return at(id, 10 + blocks, 10);
    }

    private List<Porch.Word> tick(final Porch.Person... all) {
        return porch.tick(List.of(all));
    }

    /** What was said, as "to whom turn", and all of it about one door. */
    private static List<String> said(final List<Porch.Word> words) {
        return words.stream().map(w -> (w.to().equals(ANN) ? "Ann " : w.to().equals(BEN) ? "Ben " : "Cleo ") + w.turn()).sorted().toList();
    }

    @Test
    void whoeverStandsNearSeesItComeWhereTheServerHasItsOwner() {
        assertTrue(porch.comes(ann(), 30));
        final List<Porch.Word> first = tick(ann(), far(BEN, 20), far(CLEO, 101));
        assertEquals(List.of(new Porch.Word(BEN, 1, Turn.COMES, "overworld", SILL, 30)), first, "not the owner, and nobody far away");
        assertEquals(List.of(), tick(ann(), far(BEN, 20), far(CLEO, 101)), "once");
    }

    @Test
    void whoeverComesNearLaterFindsItStandingAndLosesItOnlyFartherAway() {
        porch.comes(ann(), 0);
        tick(ann(), far(BEN, 101));
        assertEquals(List.of("Ben STANDS"), said(tick(ann(), far(BEN, 100))));
        assertEquals(List.of(), tick(ann(), far(BEN, 120)), "on the edge nothing flickers");
        assertEquals(List.of("Ben OUT_OF_SIGHT"), said(tick(ann(), far(BEN, 121))));
        assertEquals(List.of("Ben STANDS"), said(tick(ann(), far(BEN, 50))));
    }

    @Test
    void itGoesWhenItsOwnerIsTwoBlocksAwayAndIsHeardOfNoMore() {
        porch.comes(ann(), 0);
        tick(ann(), far(BEN, 5));
        // it looks south, so one comes out of it towards south
        assertEquals(List.of(), tick(at(ANN, 10, 11.9), far(BEN, 5)));
        assertEquals(List.of("Ben GOES"), said(tick(at(ANN, 10, 12.01), far(BEN, 5))));
        assertTrue(porch.isEmpty());
        assertEquals(List.of(), tick(ann(), far(BEN, 5)), "and it doesn't come back with them");
    }

    @Test
    void theServerAndTheOwnersGameAgreeOnTwoBlocks() {
        final Doorway c = Doorway.CASTLE;
        for (int turn = 0; turn < 360; turn += 45) {
            final Doorway own = new Doorway(SILL, turn + 180, c.wide(), c.high(), c.deep());
            for (double x = 6; x <= 14; x += 0.5) {
                for (double z = 6; z <= 14; z += 0.5) {
                    final Porch p = new Porch();
                    p.comes(ann(), turn);
                    p.tick(List.of(at(ANN, x, z)));
                    assertEquals(own.away(new Vec3(x, 64, z)) >= Doorway.NEAR, p.isEmpty(), turn + " degrees, " + x + ", " + z);
                }
            }
        }
    }

    @Test
    void itGoesWithAnOwnerWhoLeavesDiesOrIsElsewhere() {
        final Porch.Person ben = far(BEN, 5);
        porch.comes(ann(), 0);
        tick(ann(), ben);
        porch.leaves(ANN);
        assertEquals(List.of("Ben GOES"), said(tick(ben)), "left the server");

        porch.comes(ann(), 0);
        tick(ann(), ben);
        assertEquals(List.of("Ben GOES"), said(tick(new Porch.Person(ANN, "overworld", SILL, false, true), ben)), "dead, or only watching");

        porch.leaves(ANN);
        porch.comes(ann(), 0);
        tick(ann(), ben);
        assertEquals(List.of("Ben GOES"), said(tick(new Porch.Person(ANN, "nether", SILL, true, true), ben)), "in another world");
    }

    @Test
    void whoeverLeavesAndIsBackWithinOneTickHasNoDoorFromBefore() {
        porch.comes(ann(), 0);
        tick(ann(), far(BEN, 5));
        porch.leaves(ANN);
        assertEquals(List.of("Ben GOES"), said(tick(ann(), far(BEN, 5))));
    }

    @Test
    void oneDoorForEachTimeSomebodyJoinsHoweverOftenTheyAsk() {
        assertTrue(porch.comes(ann(), 0));
        assertFalse(porch.comes(far(ANN, 30), 90));
        assertEquals(SILL, tick(ann(), far(BEN, 5)).get(0).sill(), "it stays where it was");
        tick(at(ANN, 10, 20), far(BEN, 5));
        assertFalse(porch.comes(ann(), 0), "nor once it is gone");
        assertTrue(porch.isEmpty());
        porch.leaves(ANN);
        assertTrue(porch.comes(ann(), 0), "but when they join again");
    }

    @Test
    void nobodyWhoOnlyWatchesHasOne() {
        assertFalse(porch.comes(new Porch.Person(ANN, "overworld", SILL, false, true), 0));
        assertTrue(porch.isEmpty());
    }

    @Test
    void aGameWithoutWicketHearsOfNothing() {
        final Porch.Person without = new Porch.Person(BEN, "overworld", new Vec3(12, 64, 10), true, false);
        porch.comes(ann(), 0);
        assertEquals(List.of(), tick(ann(), without));
        assertEquals(List.of(), tick(at(ANN, 10, 20), without));
    }

    @Test
    void nobodyInAnotherWorldIsToldAndWhoeverGoesThereLosesIt() {
        porch.comes(ann(), 0);
        final Porch.Person below = new Porch.Person(BEN, "nether", SILL, true, true);
        assertEquals(List.of(), tick(ann(), below));
        tick(ann(), far(BEN, 5));
        assertEquals(List.of("Ben OUT_OF_SIGHT"), said(tick(ann(), below)));
    }

    @Test
    void whoeverWasToldAndLeftIsToldNoMoreAndHearsOfItAnewWhenBack() {
        porch.comes(ann(), 0);
        tick(ann(), far(BEN, 5));
        assertEquals(List.of(), tick(ann()));
        assertEquals(List.of("Ben STANDS"), said(tick(ann(), far(BEN, 5))));
    }

    @Test
    void twoDoorsAreTwo() {
        porch.comes(ann(), 0);
        porch.comes(far(BEN, 10), 0);
        final List<Porch.Word> words = tick(ann(), far(BEN, 10), far(CLEO, 5));
        assertEquals(List.of("Ann COMES", "Ben COMES", "Cleo COMES", "Cleo COMES"), said(words));
        assertEquals(2, words.stream().map(Porch.Word::door).distinct().count());
        assertEquals(List.of("Ben GOES", "Cleo GOES"), said(tick(at(ANN, 10, 20), far(BEN, 10), far(CLEO, 5))), "only the one whose owner went");
    }
}
