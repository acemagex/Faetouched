package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.stint.TestEnv;
import dev.acemagex.stint.api.StepSettings;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Stint 0.15.0: a vein worked by ear. The rules, and listeners who play whole veins by what they hear alone. */
class EarTest {

    private static final ResourceLocation S = ResourceLocation.parse("mypack:seq");
    private static final Predicate<BlockPos> DUG = p -> false;
    private static final Predicate<Anchor.Face> OPEN = f -> true;

    private static List<BlockPos> box(final int x, final int y, final int z) {
        final List<BlockPos> out = new ArrayList<>();
        for (int j = 0; j < y; j++) for (int k = 0; k < z; k++) for (int i = 0; i < x; i++) out.add(new BlockPos(i, j, k));
        return out;
    }

    private static com.mojang.serialization.DataResult<SetProps.Settings> spikes(final String more) {
        return new SetProps().settings(new StepSettings(TestEnv.json("{ \"prop\": { \"model\": \"mypack:heddle_prop/spike\" }, \"grid\": 3, \"take_back\": false, \"score\": \"accuracy\", \"layout\": \"sphere\", "
                + more + " }"), TestEnv.RULES, S, "spikes"));
    }

    private static com.mojang.serialization.DataResult<HammerStep.Settings> hammer(final String more) {
        return new HammerStep().settings(new StepSettings(TestEnv.json("{ \"props\": \"spikes\"" + more + " }"), TestEnv.RULES, S, "hammer"));
    }

    // ---- sounding --------------------------------------------------------------------------------------------------

    @Test
    void aTapIsAnsweredByTheBandItsNearestFlawLiesIn() {
        final Sounding.Settings s = Sounding.DEFAULT;
        final List<Anchor.Face> flaw = List.of(new Anchor.Face(BlockPos.ZERO, net.minecraft.core.Direction.UP, 0.5F, 0.5F));
        final Vec3 at = flaw.get(0).world();
        final double[] far = {0, 0.2, 0.201, 0.5, 0.501, 1, 1.001, 1.75, 1.751, 2.5, 2.501, 40};
        final int[] band = {0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5};
        for (int i = 0; i < far.length; i++) {
            final Sounding.Band want = band[i] == 5 ? s.clear() : s.bands().get(band[i]);
            assertEquals(want, Sounding.answer(s, flaw, List.of(), at.add(far[i], 0, 0), OPEN), far[i] + " blocks away");
        }
    }

    @Test
    void aTapIsJudgedFromWhereASpikeWouldStand() {
        final Sounding.Settings s = Sounding.DEFAULT;
        final net.minecraft.core.Direction up = net.minecraft.core.Direction.UP;
        final List<Anchor.Face> flaw = List.of(VeinFaces.cell(BlockPos.ZERO, up, 3, 1, 1));
        for (int i = 0; i < 50; i++) {
            for (int k = 0; k < 50; k++) {
                final float u = (i + 0.5F) / 50, v = (k + 0.5F) / 50;
                final int[] c = VeinFaces.cellOf(u, v, 3);
                final boolean lowest = Sounding.answer(s, flaw, List.of(), Sounding.judged(BlockPos.ZERO, up, u, v, 3), OPEN).equals(s.bands().get(0));
                final double score = SetProps.scored(flaw, List.of(), VeinFaces.cell(BlockPos.ZERO, up, 3, c[0], c[1]), 1, false).accuracy();
                assertEquals(score >= 0.8, lowest, "a tap at " + u + ", " + v + ", where a spike scores " + score);
            }
        }
    }

    @Test
    void aTapNamesThePointItStruck() {
        final net.minecraft.core.Direction up = net.minecraft.core.Direction.UP;
        final SetPropsPicks.Place p = new SetPropsPicks.Place(BlockPos.ZERO, up, 0.5F, 0.5F);
        assertTrue(SetPropsPicks.pointed(p, dev.acemagex.heddle.api.PickSample.hit(new Anchor.Face(BlockPos.ZERO, up, 0.2F, 0.5F), up, 0, 0)));
        assertFalse(SetPropsPicks.pointed(p, dev.acemagex.heddle.api.PickSample.hit(new Anchor.Face(BlockPos.ZERO.above(), up, 0.2F, 0.5F), up, 0, 0)));
    }

