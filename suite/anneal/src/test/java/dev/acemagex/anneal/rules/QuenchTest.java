package dev.acemagex.anneal.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.anneal.rules.Bath.Fit;
import dev.acemagex.anneal.rules.Piece.Blow;
import dev.acemagex.anneal.rules.Piece.Plunge;
import dev.acemagex.anneal.rules.Piece.Plunged;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The quench and tempering, with the shipped numbers. */
class QuenchTest {

    private static final Metal IRON = Forge.IRON;
    private static final Shaping SHAPING = Forge.SHAPING;
    private static final Bath WATER = Forge.DEFS.baths().get(ResourceLocation.parse("anneal:water")).rules();
    private static final Bath OIL = Forge.DEFS.baths().get(ResourceLocation.parse("anneal:oil")).rules();
    private static final double CHERRY = (IRON.hardensFrom() + IRON.hardensTo()) / 2;
    private static final int CRACK = SHAPING.crack().most();

    private static Piece forged(final double degrees, final int cracks, final Quenched quenched) {
        return new Piece(degrees, 0, 0, 2, false, SHAPING.blows(), cracks, Piece.UNTOLD, quenched);
    }

    private static Piece forged(final double degrees) {
        return forged(degrees, 0, Quenched.NEVER);
    }

    private static Plunged into(final Bath bath, final double degrees, final double straight) {
        return forged(degrees).plunged(IRON, SHAPING, bath, straight);
    }

    private static Piece hard() {
        return into(WATER, CHERRY, 1).piece();
    }

    private static Piece beside(final Piece piece, final long until) {
        return piece.settled(Forge.HEARTH.tempering(IRON, piece), IRON, SHAPING, until);
    }

    @Test
    void theLastBlowLeavesItWantingTheQuench() {
        final Piece nearly = new Piece(1000, 0, 0, 2, false, SHAPING.blows() - 1, 0, Piece.UNTOLD, Quenched.NEVER);
        assertFalse(nearly.forged(SHAPING));
        assertEquals(Blow.FORGED, nearly.struck(IRON, SHAPING).blow());
        assertTrue(Blow.FORGED.good() && !Blow.FORGED.lost());
        assertTrue(nearly.struck(IRON, SHAPING).piece().forged(SHAPING));
        final Shaping plain = new Shaping(SHAPING.blows(), SHAPING.chill(), SHAPING.burn(), SHAPING.crack(), SHAPING.forging(), Optional.empty());
        assertEquals(Blow.FINISHED, nearly.struck(IRON, plain).blow(), "a work with no quench is done with the last blow");
        assertFalse(nearly.struck(IRON, plain).piece().forged(plain));
    }

    @Test
    void waterTakesCherryAndNothingElse() {
        assertEquals(Fit.TOO_DULL, WATER.fit(IRON, IRON.hardensFrom() - 0.01));
        assertEquals(Fit.RIGHT, WATER.fit(IRON, IRON.hardensFrom()));
        assertEquals(Fit.RIGHT, WATER.fit(IRON, IRON.hardensTo() - 0.01));
        assertEquals(Fit.TOO_BRIGHT, WATER.fit(IRON, IRON.hardensTo()));
        assertEquals("cherry", IRON.band(CHERRY).name());
    }

    @Test
    void oilForgivesOnBothSidesAndIsALittleSofter() {
        assertTrue(OIL.forgives() > 0 && OIL.hardness() < WATER.hardness());
        for (final double off : new double[] {-OIL.forgives(), OIL.forgives() - 0.01}) {
            final double degrees = off < 0 ? IRON.hardensFrom() + off : IRON.hardensTo() + off;
            assertEquals(Fit.RIGHT, OIL.fit(IRON, degrees));
            assertTrue(WATER.fit(IRON, degrees) != Fit.RIGHT, "where water does not");
        }
        assertEquals(Fit.TOO_DULL, OIL.fit(IRON, IRON.hardensFrom() - OIL.forgives() - 0.01));
        assertEquals(Fit.TOO_BRIGHT, OIL.fit(IRON, IRON.hardensTo() + OIL.forgives()));
    }

    @Test
    void theRightColourHardensIt() {
        final Plunged p = into(WATER, CHERRY, 1);
        assertEquals(Plunge.HARDENED, p.plunge());
        assertEquals(new Quenched(0, WATER.hardness(), WATER.to()), p.piece().quenched());
        assertEquals(WATER.to(), p.piece().degrees(), "it comes out cold");
        assertEquals(0, p.piece().cracks());
        assertEquals(-1, IRON.temper().index(p.piece().quenched().peak()), "with no temper colour yet");
    }

