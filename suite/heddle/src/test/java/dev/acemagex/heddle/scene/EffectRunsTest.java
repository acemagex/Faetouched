package dev.acemagex.heddle.scene;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.EffectCall;
import dev.acemagex.heddle.api.EffectRun;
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
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Effect runs without the game (0.11.0, suite/heddle/docs/scenes-picking-and-effects.md): forms, limits, the line, the file's keys, the server's book. */
class EffectRunsTest {

    private static final ResourceKey<Level> OVER = ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld"));
    private static final ResourceLocation FX = ResourceLocation.fromNamespaceAndPath("heddle", "test_burst");
    private static final UUID MOB = UUID.fromString("00000000-0000-0000-0000-0000000000b0");
    private static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-0000000000a0");
    private static final UUID OTHER = UUID.fromString("00000000-0000-0000-0000-0000000000a1");

    private static EffectCall atPoint(final double x, final double y, final double z) {
        return EffectCall.at(FX, new Anchor.Point(OVER, new Vec3(x, y, z)));
    }

    @Test
    void runsRoundTripInBothForms() {
        final EffectRun timed = EffectRun.timed(atPoint(1, 64, 1).withColour(0xFF3366CC).withScale(2F), 40);
        final EffectRun line = EffectRun.between(atPoint(0, 64, 0), new Anchor.Point(OVER, new Vec3(10, 70, 0)));
        final EffectRun onMob = EffectRun.timed(EffectCall.at(FX, new Anchor.EntityPoint(MOB, -1, new Vec3(0, 1, 0), new Vec3(0, 1, 0))), 100);
        for (final EffectRun r : List.of(timed, line, onMob, EffectRun.once(atPoint(3, 4, 5)))) {
            final ByteBuf b = Unpooled.buffer();
            EffectRun.STREAM_CODEC.encode(b, r);
            assertEquals(r, EffectRun.STREAM_CODEC.decode(b));
            assertEquals(r, EffectRun.CODEC.parse(JsonOps.INSTANCE, EffectRun.CODEC.encodeStart(JsonOps.INSTANCE, r).getOrThrow()).getOrThrow());
        }
        final ScenePayloads.EffectRunMsg m = new ScenePayloads.EffectRunMsg(7, timed, 12);
        final ByteBuf b = Unpooled.buffer();
        ScenePayloads.EffectRunMsg.STREAM_CODEC.encode(b, m);
        assertEquals(m, ScenePayloads.EffectRunMsg.STREAM_CODEC.decode(b));
        assertEquals(TargetIdentity.POINT_KIND, timed.call().target().kind(), "a free point's call goes under heddle:point");
        assertEquals(EffectCall.ENTITY_KIND, onMob.call().target().kind(), "an entity's call with no target under heddle:entity");
    }

    @Test
    void runsKeepTheirLimits() {
        assertThrows(IllegalArgumentException.class, () -> EffectRun.timed(atPoint(0, 0, 0), -1));
        assertThrows(IllegalArgumentException.class, () -> EffectRun.timed(atPoint(0, 0, 0), EffectRun.MAX_TICKS + 1));
        assertThrows(IllegalArgumentException.class, () -> EffectRun.between(atPoint(0, 0, 0), new Anchor.ZonePoint(Vec3.ZERO, Direction.UP)),
                "a zone point needs a zone target");
        final com.google.gson.JsonObject stored = EffectRun.CODEC.encodeStart(JsonOps.INSTANCE, EffectRun.timed(atPoint(0, 0, 0), 5)).getOrThrow().getAsJsonObject();
        stored.addProperty("ticks", 99999);
        assertTrue(EffectRun.CODEC.parse(JsonOps.INSTANCE, stored).error().isPresent(), "a stored run over the limit is refused, not thrown");
    }

    @Test
    void aLineHasAPointEveryStepBothEndsAndACap() {
        final List<Vec3> l = EffectFile.linePoints(Vec3.ZERO, new Vec3(2, 0, 0), 0.5F);
        assertEquals(5, l.size(), "0, 0.5, 1, 1.5, 2");
        assertEquals(Vec3.ZERO, l.get(0));
        assertEquals(new Vec3(2, 0, 0), l.get(4));
        assertEquals(2, EffectFile.linePoints(Vec3.ZERO, new Vec3(0.2, 0, 0), 0.5F).size(), "a line shorter than its step: both ends");
        assertEquals(EffectFile.MAX_LINE_POINTS, EffectFile.linePoints(Vec3.ZERO, new Vec3(500, 0, 0), 0.1F).size(), "capped");
        assertEquals(1, EffectFile.linePoints(Vec3.ZERO, Vec3.ZERO, 0.5F).size(), "no length: one point");
    }

