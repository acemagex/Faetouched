package dev.acemagex.handandhearth.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.handandhearth.rules.Batch.Lot;
import dev.acemagex.handandhearth.rules.Batch.Share;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** Whether what is in a vessel is a batch, and what is left of the work when something is added. */
class BatchTest {

    private static final int FIRST = 1;
    private static final int SECOND = 2;

    @Test
    void itIsAllOrNothingAndSoManyTimesOver() {
        final Batch batch = new Batch(List.of(2L, 1000L), 3);
        assertEquals(1, batch.times(List.of(new Lot(2, FIRST), new Lot(1000, SECOND))));
        assertEquals(3, batch.times(List.of(new Lot(6, FIRST), new Lot(3000, SECOND))));
        assertEquals(0, batch.times(List.of(new Lot(8, FIRST), new Lot(4000, SECOND))), "four times over");
        assertEquals(0, batch.times(List.of(new Lot(4, FIRST), new Lot(1000, SECOND))), "too much of the one");
        assertEquals(0, batch.times(List.of(new Lot(2, FIRST))), "without the other");
        assertEquals(0, batch.times(List.of()), "nothing at all");
        assertEquals(0, batch.times(List.of(new Lot(2, FIRST), new Lot(999, SECOND), new Lot(1, 0))), "with something it has no use for");
    }

    /** One oak log and two of any wood: the birch has to be wood, so the oak may be both. */
    @Test
    void whatDoesForSeveralGoesWhereItIsNeeded() {
        final Batch batch = new Batch(List.of(1L, 2L), 1);
        assertEquals(1, batch.times(List.of(new Lot(2, FIRST | SECOND), new Lot(1, SECOND))));
        assertEquals(1, batch.times(List.of(new Lot(1, SECOND), new Lot(2, FIRST | SECOND))), "in another order");
        assertEquals(0, batch.times(List.of(new Lot(3, SECOND))), "no oak at all");
        assertEquals(1, batch.times(List.of(new Lot(3, FIRST | SECOND))));
    }

    @Test
    void thereIsRoomAsLongAsAddingCanStillMakeIt() {
        final Batch batch = new Batch(List.of(2L, 1000L), 3);
        assertTrue(batch.room(List.of()));
        assertTrue(batch.room(List.of(new Lot(1, FIRST), new Lot(250, SECOND))));
        assertTrue(batch.room(List.of(new Lot(6, FIRST))));
        assertFalse(batch.room(List.of(new Lot(7, FIRST))));
        assertFalse(batch.room(List.of(new Lot(1, FIRST), new Lot(3001, SECOND))));
        assertFalse(batch.room(List.of(new Lot(1, 0))));
    }

    /** One bucket for a stalk or for eight. */
    @Test
    void aBathIsTheSameForOneAndForMany() {
        final Batch batch = new Batch(List.of(2L), 3, OptionalLong.of(1000));
        assertEquals(1, batch.times(List.of(new Lot(2, FIRST)), 1000));
        assertEquals(3, batch.times(List.of(new Lot(6, FIRST)), 1000));
        assertEquals(0, batch.times(List.of(new Lot(8, FIRST)), 1000), "four times over");
        assertEquals(0, batch.times(List.of(new Lot(2, FIRST)), 999), "too little of it");
        assertEquals(0, batch.times(List.of(new Lot(4, FIRST)), 2000), "too much of it");
        assertEquals(0, batch.times(List.of(), 1000), "nothing in it");
        assertTrue(batch.room(List.of(new Lot(5, FIRST)), 250) && batch.room(List.of(), 1000));
        assertFalse(batch.room(List.of(new Lot(5, FIRST)), 1001));
        assertFalse(batch.room(List.of(new Lot(7, FIRST)), 0));
        assertEquals(0, new Batch(List.of(2L), 3).times(List.of(new Lot(2, FIRST)), 1), "a bath where none is wanted");
    }