    @Test
    void tooDullLeavesItSoft() {
        final Plunged p = into(WATER, 600, 1);
        assertEquals(Plunge.SOFT, p.plunge());
        assertFalse(p.piece().quenched().hard());
        assertEquals(0, p.piece().cracks());
        assertEquals(15, forged(15).plunged(IRON, SHAPING, WATER, 1).piece().degrees(), "a bath warms nothing");
    }

    @Test
    void aColdDipTakesNoHardnessAway() {
        final Piece tempered = beside(hard(), 200);
        final Plunged again = tempered.plunged(IRON, SHAPING, WATER, 1);
        assertEquals(Plunge.SOFT, again.plunge());
        assertEquals(tempered.quenched(), again.piece().quenched());
    }

    @Test
    void tooBrightHardensItAndCracksItAndTheLastCrackBreaksIt() {
        final Plunged p = into(WATER, IRON.hardensTo() + 1, 1);
        assertEquals(Plunge.CRACKED, p.plunge());
        assertTrue(p.piece().quenched().hard());
        assertEquals(1, p.piece().cracks());
        assertEquals(Plunge.CRACKED, forged(1000, CRACK - 2, Quenched.NEVER).plunged(IRON, SHAPING, WATER, 1).plunge());
        assertEquals(Plunge.BROKEN, forged(1000, CRACK - 1, Quenched.NEVER).plunged(IRON, SHAPING, WATER, 1).plunge());
        assertEquals(Plunge.HARDENED, forged(CHERRY, CRACK - 1, Quenched.NEVER).plunged(IRON, SHAPING, WATER, 1).plunge(), "cracked as badly, the right colour is safe");
    }

    @Test
    void aCrookedPlungeWarpsItAndEveryPlungeAdds() {
        final Piece once = into(WATER, CHERRY, 0.7).piece();
        assertEquals(0.3, once.quenched().warp(), 1e-9);
        final Piece twice = forged(CHERRY, 0, new Quenched(0.3, 0, 0)).plunged(IRON, SHAPING, WATER, 0.6).piece();
        assertEquals(0.7, twice.quenched().warp(), 1e-9);
        assertEquals(1, forged(CHERRY, 0, new Quenched(0.7, 0, 0)).plunged(IRON, SHAPING, WATER, 0).piece().quenched().warp(), "no more than all of it");
        assertEquals(0.3, into(WATER, 500, 0.7).piece().quenched().warp(), 1e-9, "a dull one warps too");
    }

    @Test
    void eachTemperColourComesInItsTurnAndStaysAboutTwoSeconds() {
        final List<Metal.Tint> colours = IRON.temper().colours();
        assertEquals(List.of("straw", "bronze", "purple", "blue"), colours.stream().map(Metal.Tint::name).toList());
        final Piece hard = hard();
        final int[] ticks = new int[colours.size()];
        int last = -1;
        long t = 0;
        for (; beside(hard, t).quenched().hard(); t++) {
            assertTrue(t < 2000, "it never came past blue");
            final int is = IRON.temper().index(beside(hard, t).quenched().peak());
            assertTrue(is == last || is == last + 1, "colour " + is + " after " + last);
            last = is;
            if (is >= 0) ticks[is]++;
        }
        for (int i = 0; i < ticks.length; i++) assertTrue(ticks[i] >= 30 && ticks[i] <= 60, colours.get(i).name() + " stays " + ticks[i] + " ticks");
        assertEquals(colours.size() - 1, last);
        assertTrue(t > 200, "there are some seconds before straw");
    }

    @Test
    void aTemperColourStaysWhenItCools() {
        final Piece blade = beside(hard(), 240);
        final int colour = IRON.temper().index(blade.quenched().peak());
        assertTrue(colour >= 0);
        final Piece later = blade.settled(IRON.cooling(blade.degrees()), IRON, SHAPING, 50_000);
        assertEquals(blade.quenched(), later.quenched());
        assertTrue(later.degrees() < 30, "it is cold: " + later.degrees());
        final Piece again = beside(later, 50_010);
        assertEquals(blade.quenched(), again.quenched(), "and laid by the fire again it goes on from where it was, not from nothing");
    }

    @Test
    void pastBlueTheHardnessIsGoneAndItCanBeQuenchedAgain() {
        final Piece crooked = into(WATER, CHERRY, 0.8).piece();
        final Piece soft = beside(crooked, 5000);
        assertEquals(crooked.quenched().warp(), soft.quenched().warp());
        assertFalse(soft.quenched().hard());
        assertEquals(0, soft.quenched().peak());
        assertTrue(soft.degrees() >= IRON.hardensFrom(), "left there it comes to the quench's own heat: " + soft.degrees());
        assertTrue(soft.plunged(IRON, SHAPING, WATER, 1).piece().quenched().hard());
    }