    @Test
    void aTimedRunReplaysEveryRepeatTicksAndEnds() {   // the analyst's and the review's: the schedule, as the client counts it
        final RunCountdown c = new RunCountdown(12, 5);
        final StringBuilder s = new StringBuilder();
        RunCountdown.Step step;
        do {
            step = c.tick(5);
            s.append(step.name().charAt(0));
        } while (step != RunCountdown.Step.END);
        assertEquals("WWWWDWWWWDWE", s.toString(), "drawn at once by the caller, then every 5 ticks, ended after 12");
        final RunCountdown odd = new RunCountdown(3, 0);
        assertEquals(RunCountdown.Step.DRAW, odd.tick(0), "a repeat under 1 is taken as 1");
    }

    @Test
    void aRunStandsStillWhileTheGameDoes() {
        final RunCountdown c = new RunCountdown(12, 5);
        for (int i = 0; i < 4; i++) assertEquals(RunCountdown.Step.WAIT, c.tick(5, false));
        for (int i = 0; i < 100; i++) assertEquals(RunCountdown.Step.WAIT, c.tick(5, true), "paused, tick " + i);
        assertEquals(8, c.left(), "the server counts nothing meanwhile either");
        assertEquals(RunCountdown.Step.DRAW, c.tick(5, false), "and it goes on where it stood");
    }

    @Test
    void theFileReadsItsNewKeysAndRefusesBadOnes() {
        final String burst = "\"particles\":[{\"particle\":{\"type\":\"minecraft:crit\"}}]";
        final EffectFile plain = EffectFile.read(JsonParser.parseString("{" + burst + "}")).getOrThrow();
        assertEquals(EffectFile.Line.DEFAULT, plain.line());
        assertEquals(5, plain.repeat());
        final EffectFile f = EffectFile.read(JsonParser.parseString("{" + burst + ",\"line\":{\"step\":0.25,\"count\":3},\"repeat\":10,\"beam_width\":0.3}")).getOrThrow();
        assertEquals(new EffectFile.Line(0.25F, 3), f.line());
        assertEquals(10, f.repeat());
        assertEquals(0.3F, f.beamWidth(), 1e-6);
        for (final String bad : List.of("\"line\":{\"step\":0.05}", "\"line\":{\"count\":17}", "\"line\":{\"width\":1}", "\"repeat\":0", "\"repeat\":\"5\"",
                "\"beam_width\":3", "\"line\":[1]")) {
            assertTrue(EffectFile.read(JsonParser.parseString("{" + burst + "," + bad + "}")).error().isPresent(), bad);
        }
    }

    @Test
    void theBookSendsLateTrackersWhatIsLeftButNeverTheExcepted() {
        final RunBook book = new RunBook();
        final EffectRun here = EffectRun.timed(atPoint(20, 64, 20), 100);
        final EffectRun onMob = EffectRun.timed(EffectCall.at(FX, new Anchor.EntityPoint(MOB, -1, Vec3.ZERO, new Vec3(0, 1, 0))), 100);
        final EffectRun face = EffectRun.timed(new EffectCall(FX, TargetIdentity.of(ResourceLocation.fromNamespaceAndPath("heddle", "block_blob"), OVER,
                new TargetId.AtBlock(new BlockPos(40, 64, 40))), new Anchor.Face(new BlockPos(40, 64, 40), Direction.UP, 0.5F, 0.5F), 0, 1F), 100);
        book.add(new RunBook.Live(1, here, 1100, PLAYER));
        book.add(new RunBook.Live(2, onMob, 1100, null));
        book.add(new RunBook.Live(3, face, 1100, null));
        assertEquals(List.of(), book.inChunk(new ChunkPos(1, 1), PLAYER, 1000), "the excepted player never gets it late");
        assertEquals(1, book.inChunk(new ChunkPos(1, 1), OTHER, 1000).size(), "another player does");
        assertEquals(40, book.inChunk(new ChunkPos(1, 1), OTHER, 1060).get(0).ticksLeft(1060), "with the ticks left");
        assertEquals(3, book.inChunk(new ChunkPos(2, 2), OTHER, 1000).get(0).id(), "a face's chunk");
        assertEquals(2, book.onEntity(MOB, OTHER, 1000).get(0).id(), "a run on an entity, to its new tracker");
        assertEquals(List.of(), book.inChunk(new ChunkPos(1, 1), OTHER, 1100), "over at its end");
        assertEquals(List.of(1L, 2L, 3L), book.expire(1100));
        assertEquals(0, book.size());
        assertEquals(Optional.empty(), RunBook.chunkOf(onMob), "an entity's run goes with its entity, not a chunk");
    }
}
