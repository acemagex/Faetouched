package dev.acemagex.cotter.pipe;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** The sums of an open pipe end: nothing comes from nowhere, and what is lost is said. */
class WaitingTest {

    private static final int LAYER = 125;
    private static final int MOST = 1000;

    private final Waiting<String> end = new Waiting<>();

    private Map<String, Integer> what() {
        final Map<String, Integer> out = new TreeMap<>();
        end.each(out::put);
        return out;
    }

    private int add(final String grade, final int amount) {
        return end.add(grade, amount, LAYER, MOST);
    }

    @Test
    void onlyWholeLayersAreOffered() {
        add("a", 124);
        end.offer(LAYER, (g, mb) -> {
            throw new AssertionError("offered " + mb);
        });
        add("a", 1 + 2 * LAYER);
        final List<Integer> offers = new ArrayList<>();
        end.offer(LAYER, (g, mb) -> {
            offers.add(mb);
            return mb;
        });
        assertEquals(List.of(3 * LAYER), offers);
        assertEquals(Map.of(), what());
    }

    @Test
    void whatIsNotTakenStays() {
        add("a", 400);
        end.offer(LAYER, (g, mb) -> LAYER);
        assertEquals(Map.of("a", 275), what());
        end.offer(LAYER, (g, mb) -> 0);
        assertEquals(Map.of("a", 275), what());
    }

    @Test
    void gradesFillLayersOfTheirOwn() {
        add("a", 100);
        add("b", 130);
        add("a", 20);
        final List<String> offers = new ArrayList<>();
        end.offer(LAYER, (g, mb) -> {
            offers.add(g + mb);
            return mb;
        });
        assertEquals(List.of("b125"), offers);
        assertEquals(Map.of("a", 120, "b", 5), what());
    }

    @Test
    void oneGradeWithNoRoomDoesNotHoldUpAnother() {
        add("a", 200);
        add("b", 200);
        end.offer(LAYER, (g, mb) -> g.equals("a") ? 0 : mb);
        assertEquals(Map.of("a", 200, "b", 75), what());
    }

    @Test
    void whatIsOverTheMostIsLost() {
        assertEquals(0, add("a", 990));
        assertEquals(5, add("a", 15));
        assertEquals(1, add("a", 1));
        assertEquals(Map.of("a", MOST), what());
    }

    /** Without this, the leavings of a dozen grades would fill the end, and no gas would ever leave it again. */
    @Test
    void scrapsOfOtherGradesMakeWayTheOldestFirst() {
        for (int i = 0; i < 10; i++) assertEquals(0, add("old" + i, 100));
        assertEquals(0, add("new", 130));
        assertEquals(Map.of("old2", 100, "old3", 100, "old4", 100, "old5", 100, "old6", 100, "old7", 100, "old8", 100, "old9", 100, "new", 130), what());
    }

    @Test
    void wholeLayersNeverMakeWay() {
        add("a", 500);
        add("b", 500);
        assertEquals(50, add("c", 50));
        assertEquals(Map.of("a", 500, "b", 500), what());
    }

    @Test
    void aGradeIsNotItsOwnScrap() {
        add("a", 900);
        add("b", 100);
        assertEquals(1, add("b", 1));
        assertEquals(Map.of("a", 900, "b", 100), what());
    }

    /** Room for a part of it is reason enough. */
    @Test
    void scrapsMakeWayForAPartToo() {
        add("a", 950);
        add("b", 50);
        assertEquals(20, add("c", 70));
        assertEquals(Map.of("a", 950, "c", 50), what());
    }

    /** A pack may set the most lower than what waits already: nothing is thrown away, and nothing more comes in. */
    @Test
    void aLowerMostThrowsNothingAway() {
        end.restore("a", 5000);
        end.restore("b", 100);
        assertEquals(10, add("a", 10));
        assertEquals(1, add("c", 1));
        assertEquals(Map.of("a", 5000, "b", 100), what());
    }

    @Test
    void theMostMayBeAsLargeAsANumberGoes() {
        assertEquals(0, end.add("a", Integer.MAX_VALUE - 1, LAYER, Integer.MAX_VALUE));
        assertEquals(1, end.add("a", 2, LAYER, Integer.MAX_VALUE));
        assertEquals(Integer.MAX_VALUE, end.total());
    }

    /** Random gas in and out: what went in is what came out, what was lost and what waits, but for the scraps that made way. */
    @Test
    void nothingComesFromNowhere() {
        final Random random = new Random(7);
        for (int round = 0; round < 200; round++) {
            final Waiting<Integer> w = new Waiting<>();
            long in = 0;
            final long[] out = new long[1];
            for (int i = 0; i < 300; i++) {
                final int amount = 1 + random.nextInt(60);
                final long before = w.total();
                final int lost = w.add(random.nextInt(3), amount, LAYER, MOST);
                final long scraps = before + amount - lost - w.total();
                assertEquals(true, scraps >= 0 && w.total() <= MOST);
                in += amount - lost - scraps;
                if (random.nextInt(4) == 0) w.offer(LAYER, (g, mb) -> {
                    assertEquals(0, mb % LAYER);
                    final int took = random.nextInt(mb / LAYER + 1) * LAYER;
                    out[0] += took;
                    return took;
                });
                assertEquals(in, out[0] + w.total());
            }
        }
    }
}