    @Test
    void eachVeinIsTurnedByWhatItDraws() {
        final List<BlockPos> vein = box(5, 4, 5);
        final SetProps.Settings hidden = spikes("\"sounding\": {}").getOrThrow();
        final SetProps.Settings open = spikes("\"count\": 3").getOrThrow();
        final SetProps.State a = SetProps.begun(hidden, vein, DUG, 3, 0, () -> 0.1);
        assertEquals(SetProps.ideals(hidden, vein, DUG, 3, 0.1 * Math.PI * 2), a.ideals());
        assertNotEquals(a.ideals(), SetProps.begun(hidden, vein, DUG, 3, 0, () -> 0.4).ideals());
        assertEquals(SetProps.ideals(open, vein, DUG, 3), SetProps.begun(open, vein, DUG, 3, 0, () -> { throw new AssertionError("drew with nothing hidden"); }).ideals());
    }

    @Test
    void aTakenFlawIsQuietAndTheTapTellsOfTheNext() {
        final Sounding.Settings s = Sounding.DEFAULT;
        final Anchor.Face a = new Anchor.Face(BlockPos.ZERO, net.minecraft.core.Direction.UP, 0.5F, 0.5F);
        final Anchor.Face b = new Anchor.Face(new BlockPos(2, 0, 0), net.minecraft.core.Direction.UP, 0.5F, 0.5F);
        assertEquals(s.bands().get(0), Sounding.answer(s, List.of(a, b), List.of(), a.world(), OPEN));
        assertEquals(s.bands().get(4), Sounding.answer(s, List.of(a, b), List.of(0), a.world(), OPEN), "two blocks from the other");
        assertEquals(s.clear(), Sounding.answer(s, List.of(a, b), List.of(0, 1), a.world(), OPEN), "none left");
    }

    @Test
    void aFlawUnderRockIsNeverHollow() {
        final Sounding.Settings s = Sounding.DEFAULT;
        final Anchor.Face a = new Anchor.Face(BlockPos.ZERO, net.minecraft.core.Direction.UP, 0.5F, 0.5F);
        final Sounding.Band near = Sounding.answer(s, List.of(a), List.of(), a.world(), f -> false);
        assertEquals(VeinSounds.DULL, near.sound());
        assertEquals(s.bands().get(2), near);
    }

    @Test
    void theHiddenPlacesTurnWithTheAngle() {
        final SetProps.Settings s = spikes("\"sounding\": {}").getOrThrow();
        final List<BlockPos> vein = box(5, 4, 5);
        assertEquals(SetProps.ideals(s, vein, DUG, 3), SetProps.ideals(s, vein, DUG, 3, 0));
        final java.util.Set<List<Anchor.Face>> kinds = new java.util.HashSet<>();
        for (int k = 0; k < 16; k++) {
            final List<Anchor.Face> at = SetProps.ideals(s, vein, DUG, 3, k * Math.PI / 8);
            assertEquals(3, new java.util.HashSet<>(at).size());
            assertEquals(at, SetProps.ideals(s, vein, DUG, 3, k * Math.PI / 8), "the same angle, the same places");
            kinds.add(at);
        }
        assertTrue(kinds.size() >= 12, "sixteen angles gave " + kinds.size() + " layouts");
    }

    @Test
    void soundingReadsItsDefaultsAndRefusesWhatWouldBreakIt() {
        assertEquals(Sounding.DEFAULT, spikes("\"sounding\": {}").getOrThrow().sounding().orElseThrow());
        assertTrue(spikes("\"count\": 3").getOrThrow().sounding().isEmpty());
        final Sounding.Settings own = spikes("\"sounding\": { \"bands\": [ { \"within\": 1, \"sound\": \"mypack:near\", \"pitch\": 0.5, \"dust\": 3, \"runs\": true, \"open\": true } ],"
                + " \"clear\": { \"sound\": \"mypack:far\" }, \"every_ticks\": 10 }").getOrThrow().sounding().orElseThrow();
        assertEquals(new Sounding.Band(1, ResourceLocation.parse("mypack:near"), 0.5F, 3, true, true), own.bands().get(0));
        assertEquals("mypack:far", own.clear().sound().toString());
        assertEquals(10, own.everyTicks());
        for (final String wrong : List.of("[]", "{ \"bands\": [] }", "{ \"bands\": [ { \"within\": 1 } ] }", "{ \"bands\": [ { \"sound\": \"mypack:a\" } ] }",
                "{ \"bands\": [ { \"within\": 1, \"sound\": \"mypack:a\" }, { \"within\": 1, \"sound\": \"mypack:b\" } ] }", "{ \"clear\": {} }", "{ \"loud\": true }")) {
            assertTrue(spikes("\"sounding\": " + wrong).error().isPresent(), wrong);
        }
        final String base = "{ \"prop\": { \"model\": \"mypack:heddle_prop/spike\" }, \"sounding\": {}, ";
        assertTrue(new SetProps().settings(new StepSettings(TestEnv.json(base + "\"take_back\": false }"), TestEnv.RULES, S, "spikes")).error().orElseThrow().message().contains("accuracy"));
        assertTrue(new SetProps().settings(new StepSettings(TestEnv.json(base + "\"score\": \"accuracy\" }"), TestEnv.RULES, S, "spikes")).error().orElseThrow().message().contains("take_back"));
    }

