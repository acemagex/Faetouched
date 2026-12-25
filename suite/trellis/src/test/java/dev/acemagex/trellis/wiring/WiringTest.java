package dev.acemagex.trellis.wiring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.Codec;
import dev.acemagex.stint.api.LiveContext;
import dev.acemagex.trellis.FakeHost;
import dev.acemagex.trellis.TestData;
import dev.acemagex.trellis.core.rules.GardenAct;
import dev.acemagex.trellis.core.rules.GardenData;
import dev.acemagex.trellis.core.rules.GardenSession;
import dev.acemagex.trellis.core.rules.GardenState;
import dev.acemagex.trellis.core.rules.GardenView;
import dev.acemagex.trellis.core.rules.Kinds.Mode;
import dev.acemagex.trellis.core.rules.Kinds.Purchase;
import dev.acemagex.trellis.core.rules.PestState;
import dev.acemagex.trellis.core.rules.Tile;
import dev.acemagex.trellis.core.world.Unlocks;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** What the wiring does that needs no game: its wire forms, what Stint keeps of a garden, and whose call the host speaks to. */
class WiringTest {

    private static <T> T through(final StreamCodec<ByteBuf, T> codec, final T value) {
        final ByteBuf b = Unpooled.buffer();
        codec.encode(b, value);
        final T back = codec.decode(b);
        assertEquals(0, b.readableBytes(), "nothing left over");
        return back;
    }

    private static <T> T saved(final Codec<T> codec, final T value) {
        final Tag t = codec.encodeStart(NbtOps.INSTANCE, value).getOrThrow();
        return codec.parse(NbtOps.INSTANCE, t).getOrThrow();
    }

    // ---- where the sockets hang -------------------------------------------------------------------------------------

    @Test
    void theSocketsHangWithinReachHoweverLargeThePlotAndFaceTheirPlayer() {
        final BlockPos a = new BlockPos(0, 64, 0);
        for (final int side : new int[] {6, 26}) {
            for (final double[] at : new double[][] {{-1.5, -1.5}, {side + 1, side + 1}, {side / 2.0, -2}, {side / 2.0, side / 2.0}}) {
                final Vec3 player = new Vec3(at[0], 65, at[1]);
                final SeedSockets.Place p = SeedSockets.Place.of(player, a, a.offset(side - 1, 0, side - 1));
                final Vec3 back = player.subtract(p.origin()).multiply(1, 0, 1);
                assertEquals(2, back.length(), 1e-6);
                assertEquals(66.1, p.origin().y, 1e-6);
                assertEquals(0, p.right().dot(back), 1e-6, "the sockets lie across the way they are looked at");
                final double turn = Math.toRadians(p.yaw());
                assertEquals(1, back.normalize().dot(new Vec3(Math.sin(turn), 0, Math.cos(turn))), 1e-6, "their faces look at the player");
            }
        }
    }

    // ---- the wire ---------------------------------------------------------------------------------------------------

    @Test
    void aClientSendsAPurchaseOrAPlantingAndNothingElse() {
        for (final GardenAct act : List.of(new GardenAct.Plant(new Tile(3, 25), "mypack:dewcap", true), new GardenAct.Plant(new Tile(-1, 0), "mypack:dewcap", false),
                new GardenAct.Buy(Purchase.SUMMON, null), new GardenAct.Buy(Purchase.RAISE, Mode.SCYTHE), new GardenAct.Buy(Purchase.TROWEL, Mode.MATTOCK))) {
            assertEquals(act, through(GardenCodecs.ACTS, act));
        }
        final UUID pest = new UUID(1, 2);
        final Tile t = new Tile(1, 1);
        for (final GardenAct act : List.of(new GardenAct.Use(Mode.FIST, t), new GardenAct.Brush(t, t), new GardenAct.Trowel(t, t),
                new GardenAct.HitPest(pest), new GardenAct.PestReport(pest, new PestState.Report.Gone()))) {
            assertThrows(EncoderException.class, () -> GardenCodecs.ACTS.encode(Unpooled.buffer(), act), act.toString());
        }
        for (final byte[] forged : List.of(new byte[] {2}, new byte[] {-1}, new byte[] {1, 4, 0}, new byte[] {1, 0, 7})) {
            assertThrows(DecoderException.class, () -> GardenCodecs.ACTS.decode(Unpooled.wrappedBuffer(forged)));
        }
    }

    @Test
    void aViewGoesThroughWholeAndTheLargestIsWithinStintsFourKilobytes() {
        final List<GardenView.Charges> charges = new ArrayList<>();
        for (int i = 0; i < 3; i++) charges.add(new GardenView.Charges(40, 8, 32, List.of(300, 300, 300, 300, 300, 300, 300, 300)));
        final List<GardenView.Seeds> hand = new ArrayList<>();
        // every species of the starting data, brought and bred at each of three rounds
        for (final String s : TestData.data().species().keySet()) for (int r = 0; r < 4; r++) hand.add(new GardenView.Seeds(s, r > 0, r, 99));
        final GardenView large = new GardenView(11, 3, 2, 100_000, charges, 99, hand, true, false);
        assertEquals(large, through(GardenCodecs.VIEW, large));
        final ByteBuf b = Unpooled.buffer();
        GardenCodecs.VIEW.encode(b, large);
        assertTrue(b.readableBytes() <= 4096, "a view of " + b.readableBytes() + " bytes");
        final GardenView plain = new GardenView(1, 1, 0, 10, List.of(), 0, List.of(), false, true);
        assertEquals(plain, through(GardenCodecs.VIEW, plain));
    }

