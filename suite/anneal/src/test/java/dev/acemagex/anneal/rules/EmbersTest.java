package dev.acemagex.anneal.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

/** The fuel of a hearth. */
class EmbersTest {

    @Test
    void oneLongGapUsesWhatManyShortOnesDo() {
        final Random random = new Random(11);
        for (int run = 0; run < 2000; run++) {
            final int worth = 1 + random.nextInt(600);
            final Embers start = new Embers(random.nextInt(worth + 1), random.nextInt(9), worth, 1000);
            final long end = 1000 + random.nextInt(6000);
            Embers often = start;
            for (long now = 1000; now < end;) {
                now = Math.min(end, now + 1 + random.nextInt(400));
                often = often.burnt(now);
                assertTrue(often.left() >= 0 && often.left() <= worth && often.more() >= 0, start + " came to " + often);
            }
            assertEquals(start.burnt(end), often, start + " until " + end);
            assertEquals(Math.max(0, start.lasts() - (end - 1000)), often.lasts(), "every tick uses a tick of fuel: " + start);
        }
    }

    @Test
    void aNewOneCatchesWhenTheLastIsGone() {
        final Embers two = new Embers(0, 2, 33, 100);
        assertEquals(166, two.out());
        assertEquals(new Embers(32, 1, 33, 101), two.burnt(101));
        assertEquals(new Embers(0, 1, 33, 133), two.burnt(133), "the second lies ready until the first is gone");
        assertEquals(new Embers(32, 0, 33, 134), two.burnt(134));
        assertEquals(new Embers(0, 0, 33, 500), two.burnt(500));
        assertEquals(0, two.burnt(500).lasts());
    }

    @Test
    void withNothingInTheFireNoneIsUsed() {
        assertEquals(new Embers(20, 2, 33, 9000), new Embers(20, 2, 33, 100).idle(9000));
        assertEquals(new Embers(20, 2, 33, 50), new Embers(20, 2, 33, 100).burnt(50), "a clock set back uses none");
        assertEquals(new Embers(5, 0, 0, 115), new Embers(20, 0, 0, 100).burnt(115), "what burns goes on when nothing burnable lies ready");
    }
}