    @Test
    void aBladeForgottenByTheFireIsNeverLost() {
        final Piece p = beside(hard(), 10_000_000);
        assertEquals(0, p.burnt());
        assertEquals(0, p.cracks());
        assertTrue(p.degrees() < IRON.burnsFrom());
    }

    @Test
    void oneLongGapIsManyShortOnesByTheFireToo() {
        final Random random = new Random(5);
        for (int run = 0; run < 300; run++) {
            final Fire fire = new Fire(980, 100, 60, 300, 120, 12, new Fire.Beside(250 + random.nextInt(900), 100 + random.nextInt(1500)), 1);
            final Piece start = hard();
            final long end = 1 + random.nextInt(1200);
            Piece many = start;
            while (many.at() < end) many = many.settled(fire.tempering(IRON, many), IRON, SHAPING, Math.min(end, many.at() + 1 + random.nextInt(40)));
            final Piece once = start.settled(fire.tempering(IRON, start), IRON, SHAPING, end);
            assertEquals(once.degrees(), many.degrees(), 1e-6, "run " + run);
            assertEquals(once.quenched().hard(), many.quenched().hard(), "run " + run);
            assertEquals(once.quenched().peak(), many.quenched().peak(), 1e-6, "run " + run);
        }
    }

    @Test
    void theScoreTellsAGoodQuenchFromAPoorOne() {
        final double best = SHAPING.score(hard());
        assertEquals(1, best, 1e-9);
        final double oil = SHAPING.score(into(OIL, CHERRY, 1).piece());
        assertTrue(oil < best && oil > 0.9, "oil: " + oil);
        assertTrue(SHAPING.score(into(WATER, CHERRY, 0.5).piece()) < best, "warped");
        assertTrue(SHAPING.score(into(WATER, 1000, 1).piece()) < best, "cracked");
        assertTrue(SHAPING.score(forged(20)) < SHAPING.score(into(WATER, CHERRY, 0).piece()) + 1e-9, "soft is no better than as warped as can be");
        assertEquals(best, SHAPING.score(beside(hard(), 300)), "no temper colour is a mistake");
    }

    @Test
    void aTemperColourIsDrawnFromWhereItIsNamed() {
        final int plain = 0x808080;
        final Metal.Temper t = IRON.temper();
        assertEquals(plain, t.colour(t.colours().getFirst().from() - 30, plain));
        for (final Metal.Tint c : t.colours()) assertEquals(c.colour(), t.colour(c.from(), plain), c.name());
        assertEquals(t.colours().getLast().colour(), t.colour(5000, plain));
        assertEquals(plain, Metal.Temper.NONE.colour(5000, plain), "a metal with none");
    }

    @Test
    void aMetalNoBandOfWhichHardensNeverDoes() {
        final Metal soft = new Metal(20, 600, 0, List.of(new Metal.Band("cold", 0, 0, 0, false, false, false), new Metal.Band("good", 500, 0, 0, true, false, false)), Metal.Temper.NONE, Metal.Best.ANY);
        assertFalse(soft.hardens());
        for (double d = 0; d < 2000; d += 50) assertEquals(Fit.TOO_DULL, WATER.fit(soft, d));
    }

    /** A smith who does all of it: the shipped blade from blank to blue. */
    @Test
    void aSmithForgesQuenchesAndTempersABlade() {
        final Forge f = new Forge();
        for (int heat = 0; heat < 6 && !f.over(); heat++) {
            f.intoFire();
            f.until(() -> {
                f.pull();
                return f.read().degrees() >= 1075;
            }, "a good yellow");
            f.outOfFire();
            f.wait(25);
            while (!f.over() && f.band().works()) {
                f.strike();
                f.wait(8);
            }
        }
        assertTrue(f.finished && f.piece.forged(SHAPING));
        f.intoFire();
        f.wait(400);
        f.outOfFire();
        final long over = f.now;
        f.until(() -> WATER.fit(IRON, f.read().degrees()) != Fit.TOO_BRIGHT, "cherry");
        final long waited = f.now - over;
        assertTrue(waited > 20 && waited < 200, "it shows cherry after " + waited + " ticks over the trough");
        final Plunged p = f.read().plunged(IRON, SHAPING, WATER, 0.95);
        assertEquals(Plunge.HARDENED, p.plunge());
        final Piece cold = p.piece();
        final long laid = cold.at();
        f.until(() -> IRON.temper().index(beside(cold, f.now).quenched().peak()) >= 3, "blue");
        final Piece blade = beside(cold, f.now);
        assertEquals("blue", IRON.temper().colours().get(IRON.temper().index(blade.quenched().peak())).name());
        assertTrue(f.now - laid < 400, "blue after " + (f.now - laid) + " ticks");
        assertTrue(SHAPING.score(blade) > 0.8, "forged at " + SHAPING.score(blade));
    }
}
