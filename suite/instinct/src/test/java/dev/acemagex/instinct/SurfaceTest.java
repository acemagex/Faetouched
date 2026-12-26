package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.way.Surface;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.IntBinaryOperator;
import org.junit.jupiter.api.Test;

/** The bare land about a home, on drawn lands. */
class SurfaceTest {
    private int asked;

    private Surface.Land land(final BiPredicate<Integer, Integer> ready, final IntBinaryOperator top) {
        return new Surface.Land() {
            @Override
            public boolean ready(final int cx, final int cz) {
                return ready.test(cx, cz);
            }

            @Override
            public int top(final int x, final int z) {
                asked++;
                return top.applyAsInt(x, z);
            }
        };
    }

    private Surface read(final double x, final double z, final double radius, final IntBinaryOperator top) {
        final Surface s = new Surface(x, z, radius, null);
        while (s.unread() > 0) s.more(land((cx, cz) -> true, top));
        return s;
    }

    @Test
    void overAPlaceItIsTheLowestWithinEight() {
        final Surface cliff = read(0, 0, 48, (x, z) -> x < 0 ? 64 : 104);
        assertEquals(64, cliff.lowest(-20, 0), "the low ground");
        assertEquals(64, cliff.lowest(3.5, 0), "the cliff's face, 7.5 from the ground at its foot");
        assertEquals(104, cliff.lowest(4.5, 0), "8.5 from it");
        final Surface shaft = read(0, 0, 48, (x, z) -> x == 8 && z == 8 ? 20 : 64);
        assertEquals(20, shaft.lowest(8, 0), "8 to one side");
        assertEquals(64, shaft.lowest(2, 2), "within 8 each way, and further off than that");
    }

    /** Homes on both sides of nought, and off the middle of a chunk: each height must come back from where it was read. */
    @Test
    void eachHeightIsKeptWhereItIs() {
        for (final double[] home : new double[][] {{0, 0}, {-1000.3, 517.9}, {7.5, -7.5}}) {
            final Surface s = read(home[0], home[1], 48, (x, z) -> 3 * x + 1000 * z);
            for (int dx = -48; dx <= 48; dx += 3) {
                for (int dz = -48; dz <= 48; dz += 5) {
                    final double px = home[0] + dx;
                    final double pz = home[1] + dz;
                    int want = Integer.MAX_VALUE;
                    for (int x = (int) px - 10; x <= px + 10; x++) for (int z = (int) pz - 10; z <= pz + 10; z++) {
                        if (x % 4 == 0 && z % 4 == 0 && Math.hypot(x - px, z - pz) <= 8) want = Math.min(want, 3 * x + 1000 * z);
                    }
                    assertEquals(want, s.lowest(px, pz), "at " + px + ", " + pz);
                }
            }
        }
    }

    @Test
    void oneChunkIsReadAtATimeAndEachOnce() {
        final Surface s = new Surface(0, 0, 48, null);
        final Set<String> places = new HashSet<>();
        final int all = s.unread();
        assertEquals(64, all);
        for (int i = 1; i <= all; i++) {
            asked = 0;
            s.more(land((cx, cz) -> true, (x, z) -> {
                assertTrue(places.add(x + " " + z), "read twice");
                return 64;
            }));
            assertEquals(16, asked);
            assertEquals(all - i, s.unread());
        }
        asked = 0;
        s.more(land((cx, cz) -> true, (x, z) -> 64));
        assertEquals(0, asked, "all is read");
    }

    /** A guardian just put down looks about itself first: the land beside its home must not be the last. */
    @Test
    void theNearestLandIsReadFirst() {
        final Surface s = new Surface(-3, 1, 48, null);
        for (int i = 0; i < 9; i++) s.more(land((cx, cz) -> true, (x, z) -> x < -8 ? 40 : 64));
        for (int dx = -8; dx <= 8; dx += 4) for (int dz = -8; dz <= 8; dz += 4) assertEquals(dx < 0 ? 40 : 64, s.lowest(-3 + dx, 1 + dz), dx + ", " + dz);
    }

    /** A read that breaks off leaves its chunk unread, and nothing waits for it for ever. */
    @Test
    void aReadThatBreaksOffIsBegunAnew() {
        final Surface s = new Surface(0, 0, 48, null);
        assertThrows(IllegalStateException.class, () -> s.more(land((cx, cz) -> true, (x, z) -> {
            if (asked == 6) throw new IllegalStateException("the chunk is gone");
            return 64;
        })));
        assertEquals(64, s.unread());
        for (int i = 0; i < 64; i++) s.more(land((cx, cz) -> true, (x, z) -> 70));
        assertEquals(0, s.unread());
        assertEquals(70, s.lowest(0, 0));
    }

    /** Land that is not there yet is no surface, holds up none of the rest, and is read once it is there. */
    @Test
    void whatIsNotThereYetIsReadLater() {
        final Surface s = new Surface(0, 0, 48, null);
        for (int i = 0; i < 200; i++) s.more(land((cx, cz) -> cx < 0, (x, z) -> 64));
        assertEquals(32, s.unread());
        assertEquals(64, s.lowest(-20, 0));
        assertTrue(Double.isNaN(s.lowest(20, 0)), "nothing is known there");
        for (int i = 0; i < 200; i++) s.more(land((cx, cz) -> true, (x, z) -> 70));
        assertEquals(0, s.unread());
        assertEquals(64, s.lowest(-20, 0), "it is read once, whatever becomes of it");
        assertEquals(70, s.lowest(20, 0));
    }

    @Test
    void whatWasKeptIsNotReadAgain() {
        final Surface was = new Surface(5, 5, 48, null);
        for (int i = 0; i < 20; i++) was.more(land((cx, cz) -> true, (x, z) -> 64));
        final Surface is = new Surface(5, 5, 48, was.heights());
        assertSame(was.heights(), is.heights());
        assertEquals(was.unread(), is.unread());
        while (is.unread() > 0) is.more(land((cx, cz) -> true, (x, z) -> 90));
        assertEquals(64, is.lowest(5, 20), "read before");
        assertEquals(new Surface(5, 5, 20, null).unread(), new Surface(5, 5, 20, was.heights()).unread(), "for another radius it is begun anew");
    }
}