    /** Against a search that tries every way of sharing out. */
    @Test
    void itAgreesWithWhoeverTriesThemAll() {
        final Random draw = new Random(20261223);
        int even = 0;
        int roomy = 0;
        final int runs = 20_000;
        for (int run = 0; run < runs; run++) {
            final List<Long> wants = new ArrayList<>();
            for (int k = draw.nextInt(1, 4); k > 0; k--) wants.add((long) draw.nextInt(1, 4));
            final Batch batch = new Batch(wants, draw.nextInt(1, 4));
            final List<Lot> lots = new ArrayList<>();
            for (int k = draw.nextInt(1, 5); k > 0; k--) lots.add(new Lot(draw.nextInt(1, 4), draw.nextInt(1 << wants.size())));
            int times = 0;
            for (int n = 1; n <= batch.most(); n++) if (shared(lots, 0, wants, n, true)) times = n;
            assertEquals(times, batch.times(lots), batch + " of " + lots);
            final boolean room = shared(lots, 0, wants, batch.most(), false);
            assertEquals(room, batch.room(lots), "room in " + batch + " for " + lots);
            if (times > 0) even++;
            if (room) roomy++;
        }
        assertTrue(even > runs / 100 && roomy > runs / 10, "of " + runs + " only " + even + " came out even and " + roomy + " had room");
    }

    private static boolean shared(final List<Lot> lots, final int at, final List<Long> wants, final int times, final boolean whole) {
        final long[] rest = wants.stream().mapToLong(w -> w * times).toArray();
        return shared(lots, at, 0, rest, whole);
    }

    private static boolean shared(final List<Lot> lots, final int at, final long gone, final long[] rest, final boolean whole) {
        if (at == lots.size()) {
            if (whole) for (final long r : rest) if (r > 0) return false;
            return true;
        }
        final Lot lot = lots.get(at);
        if (gone == lot.amount()) return shared(lots, at + 1, 0, rest, whole);
        for (int w = 0; w < rest.length; w++) {
            if ((lot.does() >> w & 1) == 0 || rest[w] == 0) continue;
            rest[w]--;
            final boolean goes = shared(lots, at, gone + 1, rest, whole);
            rest[w]++;
            if (goes) return true;
        }
        return false;
    }

    private static Share share(final Work done, final long of) {
        return new Share(Optional.ofNullable(done), of);
    }

    @Test
    void whatIsAddedThinsWhatWasDone() {
        final Work done = new Work("a:b", "one", Map.of("time", 900L, "soot", 30L));
        assertEquals(Optional.of(new Work("a:b", "one", Map.of("time", 600L, "soot", 20L))), Batch.together(List.of(share(done, 2), share(null, 1))));
        assertEquals(Batch.together(List.of(share(done, 2), share(null, 1))), Batch.together(List.of(share(null, 1), share(done, 2))), "the other way round");
        assertEquals(Optional.of(done), Batch.together(List.of(share(done, 5), share(done, 3), share(done, 7))), "taken apart and put together again");
        assertEquals(Optional.of(new Work("a:b", "one", Map.of("time", 600L, "soot", 15L, "salt", 5L))),
                Batch.together(List.of(share(done, 1), share(new Work("a:b", "one", Map.of("time", 300L, "salt", 10L)), 1))), "each has a dose the other has not");
        assertEquals(Optional.empty(), Batch.together(List.of(share(null, 4))), "nothing was done yet");
        assertThrows(IllegalArgumentException.class, () -> Batch.together(List.of(share(done, 1), share(new Work("a:b", "two", Map.of()), 1))));
    }

    @Test
    void whatIsNoBatchIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> new Batch(List.of(), 1));
        assertThrows(IllegalArgumentException.class, () -> new Batch(List.of(0L), 1));
        assertThrows(IllegalArgumentException.class, () -> new Batch(List.of(1L), 0));
    }
}