    // ---- what Stint keeps -------------------------------------------------------------------------------------------

    private static GardenSession begun(final dev.acemagex.trellis.core.rules.GardenHost host) {
        return GardenSession.begin(TestData.ids("dewcap", "glimmerbean", "thimbleroot", "hushmoss"), 12, 12, 5, TestData.data(), host).session();
    }

    @Test
    void aRunIsEmptyThenRunningAndIsSavedAsItStands() {
        final GardenRun empty = new GardenRun();
        assertTrue(empty.session().isEmpty());
        final Tag none = GardenRun.CODEC.encodeStart(NbtOps.INSTANCE, empty).getOrThrow();
        assertTrue(((CompoundTag) none).isEmpty(), "a garden not begun has no state: " + none);
        assertThrows(IllegalStateException.class, () -> saved(GardenRun.CODEC, empty).resume(TestData.data()));

        final GardenSession s = begun(new FakeHost());
        empty.begun(s);
        assertSame(s, empty.session().orElseThrow());
        assertSame(s, empty.resume(TestData.data()), "a running session is never made again");
        final GardenState before = s.checkpoint();
        for (int i = 0; i < 50; i++) s.tick();
        final GardenState now = s.checkpoint();
        assertTrue(!now.equals(before));
        final GardenRun back = saved(GardenRun.CODEC, empty);
        assertEquals(now, back.state().orElseThrow(), "saved as it stands, not as it began");
        assertTrue(back.session().isEmpty(), "made only when asked");
        final GardenSession again = back.resume(TestData.data());
        assertNotSame(s, again);
        assertSame(again, back.resume(TestData.data()), "once made, the same one on every call");
        assertEquals(now, again.checkpoint());
        assertThrows(IllegalStateException.class, () -> {
            for (int i = 0; i < 10; i++) again.tick();
        }, "outside a call of Stint's it has nobody to tell");
        back.host.during(context(new ArrayList<>()), () -> {
            for (int i = 0; i < 10; i++) again.tick();
            return null;
        });
        assertEquals(again.checkpoint(), back.state().orElseThrow(), "a garden played on is saved as it stands now");
    }

    @Test
    void aRunItsDataCannotCarryKeepsItsStateAndIsMadeOnceTheDataIsBack() {
        final GardenRun run = new GardenRun();
        run.begun(begun(new FakeHost()));
        final GardenState was = run.state().orElseThrow();
        final GardenRun back = saved(GardenRun.CODEC, run);
        assertThrows(IllegalStateException.class, () -> back.resume(GardenData.EMPTY));
        assertTrue(back.session().isEmpty());
        assertEquals(was, saved(GardenRun.CODEC, back).state().orElseThrow(), "written again as it was read");
        assertEquals(was, back.resume(TestData.data()).checkpoint());
    }

    // ---- the host ---------------------------------------------------------------------------------------------------

    /** A context that only notes what it was sent. */
    @SuppressWarnings("unchecked")
    private static LiveContext<?, GardenRun, GardenView> context(final List<Object> sent) {
        return (LiveContext<?, GardenRun, GardenView>) Proxy.newProxyInstance(WiringTest.class.getClassLoader(), new Class<?>[] {LiveContext.class}, (p, m, args) -> {
            if (m.getName().equals("send")) {
                sent.add(args[0]);
                return null;
            }
            if (m.getName().equals("holders")) return Set.of();
            throw new UnsupportedOperationException(m.getName());
        });
    }

    @Test
    void theHostSpeaksOnlyInsideACallAndToThatCall() {
        final StintHost host = new StintHost();
        final GardenView v = new GardenView(1, 1, 0, 10, List.of(), 0, List.of(), false, false);
        assertThrows(IllegalStateException.class, () -> host.send(v));
        final List<Object> outer = new ArrayList<>();
        final List<Object> inner = new ArrayList<>();
        final String said = host.during(context(outer), () -> {
            host.send(v);
            assertThrows(IllegalArgumentException.class, () -> host.during(context(inner), () -> {
                host.send(v);
                throw new IllegalArgumentException("broke");
            }));
            host.send(v);
            return "done";
        });
        assertEquals("done", said);
        assertEquals(2, outer.size(), "the outer call is spoken to again once the inner one is over, even broken");
        assertEquals(1, inner.size());
        assertThrows(IllegalStateException.class, host::holders, "and nobody after");
    }

    // ---- the unlocks' saved form ------------------------------------------------------------------------------------

    @Test
    void unlocksAreSavedSortedAndOnceEach() {
        final Set<String> back = saved(Unlocks.CODEC, Set.of("b:two", "a:one"));
        assertEquals(List.of("a:one", "b:two"), List.copyOf(back));
        assertEquals(Set.of("a:one", "b:two"), through(Unlocks.STREAM_CODEC, back));
        assertEquals(Set.of(), saved(Unlocks.CODEC, Set.of()));
    }
}
