package dev.acemagex.trellis.core.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import dev.acemagex.trellis.FakeHost;
import dev.acemagex.trellis.TestData;
import dev.acemagex.trellis.core.rules.Kinds.Mode;
import dev.acemagex.trellis.core.rules.Kinds.Purchase;
import dev.acemagex.trellis.core.rules.TileState.Top;
import java.util.List;
import java.util.Random;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

/** The checkpoint round-trips and a resumed session plays on exactly as the one it came from. */
class CheckpointTest {

    /** A busy, careless player: every second a few acts on random tiles in random modes, decided from its own random. */
    static void chaos(final GardenSession s, final Random r) {
        for (int k = 0; k < 4; k++) {
            final Tile t = new Tile(r.nextInt(s.width()), r.nextInt(s.depth()));
            final int what = r.nextInt(8);
            final GardenAct act = switch (what) {
                case 0 -> new GardenAct.Use(Mode.MATTOCK, t);
                case 1, 2 -> new GardenAct.Use(Mode.WATERING_CAN, t);
                case 3 -> new GardenAct.Use(Mode.SCYTHE, t);
                case 4 -> new GardenAct.Use(Mode.FIST, t);
                case 5 -> new GardenAct.Plant(t, s.four.get(r.nextInt(4)), false);
                case 6 -> new GardenAct.Brush(t, new Tile(t.x() + 1, t.z()));
                default -> new GardenAct.Buy(Purchase.values()[r.nextInt(4)], Mode.CHARGED[r.nextInt(3)]);
            };
            s.act(FakeHost.ALEX, act);
        }
        for (final PestState p : List.copyOf(s.pests())) if (r.nextInt(3) == 0) s.act(FakeHost.ALEX, new GardenAct.HitPest(p.id()));
        PestWalker.step(s, r.nextInt(s.width()), r.nextInt(s.depth()));
    }

    private static void play(final GardenSession s, final Random r, final int seconds) {
        for (int k = 0; k < seconds && !s.over(); k++) {
            chaos(s, r);
            for (int t = 0; t < GardenSession.TPS; t++) s.tick();
        }
    }

    @Test
    void aResumedSessionPlaysOnExactlyAsTheOriginal() {
        final FakeHost host = new FakeHost();
        final GardenSession a = GardenSession.begin(TestData.ids("wyrdrose", "glimmerbean", "brindlewort", "ashblossom"), 16, 16, 77,
                TestData.data(), host).session();
        a.mana = 200;
        play(a, new Random(1), 150);
        assertTrue(a.pests().size() > 0 || countWeeds(a) > 0, "a busy board to save");
        final GardenState saved = a.checkpoint();
        final JsonElement json = GardenState.CODEC.encodeStart(JsonOps.INSTANCE, saved).getOrThrow();
        final GardenState back = GardenState.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(saved, back, "JSON round trip");
        final Tag nbt = GardenState.CODEC.encodeStart(NbtOps.INSTANCE, saved).getOrThrow();
        assertEquals(saved, GardenState.CODEC.parse(NbtOps.INSTANCE, nbt).getOrThrow(), "NBT round trip");

        final FakeHost host2 = new FakeHost();
        final GardenSession b = GardenSession.resume(back, TestData.data(), host2);
        assertTrue(host2.placements.isEmpty(), "a resume places nothing");
        assertTrue(host2.pests.isEmpty(), "and spawns no pest");
        assertEquals(saved, b.checkpoint());
        play(a, new Random(2), 100);
        play(b, new Random(2), 100);
        assertEquals(a.checkpoint(), b.checkpoint(), "2,000 ticks later, the same board");
        // the control: a different random path diverges
        final GardenSession c = GardenSession.resume(back, TestData.data(), new FakeHost());
        play(c, new Random(3), 100);
        assertNotEquals(a.checkpoint(), c.checkpoint());
    }

    private static int countWeeds(final GardenSession s) {
        int n = 0;
        for (final GardenSession.Cell c : s.cells) if (c.top instanceof Top.Weed) n++;
        return n;
    }

    @Test
    void chargesNeverPassTheCapAndRefillOnlyWhileTicked() {
        final Boards b = Boards.tier1();
        for (int k = 0; k < 3; k++) b.act(new GardenAct.Use(Mode.MATTOCK, new Tile(2 + k, 3)));
        assertEquals(0, b.s.available(Mode.MATTOCK));
        // no ticks: the session is unheld, nothing refills however long the world runs
        assertEquals(0, b.s.available(Mode.MATTOCK));
        b.seconds(60);
        assertEquals(3, b.s.available(Mode.MATTOCK), "back to the cap, never past it");
        b.seconds(60);
        assertEquals(3, b.s.available(Mode.MATTOCK));
        assertEquals(3, b.s.view().charges().get(0).available());
    }

    /** A garden's checkpoint that names one thing the data no longer has is refused whole, whatever it is. */
    @Test
    void aResumeIsRefusedForAnythingItNamesThatNoLongerLoads() {
        final GardenSession s = GardenSession.begin(TestData.ids("emberpod", "dewcap", "glimmerbean", "hushmoss"), 12, 12, 3, TestData.data(), new FakeHost()).session();
        s.testPutPlant(new Tile(2, 2), TestData.id("dewcap"));
        final GardenState st = s.checkpoint();
        assertEquals(st, GardenSession.resume(st, TestData.data(), new FakeHost()).checkpoint(), "the control: as it is, it resumes");
        final GardenState.Economy e = st.economy();

        final List<GardenState.SeedRec> hand = new java.util.ArrayList<>(e.hand());
        hand.add(new GardenState.SeedRec("gone:seed", true, 1, 1));
        refused("gone:seed", new GardenState(st.meta(), new GardenState.Economy(e.mana(), e.trowelUses(), e.weedAcc(), e.pestAcc(), e.charges(), hand, e.grown()), st.cells(), st.polls(), st.pests()));
        refused("gone:child", new GardenState(st.meta(), e, st.cells(), List.of(new GardenState.PollRec(2, 2, 2, 2, "gone:child", 5, 1)), st.pests()));
        refused("gone:pest", new GardenState(st.meta(), e, st.cells(), st.polls(),
                List.of(GardenState.PestRec.of(new PestState(new java.util.UUID(1, 2), "gone:pest", 1, 1, 1, false, null, 0)))));
        final List<GardenState.CellRec> cells = new java.util.ArrayList<>(st.cells());
        cells.set(14, new GardenState.CellRec(false, false, false, 4, 1, "gone:weed", 9, java.util.Optional.empty()));
        refused("gone:weed", new GardenState(st.meta(), e, cells, st.polls(), st.pests()));
    }

    private static void refused(final String what, final GardenState st) {
        final IllegalStateException ex = org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
                () -> GardenSession.resume(st, TestData.data(), new FakeHost()), what);
        assertTrue(ex.getMessage().contains(what), ex.getMessage());
    }
}
