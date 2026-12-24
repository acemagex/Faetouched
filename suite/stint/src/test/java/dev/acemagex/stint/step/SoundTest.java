package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.stint.TestEnv;
import dev.acemagex.stint.api.StepSettings;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Stint 0.17.0: {@code stint:sound}, one hidden flaw found by tapping, and one blow. */
class SoundTest {

    private static final ResourceLocation S = ResourceLocation.parse("mypack:seq");

    private static List<BlockPos> box(final int x, final int y, final int z) {
        final List<BlockPos> out = new ArrayList<>();
        for (int j = 0; j < y; j++) for (int k = 0; k < z; k++) for (int i = 0; i < x; i++) out.add(new BlockPos(i, j, k));
        return out;
    }

    private static com.mojang.serialization.DataResult<SoundStep.Settings> read(final String json) {
        return new SoundStep().settings(new StepSettings(TestEnv.json(json), TestEnv.RULES, S, "sound"));
    }

    @Test
    void itsSettings() {
        assertEquals(new SoundStep.Settings(3, 1, Optional.empty(), Sounding.DEFAULT), read("{}").getOrThrow());
        final SoundStep.Settings s = read("{ \"grid\": 2, \"radius\": 1.5, \"sound\": \"mypack:blow\", \"sounding\": { \"every_ticks\": 9 } }").getOrThrow();
        assertEquals(2, s.grid());
        assertEquals(1.5, s.radius());
        assertEquals("mypack:blow", s.sound().orElseThrow().toString());
        assertEquals(9, s.sounding().everyTicks());
        assertTrue(read("{ \"count\": 1 }").error().isPresent());
        assertTrue(read("{ \"radius\": 0 }").error().isPresent());
        assertTrue(read("{ \"sounding\": 3 }").error().isPresent());
    }

    private static dev.acemagex.stint.data.StintData load(final String kind, final String more) {
        final ResourceLocation t = ResourceLocation.parse("mypack:target");
        return dev.acemagex.stint.data.StintData.readAll(
                java.util.Map.of(t, TestEnv.json("{ \"format\": 1, \"kind\": \"" + kind + "\", \"floor\": \"none\", \"sequence\": \"mypack:seq\" }")),
                java.util.Map.of(S, TestEnv.json("{ \"format\": 1, \"steps\": [ { \"id\": \"sound\", \"type\": \"stint:sound\"" + more + " }, { \"id\": \"end\", \"type\": \"test:plain\" } ] }")), TestEnv.ENV, m -> { });
    }

    @Test
    void itIsNeverOptional() {
        assertTrue(load("block_blob", "").sequence(S).isPresent());
        final var d = load("block_blob", ", \"optional\": true");
        assertTrue(d.sequence(S).isEmpty());
        assertTrue(d.refused().get(0).contains("never optional"), d.refused().toString());
    }

    @Test
    void onlyATargetOfBlocksHidesAFlaw() {
        assertEquals(1, load("block_blob", "").targets().size());
        for (final String kind : List.of("zone", "entity")) {
            final var d = load(kind, "");
            assertTrue(d.targets().isEmpty(), kind);
            assertTrue(d.refused().get(0).contains("made of blocks"), d.refused().toString());
        }
    }

    @Test
    void theFlawLiesOnAnOpenFaceAndAnyOfThem() {
        final List<BlockPos> vein = box(3, 2, 3);
        // rock on every side but the top
        final Set<Anchor.Face> seen = new HashSet<>();
        for (int k = 0; k < 81; k++) {
            final double d = (k + 0.5) / 81;
            seen.add(SoundStep.hidden(vein, p -> p.getY() < 2, 3, () -> d).orElseThrow());
        }
        assertEquals(81, seen.size(), "nine faces of nine cells, each as likely");
        assertTrue(seen.stream().allMatch(f -> f.face() == Direction.UP && f.pos().getY() == 1));
        assertTrue(SoundStep.hidden(vein, p -> p.getY() < 2, 3, () -> 1).isPresent(), "a draw of 1 stays in the list");
    }