    @Test
    void tapsAreAnsweredAtMostEverySoOften() {
        final UUID p = UUID.randomUUID();
        assertFalse(Sounding.tooSoon(p, 100, 6));
        assertTrue(Sounding.tooSoon(p, 105, 6));
        assertFalse(Sounding.tooSoon(p, 106, 6));
        assertFalse(Sounding.tooSoon(UUID.randomUUID(), 106, 6), "each player their own");
        assertFalse(Sounding.tooSoon(p, 3, 6), "another world, earlier in its time");
    }

    // ---- wedges ----------------------------------------------------------------------------------------------------

    @Test
    void aBlowIsGoodOnAWedgeAboutAsSlackAsTheSlackest() {
        final Wedges.Settings w = Wedges.DEFAULT;
        assertTrue(Wedges.good(w, 1.5, List.of(1.5, 1.0, 3.0)));
        assertFalse(Wedges.good(w, 1.51, List.of(1.51, 1.0, 3.0)));
        assertTrue(Wedges.good(w, 0, List.of(0.0, 0.0)));
        HammerStep.State st = new HammerStep.State(Map.of());
        final List<String> all = List.of("p0", "p1");
        st = st.driven(w, "p0", 1, all);
        assertEquals(1, st.good());
        assertEquals(List.of(), st.strained());
        st = st.driven(w, "p0", 1, all).driven(w, "p0", 1, all);
        assertEquals(1, st.good());
        assertEquals(List.of("p0"), st.strained(), "named once");
        assertEquals(3, st.tightness("p0"), 1e-9);
        assertEquals(1 / 3.0, Wedges.score(st.good(), st.struck()), 1e-9);
        assertEquals(1, Wedges.score(0, 0));
    }

    @Test
    void aWedgeKeepsTheGripItsFirstBlowDrew() {
        final Wedges.Settings w = Wedges.DEFAULT;
        final List<String> all = List.of("p0", "p1");
        final HammerStep.State st = new HammerStep.State(Map.of()).blow(w, "p0", () -> 0, all).blow(w, "p1", () -> 1, all).blow(w, "p0", () -> 1, all);
        assertEquals(1.4, st.tightness("p0"), 1e-9, "0.7 twice, whatever the second blow would draw");
        assertEquals(1.5, st.tightness("p1"), 1e-9);
        assertEquals(Map.of("p0", 0.7, "p1", 1.5), st.grips());
    }

    @Test
    void aWedgeRingsHigherAsItTightensAndNoHigherOnceHome() {
        final Wedges.Settings w = Wedges.DEFAULT;
        assertEquals(0.7F, Wedges.pitch(w, 0), 1e-6);
        assertEquals(1.15F, Wedges.pitch(w, 2), 1e-6);
        assertEquals(1.6F, Wedges.pitch(w, 4), 1e-6);
        assertEquals(1.6F, Wedges.pitch(w, 5.2), 1e-6);
        assertFalse(Wedges.home(w, 3.99));
        assertTrue(Wedges.home(w, 4));
        assertEquals(0.7, Wedges.grip(w, 0), 1e-9);
        assertEquals(1.5, Wedges.grip(w, 1), 1e-9);
    }

    @Test
    void aWedgeReadsItsDefaultsAndStandsInPlaceOfBlows() {
        assertEquals(Wedges.DEFAULT, hammer(", \"wedge\": {}").getOrThrow().wedge().orElseThrow());
        assertTrue(hammer("").getOrThrow().wedge().isEmpty());
        final Wedges.Settings own = hammer(", \"wedge\": { \"grip\": [1, 2], \"home\": 6, \"even\": 1, \"pitch\": [0.5, 2], \"ring_sound\": \"mypack:r\", \"strain_sound\": \"mypack:s\" }").getOrThrow().wedge().orElseThrow();
        assertEquals(new Wedges.Settings(1, 2, 6, 1, 0.5F, 2F, ResourceLocation.parse("mypack:r"), ResourceLocation.parse("mypack:s")), own);
        for (final String wrong : List.of("[]", "{ \"grip\": [2, 1] }", "{ \"grip\": 1 }", "{ \"grip\": [1] }", "{ \"pitch\": [0.4, 1] }", "{ \"pitch\": [\"a\", 1] }", "{ \"home\": 0 }", "{ \"tight\": 1 }")) {
            assertTrue(hammer(", \"wedge\": " + wrong).error().isPresent(), wrong);
        }
        assertTrue(hammer(", \"blows\": 3, \"wedge\": {}").error().orElseThrow().message().contains("blows"));
    }

