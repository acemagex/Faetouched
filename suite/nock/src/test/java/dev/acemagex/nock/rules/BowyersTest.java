package dev.acemagex.nock.rules;

import static dev.acemagex.nock.rules.Wood.F;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.Test;

/** Scripted bowyers at the stick: one who looks for the flat place, one who scrapes anywhere, one who does not listen. */
class BowyersTest {

    private static final int BOWS = 400;

    /** What became of a bow, and the time it took: the pulls and half a second a stroke. */
    private record Made(Bow bow, boolean cracked, long ticks) { }

    /** Draws until the wood creaks or the draw is full, lets go, scrapes, and again. */
    private static Made work(final RandomGenerator random, final boolean looks, final boolean listens) {
        return work(Bow.rough(random, F), random, looks, listens);
    }

    private static Made work(final Bow rough, final RandomGenerator random, final boolean looks, final boolean listens) {
        Bow b = rough;
        long ticks = 0;
        for (int round = 0; round < 60; round++) {
            final Pull p = Pull.begin(b, F, 0);
            final long stop = !p.breaks() ? p.full(F) : listens ? Math.min(p.creaks(F) + 10, p.full(F) - 1) : p.cracks(F);
            ticks += stop;
            if (p.wood(stop, F) == Pull.Wood.CRACKED) return new Made(b, true, ticks);
            b = b.hooked(p.notch(stop, F));
            if (b.notch() == F.notches()) {
                assertTrue(b.tillered(F), "told that it holds a full draw, and it does not: limit " + b.limbs().limit(F));
                return new Made(b, false, ticks);
            }
            if (!looks) {
                for (int k = 0; k < 3; k++) b = b.scraped(random.nextInt(Limbs.PARTS), F).bow();
                ticks += 30;
                continue;
            }
            // the place that stays flat, until it bends as the others do
            for (int k = 0; k < 60; k++) {
                final int flat = Wood.flattest(b.limbs());
                if (k > 0 && b.limbs().bend(flat) > 0.9) break;
                b = b.scraped(flat, F).bow();
                ticks += 10;
            }
        }
        return new Made(b, false, ticks);
    }

    @Test
    void whoeverLooksForTheFlatPlaceGetsAStrongTrueBow() {
        final Random random = new Random(11);
        double weight = 0;
        double trueness = 0;
        double strokes = 0;
        double ticks = 0;
        for (int run = 0; run < BOWS; run++) {
            final Made m = work(random, true, true);
            assertFalse(m.cracked());
            assertTrue(m.bow().tillered(F), "every starting bow can be finished: " + m.bow());
            assertTrue(m.bow().trueness(F) >= 0.5 && m.bow().limbs().weight() >= 0.9, m.bow() + " trueness " + m.bow().trueness(F) + " weight " + m.bow().limbs().weight());
            weight += m.bow().limbs().weight() / BOWS;
            trueness += m.bow().trueness(F) / BOWS;
            strokes += (double) m.bow().strokes() / BOWS;
            ticks += (double) m.ticks() / BOWS;
        }
        final String all = "weight " + weight + ", trueness " + trueness + ", strokes " + strokes + ", seconds " + ticks / 20;
        assertTrue(trueness >= 0.6, all);
        assertTrue(strokes >= 10 && strokes <= 30, all);
        assertTrue(ticks >= 20 * 20 && ticks <= 60 * 20, all);
    }

    /** What a clear stave is good for: fewer strokes for a heavier bow, and still a bow to be tillered. */
    @Test
    void woodCloserToEvenTakesFewerStrokesAndKeepsMoreStrength() {
        final Random random = new Random(14);
        double strokes = 0;
        double weight = 0;
        for (int run = 0; run < BOWS; run++) {
            final Bow plain = Bow.rough(random, F);
            final Bow clear = plain.evened(0.3);
            assertFalse(clear.tillered(F), "there is work to do: " + clear);
            final Bow ofPlain = work(plain, random, true, true).bow();
            final Bow ofClear = work(clear, random, true, true).bow();
            assertTrue(ofClear.tillered(F), ofClear.toString());
            strokes += (double) ofClear.strokes() / ofPlain.strokes() / BOWS;
            weight += ofClear.limbs().weight() / ofPlain.limbs().weight() / BOWS;
        }
        assertTrue(strokes < 0.8 && weight > 1.05, strokes + " of the strokes, " + weight + " of the weight");
    }

    @Test
    void whoeverScrapesAnywhereGetsAWeakBowOrNone() {
        final Random random = new Random(12);
        int good = 0;
        for (int run = 0; run < BOWS; run++) {
            final Bow b = work(random, false, true).bow();
            if (b.tillered(F) && b.trueness(F) >= 0.5 && b.limbs().weight() >= 0.9) good++;
        }
        assertTrue(good <= BOWS / 20, good + " of " + BOWS + " were good without looking");
    }

    @Test
    void whoeverDrawsOnPastTheCreakBreaksIt() {
        final Random random = new Random(13);
        for (int run = 0; run < BOWS; run++) assertTrue(work(random, true, false).cracked());
    }
}