    @Test
    void aVeinCoveredAllRoundStillHidesOne() {
        assertTrue(SoundStep.hidden(box(2, 2, 2), p -> true, 3, () -> 0.5).isPresent());
    }

    @Test
    void theBlowIsScoredByItsDistance() {
        final Anchor.Face flaw = new Anchor.Face(BlockPos.ZERO, Direction.UP, 0.5F, 0.5F);
        assertEquals(1, SoundStep.score(Optional.of(flaw), flaw.world(), 1), 1e-9);
        assertEquals(0.5, SoundStep.score(Optional.of(flaw), flaw.world().add(1, 0, 0), 2), 1e-9);
        assertEquals(0, SoundStep.score(Optional.of(flaw), flaw.world().add(3, 0, 0), 2), 1e-9);
        assertEquals(0, SoundStep.score(Optional.empty(), flaw.world(), 2), 1e-9);
    }

    @Test
    void whatIsHiddenAndHeardIsSaved() {
        final SoundStep.State st = new SoundStep.State(Optional.of(new Anchor.Face(new BlockPos(1, 2, 3), Direction.WEST, 0.5F, 0.5F)), true);
        final var codec = new SoundStep().state().codec();
        assertEquals(st, codec.parse(NbtOps.INSTANCE, codec.encodeStart(NbtOps.INSTANCE, st).getOrThrow()).getOrThrow());
        assertFalse(new SoundStep().state().codec().parse(NbtOps.INSTANCE, new net.minecraft.nbt.CompoundTag()).getOrThrow().heard());
    }

    /** Taps where the flaw could still be, going by the answers alone, until the lowest note; and a blow at random beside it. */
    @Test
    void aListenerFindsItAndAGuesserDoesNot() {
        final Random rnd = new Random(51);
        final Sounding.Settings s = Sounding.DEFAULT;
        double heard = 0, guessed = 0, taps = 0;
        int n = 0;
        for (final List<BlockPos> vein : List.of(box(2, 2, 2), box(3, 3, 3), box(5, 2, 4), box(2, 6, 2))) {
            final List<Anchor.Face> cells = new ArrayList<>();
            for (final VeinFaces.FaceRef f : VeinFaces.exposed(vein, p -> false)) for (int v = 0; v < 3; v++) for (int u = 0; u < 3; u++) cells.add(VeinFaces.cell(f.pos(), f.face(), 3, u, v));
            for (int k = 0; k < 60; k++, n++) {
                final Anchor.Face flaw = SoundStep.hidden(vein, p -> false, 3, rnd::nextDouble).orElseThrow();
                List<Anchor.Face> could = cells;
                Anchor.Face at = null;
                for (int i = -1; i != 0 && !could.isEmpty(); taps++) {
                    at = could.get(rnd.nextInt(could.size()));
                    final Anchor.Face here = at;
                    i = s.bands().indexOf(Sounding.answer(s, List.of(flaw), List.of(), at.world(), f -> true));
                    final double most = i < 0 ? Double.MAX_VALUE : s.bands().get(i).within(), least = i < 0 ? 2.5 : i == 0 ? -1 : s.bands().get(i - 1).within();
                    could = could.stream().filter(c -> c.world().distanceTo(here.world()) <= most && c.world().distanceTo(here.world()) > least).toList();
                }
                heard += SoundStep.score(Optional.of(flaw), at.world(), 1);
                guessed += SoundStep.score(Optional.of(flaw), cells.get(rnd.nextInt(cells.size())).world(), 1);
            }
        }
        final String says = "heard " + heard / n + " in " + taps / n + " taps, guessed " + guessed / n;
        System.out.println("SoundTest listener: " + says);
        assertTrue(heard / n >= 0.99, says);
        assertTrue(guessed / n <= 0.3, says);
        assertTrue(taps / n <= 20, says);
    }
}
