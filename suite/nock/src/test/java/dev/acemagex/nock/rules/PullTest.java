package dev.acemagex.nock.rules;

import static dev.acemagex.nock.rules.Wood.F;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.nock.rules.Pull.Wood;
import java.util.Random;
import org.junit.jupiter.api.Test;

class PullTest {

    @Test
    void evenLimbsGoToAFullDrawInSilence() {
        final Pull p = Pull.begin(new Bow(dev.acemagex.nock.rules.Wood.even(1), 0, 0), F, 1000);
        for (long t = 1000; t < p.full(F); t++) assertEquals(Wood.QUIET, p.wood(t, F));
        assertEquals(Wood.FULL, p.wood(p.full(F), F));
        assertEquals(1000 + F.notches() * F.drawTicks(), p.full(F));
        assertEquals(F.notches(), p.notch(p.full(F), F));
        assertEquals(1, p.draw(1_000_000, F));
    }

    @Test
    void theStringFallsBackToTheLastNotchItPassed() {
        final Pull p = new Pull(F.at(1), 2, 0);
        assertEquals(1, p.notch(0, F));
        assertEquals(1, p.notch(F.drawTicks() - 1, F));
        assertEquals(2, p.notch(F.drawTicks(), F));
    }

    /** Whatever was done to the wood, and wherever the string was hooked: a crack is told of in time to let go. */
    @Test
    void theCreakAlwaysComesInTimeBeforeTheCrack() {
        final Random random = new Random(2);
        final long warning = (long) Math.ceil(F.creak() / F.speed() - 1e-6);
        assertTrue(warning >= 20, "a second to let go, not " + warning + " ticks");
        int cracked = 0;
        int atOnce = 0;
        int held = 0;
        for (int run = 0; run < 3000; run++) {
            Bow b = Bow.rough(random, F).hooked(1);
            final int strokes = random.nextInt(40);
            // every third bowyer knows what they do, or no bow would ever bear a full draw
            for (int k = 0; k < strokes; k++) b = b.scraped(run % 3 == 0 ? flattest(b.limbs()) : random.nextInt(Limbs.PARTS), F).bow();
            while (b.notch() < F.notches() && random.nextBoolean() && F.at(b.notch() + 1) <= b.limbs().limit(F)) b = b.hooked(b.notch() + 1);
            final Pull p = Pull.begin(b, F, 50);
            long told = -1;
            for (long t = 50; t < 50 + 1000; t++) {
                final Wood w = p.wood(t, F);
                if (w == Wood.CREAKS && told < 0) told = t;
                if (w == Wood.FULL) {
                    assertTrue(told < 0, "it creaked at " + told + ", though it bears a full draw");
                    held++;
                    break;
                }
                if (w != Wood.CRACKED) continue;
                cracked++;
                if (told == 50) atOnce++;
                assertTrue(told >= 0 && t - told >= warning, "told at " + told + ", cracked at " + t);
                assertTrue(b.limbs().limit(F) < 1);
                break;
            }
        }
        assertTrue(cracked > 1000 && atOnce > 20 && held > 20, "the test plays the danger: " + cracked + " cracked, " + atOnce + " that creaked at once, " + held + " held");
    }

    private static int flattest(final Limbs limbs) {
        int flat = 0;
        for (int part = 1; part < Limbs.PARTS; part++) if (limbs.bend(part) < limbs.bend(flat)) flat = part;
        return flat;
    }

    @Test
    void lettingGoAtTheCreakAndPullingAgainNeverGetsAnyDeeper() {
        Bow b = new Bow(dev.acemagex.nock.rules.Wood.with(1, 0, 2.2), 0, 0);
        int deepest = 0;
        for (int tries = 0; tries < 50; tries++) {
            final Pull p = Pull.begin(b, F, 0);
            final int to = p.notch(p.cracks(F) - 1, F);
            if (tries == 0) deepest = to;
            assertEquals(deepest, to);
            b = b.hooked(to);
        }
        assertTrue(deepest < F.notches());
    }
}
