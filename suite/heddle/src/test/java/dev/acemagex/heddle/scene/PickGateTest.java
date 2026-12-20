package dev.acemagex.heddle.scene;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * The server's checks on picks (api-sketch-0.10.md, section 4): a stroke's order and the cancel a new press gives, the
 * server's own cancel, the times, the rate, the reach with its slack (and an entity's lead), an unknown handler, a dead
 * player, a target in another level, a sample on another entity. Every report is built and then sent through the
 * mod's own codec, as a real one arrives.
 */
class PickGateTest {

    private static final TargetIdentity BLOB = TargetIdentity.of(ResourceLocation.fromNamespaceAndPath("heddle", "block_blob"),
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld")), new TargetId.AtBlock(BlockPos.ZERO));
    private static final ResourceLocation SCENE = ResourceLocation.fromNamespaceAndPath("heddle", "test_scene");
    private static final long MS = 1_000_000L;

    private static PickReport sent(final PickPhase phase, final int stroke, final float u, final int millis) {
        return sent(new PickReport(SCENE, BLOB, "v", PickButton.ATTACK, phase, stroke,
                List.of(PickSample.hit(new Anchor.Face(BlockPos.ZERO, Direction.UP, u, 0.5F), Direction.UP, 0, millis))));
    }

    private static PickReport sent(final PickReport r) {
        final ByteBuf b = Unpooled.buffer();
        ScenePayloads.Pick.STREAM_CODEC.encode(b, new ScenePayloads.Pick(r));
        return ScenePayloads.Pick.STREAM_CODEC.decode(b).report();
    }

    private static PickGate.World world(final Vec3 eye, final double reach, final long now) {
        return new PickGate.World(true, true, true, Optional.empty(), eye, reach, a -> Optional.of(((Anchor.Face) a).world()), u -> 0.0, now);
    }

    private static boolean ok(final PickGate.Result r) {
        return r.refused().isEmpty();
    }

    @Test
    void aStrokeRunsPressSamplesRelease() {
        final PickGate g = new PickGate();
        final Vec3 eye = new Vec3(0.5, 2.6, 0.5);
        assertTrue(!ok(g.check(sent(PickPhase.SAMPLES, 1, 0.5F, 0), world(eye, 4.5, 0))), "samples before a press");
        assertTrue(ok(g.check(sent(PickPhase.PRESS, 1, 0.5F, 0), world(eye, 4.5, 0))));
        assertEquals(1, g.open());
        assertTrue(ok(g.check(sent(PickPhase.SAMPLES, 1, 0.6F, 50), world(eye, 4.5, 60 * MS))));
        assertTrue(!ok(g.check(sent(PickPhase.SAMPLES, 2, 0.6F, 60), world(eye, 4.5, 70 * MS))), "another stroke's samples");
        assertTrue(ok(g.check(sent(PickPhase.RELEASE, 1, 0.7F, 100), world(eye, 4.5, 120 * MS))));
        assertEquals(-1, g.open());
        assertTrue(!ok(g.check(sent(PickPhase.RELEASE, 1, 0.7F, 100), world(eye, 4.5, 130 * MS))), "a second release");
        // a new press ends an open stroke with a cancel to the handler, built from its last sample
        assertTrue(ok(g.check(sent(PickPhase.PRESS, 3, 0.5F, 0), world(eye, 4.5, 200 * MS))));
        final PickGate.Result again = g.check(sent(PickPhase.PRESS, 4, 0.5F, 0), world(eye, 4.5, 210 * MS));
        assertTrue(ok(again));
        assertEquals(PickPhase.CANCEL, again.cancelled().orElseThrow().phase());
        assertEquals(3, again.cancelled().orElseThrow().stroke());
        assertEquals(4, g.open());
        // the server's own end: logout, death, travel
        assertEquals(4, g.cancelOpen().orElseThrow().stroke());
        assertTrue(g.cancelOpen().isEmpty());
        // a client's cancel ends its stroke
        assertTrue(ok(g.check(sent(PickPhase.PRESS, 5, 0.5F, 0), world(eye, 4.5, 300 * MS))));
        assertTrue(ok(g.check(sent(PickPhase.CANCEL, 5, 0.5F, 10), world(eye, 4.5, 320 * MS))));
        assertEquals(-1, g.open());
    }

    @Test
    void aClickOpensNoStrokeAndAStrokesReportsAreItsOwn() {
        final PickGate g = new PickGate();
        final Vec3 eye = new Vec3(0.5, 2.6, 0.5);
        assertTrue(ok(g.check(sent(PickPhase.CLICK, 1, 0.5F, 0), world(eye, 4.5, 0))));
        assertEquals(-1, g.open(), "a click is a press alone");
        assertTrue(g.cancelOpen().isEmpty(), "so nothing cancels it later");
        // a stroke's samples naming another volume or button are refused
        assertTrue(ok(g.check(sent(PickPhase.PRESS, 2, 0.5F, 0), world(eye, 4.5, 10 * MS))));
        final PickSample s = PickSample.hit(new Anchor.Face(BlockPos.ZERO, Direction.UP, 0.5F, 0.5F), Direction.UP, 0, 20);
        assertTrue(!ok(g.check(sent(new PickReport(SCENE, BLOB, "other", PickButton.ATTACK, PickPhase.SAMPLES, 2, List.of(s))), world(eye, 4.5, 30 * MS))));
        assertTrue(!ok(g.check(sent(new PickReport(SCENE, BLOB, "v", PickButton.USE, PickPhase.SAMPLES, 2, List.of(s))), world(eye, 4.5, 40 * MS))));
        assertTrue(ok(g.check(sent(new PickReport(SCENE, BLOB, "v", PickButton.ATTACK, PickPhase.SAMPLES, 2, List.of(s))), world(eye, 4.5, 50 * MS))));
    }

    @Test
    void timesNeverGoBackNorRunAhead() {
        final PickGate g = new PickGate();
        final Vec3 eye = new Vec3(0.5, 2.6, 0.5);
        assertTrue(ok(g.check(sent(PickPhase.PRESS, 1, 0.5F, 0), world(eye, 4.5, 0))));
        assertTrue(ok(g.check(sent(PickPhase.SAMPLES, 1, 0.5F, 200), world(eye, 4.5, 100 * MS))), "within the 500 ms slack");
        assertTrue(!ok(g.check(sent(PickPhase.SAMPLES, 1, 0.5F, 150), world(eye, 4.5, 200 * MS))), "back in time");
        assertTrue(!ok(g.check(sent(PickPhase.SAMPLES, 1, 0.5F, 2000), world(eye, 4.5, 300 * MS))), "ahead of the server");
    }

    @Test
    void reachCountsItsSlack() {
        final PickGate g = new PickGate();
        // the sample sits at (0.5, 1, 0.5); an eye 5.4 above it, a reach of 4.5, plus 1 of slack: passes; 5.6: refused
        assertTrue(ok(g.check(sent(PickPhase.PRESS, 1, 0.5F, 0), world(new Vec3(0.5, 6.4, 0.5), 4.5, 0))));
        assertTrue(!ok(g.check(sent(PickPhase.PRESS, 2, 0.5F, 0), world(new Vec3(0.5, 6.6, 0.5), 4.5, 1))));
        // a place not loaded is refused
        assertTrue(!ok(g.check(sent(PickPhase.PRESS, 3, 0.5F, 0), new PickGate.World(true, true, true, Optional.empty(), Vec3.ZERO, 4.5,
                a -> Optional.empty(), u -> 0.0, 2))));
    }

    @Test
    void anEntityPointGetsItsLeadAndMustBeTheTarget() {
        final UUID log = UUID.randomUUID();
        final TargetIdentity onLog = TargetIdentity.ofEntity(ResourceLocation.fromNamespaceAndPath("heddle", "entity"), log);
        final PickReport r = sent(new PickReport(SCENE, onLog, "v", PickButton.USE, PickPhase.PRESS, 1,
                List.of(PickSample.hit(new Anchor.EntityPoint(log, -1, Vec3.ZERO, new Vec3(0, 1, 0)), Direction.UP, 0, 0))));
        final Vec3 eye = new Vec3(0, 0, 0);
        final Vec3 entityAt = new Vec3(7.0, 0, 0);   // 7 away: reach 4.5 + 1 is short; with 0.4 a tick of lead, 4.5 + 1 + 2.4 reaches
        final PickGate.World still = new PickGate.World(true, true, true, Optional.of(log), eye, 4.5, a -> Optional.of(entityAt), u -> 0.0, 0);
        assertTrue(!ok(new PickGate().check(r, still)));
        final PickGate.World moving = new PickGate.World(true, true, true, Optional.of(log), eye, 4.5, a -> Optional.of(entityAt), u -> 0.4, 0);
        assertTrue(ok(new PickGate().check(r, moving)));
        final PickGate.World another = new PickGate.World(true, true, true, Optional.of(UUID.randomUUID()), eye, 4.5, a -> Optional.of(entityAt), u -> 0.4, 0);
        assertTrue(!ok(new PickGate().check(r, another)), "a sample on another entity than the target");
    }

    @Test
    void theRateIsCapped() {
        final PickGate g = new PickGate();
        final Vec3 eye = new Vec3(0.5, 2.6, 0.5);
        int passed = 0;
        for (int i = 0; i < 60; i++) if (ok(g.check(sent(PickPhase.PRESS, i, 0.5F, 0), world(eye, 4.5, i * MS)))) passed++;
        assertEquals(PickGate.PER_SECOND, passed, "60 in 60 ms, 40 let through");
        assertTrue(ok(g.check(sent(PickPhase.PRESS, 100, 0.5F, 0), world(eye, 4.5, 2_000 * MS))), "a second later the window has passed");
    }

    @Test
    void theWorldCanRefuse() {
        final Vec3 eye = new Vec3(0.5, 2.6, 0.5);
        final PickReport r = sent(PickPhase.PRESS, 1, 0.5F, 0);
        // each refusal names its own kind, so the server logs once per player and kind, not once per first word
        assertEquals(PickGate.Refusal.HANDLER, new PickGate().check(r, new PickGate.World(false, true, true, Optional.empty(), eye, 4.5, a -> Optional.of(Vec3.ZERO), u -> 0.0, 0)).kind().orElseThrow());
        assertEquals(PickGate.Refusal.PLAYER, new PickGate().check(r, new PickGate.World(true, false, true, Optional.empty(), eye, 4.5, a -> Optional.of(Vec3.ZERO), u -> 0.0, 0)).kind().orElseThrow());
        assertEquals(PickGate.Refusal.LEVEL, new PickGate().check(r, new PickGate.World(true, true, false, Optional.empty(), eye, 4.5, a -> Optional.of(Vec3.ZERO), u -> 0.0, 0)).kind().orElseThrow());
        assertEquals(PickGate.Refusal.PLACE, new PickGate().check(r, new PickGate.World(true, true, true, Optional.empty(), eye, 4.5, a -> Optional.empty(), u -> 0.0, 0)).kind().orElseThrow());
        assertEquals(PickGate.Refusal.REACH, new PickGate().check(r, new PickGate.World(true, true, true, Optional.empty(), new Vec3(0, 50, 0), 4.5, a -> Optional.of(Vec3.ZERO), u -> 0.0, 0)).kind().orElseThrow());
    }
}