    @Test
    void theWedgesAreSavedAndAnOlderHammerStillReads() {
        final var codec = HammerStep.State.CODEC;
        final HammerStep.State st = new HammerStep.State(Map.of()).driven(Wedges.DEFAULT, "p0", 1.2, List.of("p0", "p1")).driven(Wedges.DEFAULT, "p0", 1.2, List.of("p0", "p1"));
        assertEquals(st, codec.parse(NbtOps.INSTANCE, codec.encodeStart(NbtOps.INSTANCE, st).getOrThrow()).getOrThrow());
        final net.minecraft.nbt.CompoundTag old = new net.minecraft.nbt.CompoundTag();
        final net.minecraft.nbt.CompoundTag blows = new net.minecraft.nbt.CompoundTag();
        blows.putInt("p1", 2);
        old.put("blows", blows);
        final var f = new HammerStep().state();
        assertEquals(2, f.format());
        final com.mojang.serialization.Dynamic<?> lifted = f.migration(1).apply(new com.mojang.serialization.Dynamic<>(NbtOps.INSTANCE, old));
        assertEquals(new HammerStep.State(Map.of("p1", 2)), f.codec().parse(lifted).getOrThrow());
    }

    // ---- listeners -------------------------------------------------------------------------------------------------

    private static final List<List<BlockPos>> VEINS = List.of(box(3, 3, 3), box(4, 3, 3), box(5, 2, 4), box(2, 6, 2), box(6, 3, 2));

    private static List<Anchor.Face> cells(final List<BlockPos> vein) {
        final List<Anchor.Face> out = new ArrayList<>();
        for (final VeinFaces.FaceRef f : VeinFaces.exposed(vein, DUG)) for (int cv = 0; cv < 3; cv++) for (int cu = 0; cu < 3; cu++) out.add(VeinFaces.cell(f.pos(), f.face(), 3, cu, cv));
        return out;
    }

    private static double set(final List<Anchor.Face> flaws, final List<Integer> taken, final Anchor.Face at) {
        final SetProps.Scored sc = SetProps.scored(flaws, taken, at, 1, false);
        if (sc.ideal() >= 0) taken.add(sc.ideal());
        return sc.accuracy();
    }

    /** Taps where a flaw could still be, going by the answers alone, and sets a spike at the lowest note. The spikes' score, and the taps it took. */
    private static double[] listen(final List<BlockPos> vein, final List<Anchor.Face> flaws, final Random rnd) {
        final Sounding.Settings s = Sounding.DEFAULT;
        final List<Anchor.Face> cells = cells(vein);
        final List<Integer> taken = new ArrayList<>();
        final java.util.Set<Anchor.Face> ruledOut = new java.util.HashSet<>();
        double sum = 0;
        int taps = 0;
        for (int spike = 0; spike < flaws.size(); spike++) {
            Anchor.Face best = null;
            double reach = Double.MAX_VALUE;
            for (int guard = 0; guard < 500; guard++) {
                final Anchor.Face b = best;
                final double r = reach;
                final List<Anchor.Face> could = cells.stream().filter(c -> !ruledOut.contains(c) && (b == null || c.world().distanceTo(b.world()) <= r)).toList();
                if (could.isEmpty()) break;
                final Anchor.Face at = could.get(rnd.nextInt(could.size()));
                final float u = Math.min(0.9999F, Math.max(0, at.u() + (rnd.nextFloat() - 0.5F) / 3)), v = Math.min(0.9999F, Math.max(0, at.v() + (rnd.nextFloat() - 0.5F) / 3));
                final Sounding.Band heard = Sounding.answer(s, flaws, taken, Sounding.judged(at.pos(), at.face(), u, v, 3), OPEN);
                taps++;
                final int i = s.bands().indexOf(heard);
                final double inside = i == 0 ? 0 : i < 0 ? 2.5 : s.bands().get(i - 1).within();
                for (final Anchor.Face c : cells) if (c.world().distanceTo(at.world()) <= inside) ruledOut.add(c);
                if (i >= 0 && heard.within() < reach) {
                    best = at;
                    reach = heard.within();
                }
                if (i == 0) break;
            }
            sum += best == null ? 0 : set(flaws, taken, best);
        }
        return new double[] {sum / flaws.size(), taps};
    }

    @Test
    void aListenerFindsTheFlawsAndAGuesserDoesNot() {
        final Random rnd = new Random(51);
        final SetProps.Settings s = spikes("\"sounding\": {}").getOrThrow();
        double heard = 0, guessed = 0, taps = 0;
        int n = 0, clean = 0;
        for (final List<BlockPos> vein : VEINS) {
            for (int k = 0; k < 60; k++, n++) {
                final List<Anchor.Face> flaws = SetProps.ideals(s, vein, DUG, 3, rnd.nextDouble() * Math.PI * 2);
                final double[] l = listen(vein, flaws, rnd);
                heard += l[0];
                taps += l[1];
                if (l[0] >= 0.8) clean++;
                final List<Anchor.Face> cells = cells(vein);
                final List<Integer> taken = new ArrayList<>();
                double g = 0;
                for (int i = 0; i < 3; i++) g += set(flaws, taken, cells.get(rnd.nextInt(cells.size())));
                guessed += g / 3;
            }
        }
        final String says = "heard " + heard / n + " (clean in " + clean + " of " + n + ", " + taps / n + " taps), guessed " + guessed / n;
        System.out.println("EarTest listener: " + says);
        assertTrue(clean >= n * 0.9, says);
        assertTrue(guessed / n <= 0.35, says);
        assertTrue(taps / n <= 60, says);
    }

    @Test
    void anEarForTheSlackestWedgeScoresAndAimlessBlowsDoNot() {
        final Random rnd = new Random(51);
        final Wedges.Settings w = Wedges.DEFAULT;
        double ear = 0, aimless = 0, oneByOne = 0;
        final int n = 400;
        for (int k = 0; k < n; k++) {
            final int wedges = 3 + k % 2;
            final double[] grips = rnd.doubles(wedges).map(d -> Wedges.grip(w, d)).toArray();
            ear += drive(w, grips, st -> {
                // hears each wedge a semitone off at most, and strikes the lowest
                int low = -1;
                double best = Double.MAX_VALUE;
                for (int i = 0; i < grips.length; i++) {
                    final double p = Wedges.pitch(w, st.tightness("p" + i)) * Math.pow(2, (rnd.nextDouble() * 2 - 1) / 12);
                    if (!Wedges.home(w, st.tightness("p" + i)) && p < best) {
                        best = p;
                        low = i;
                    }
                }
                return low;
            });
            aimless += drive(w, grips, st -> rnd.nextInt(grips.length));
            oneByOne += drive(w, grips, st -> 0);
        }
        final String says = "by ear " + ear / n + ", aimless " + aimless / n + ", one at a time " + oneByOne / n;
        System.out.println("EarTest wedges: " + says);
        assertTrue(ear / n >= 0.9, says);
        assertTrue(aimless / n <= 0.75, says);
        assertTrue(oneByOne / n <= 0.55, says);
    }

    private static double drive(final Wedges.Settings w, final double[] grips, final java.util.function.ToIntFunction<HammerStep.State> next) {
        HammerStep.State st = new HammerStep.State(Map.of());
        final List<String> all = new ArrayList<>();
        final Map<String, Double> g = new HashMap<>();
        for (int i = 0; i < grips.length; i++) {
            all.add("p" + i);
            g.put("p" + i, grips[i]);
        }
        for (int guard = 0; guard < 200; guard++) {
            final HammerStep.State now = st;
            final List<String> left = all.stream().filter(k -> !Wedges.home(w, now.tightness(k))).toList();
            if (left.isEmpty()) return Wedges.score(st.good(), st.struck());
            final String want = "p" + next.applyAsInt(st);
            st = st.driven(w, left.contains(want) ? want : left.get(0), g.get(left.contains(want) ? want : left.get(0)), all);
        }
        throw new AssertionError("never home");
    }

    @Test
    void theSoundsAreTheirOwn() {
        assertNotEquals(VeinSounds.RING, VeinSounds.DULL);
        assertEquals("stint:vein.hollow", Sounding.DEFAULT.bands().get(0).sound().toString());
    }
}
