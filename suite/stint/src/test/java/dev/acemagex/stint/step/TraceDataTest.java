package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.DataResult;
import dev.acemagex.stint.TestEnv;
import dev.acemagex.stint.api.StepSettings;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** 0.7.0 (docs/data-formats-carving-and-patterns.md): {@code stint:trace}'s settings read and refused at load, and its shown data's size. */
class TraceDataTest {

    private static final ResourceLocation S = ResourceLocation.parse("mypack:seq");
    private static final String PATH = "\"path\": { \"type\": \"stint:points\", \"paths\": [ [[0, 1, 0], [1, 1, 0]] ] }";

    private static DataResult<TraceStep.Settings> read(final String json) {
        final TraceStep step = new TraceStep(id -> id.equals(PointsSource.ID) ? Optional.of(PointsSource.INSTANCE) : Optional.empty());
        return step.settings(new StepSettings(TestEnv.json(json), TestEnv.RULES, S, "trace"));
    }

    private static TraceStep.Settings ok(final String json) {
        final DataResult<TraceStep.Settings> r = read(json);
        assertTrue(r.error().isEmpty(), () -> json + " was refused: " + r.error().map(e -> e.message()).orElse(""));
        return r.result().orElseThrow();
    }

    private static void refused(final String why, final String json) {
        assertTrue(read(json).error().isPresent(), why + ": " + json);
    }

    @Test
    void theDefaultsAreTheSecondTrialsTolerance() {
        final TraceStep.Settings s = ok("{ " + PATH + " }");
        assertEquals(0.06, s.tolerance(), 1e-12);
        assertEquals(0.95, s.complete(), 1e-12);
        assertEquals(PointsSource.ID, s.source());
        assertEquals(TraceStep.Look.DEFAULT, s.look());
        assertEquals(1, ((List<?>) s.sourceSettings()).size(), "the source's own settings, read by the source");
    }

    @Test
    void theBoundsAreInclusive() {
        assertEquals(0.01, ok("{ " + PATH + ", \"tolerance\": 0.01 }").tolerance(), 1e-12);
        assertEquals(1.0, ok("{ " + PATH + ", \"tolerance\": 1 }").tolerance(), 1e-12);
        assertEquals(0.1, ok("{ " + PATH + ", \"complete\": 0.1 }").complete(), 1e-12);
        assertEquals(1.0, ok("{ " + PATH + ", \"complete\": 1 }").complete(), 1e-12);
        refused("tolerance below 0.01", "{ " + PATH + ", \"tolerance\": 0.009 }");
        refused("tolerance above 1", "{ " + PATH + ", \"tolerance\": 1.01 }");
        refused("complete below 0.1", "{ " + PATH + ", \"complete\": 0.09 }");
        refused("complete above 1", "{ " + PATH + ", \"complete\": 1.01 }");
        refused("tolerance a string", "{ " + PATH + ", \"tolerance\": \"0.06\" }");
    }

    @Test
    void theLookReadsAsNumbers() {
        final TraceStep.Settings s = ok("{ " + PATH + ", \"look\": { \"guide_colour\": 4294967295, \"stroke_colour\": -16711936, \"width\": 0.1 } }");
        assertEquals(-1, s.look().guide());
        assertEquals(-16711936, s.look().stroke());
        assertEquals(0.1F, s.look().width(), 1e-6);
        refused("an unknown look key", "{ " + PATH + ", \"look\": { \"colour\": 1 } }");
        refused("a look width past 0.5", "{ " + PATH + ", \"look\": { \"width\": 0.6 } }");
    }

    @Test
    void aStrokeNamesItsTicksAndIsAbsentByDefault() {
        assertEquals(OptionalInt.empty(), ok("{ " + PATH + " }").within());
        assertEquals(OptionalInt.of(1), ok("{ " + PATH + ", \"stroke\": { \"within\": 1 } }").within());
        assertEquals(OptionalInt.of(1200), ok("{ " + PATH + ", \"stroke\": { \"within\": 1200 } }").within());
        refused("a stroke with no time", "{ " + PATH + ", \"stroke\": { } }");
        refused("no ticks", "{ " + PATH + ", \"stroke\": { \"within\": 0 } }");
        refused("more than a minute", "{ " + PATH + ", \"stroke\": { \"within\": 1201 } }");
        refused("half a tick", "{ " + PATH + ", \"stroke\": { \"within\": 2.5 } }");
        refused("a number for the stroke", "{ " + PATH + ", \"stroke\": 20 }");
        refused("an unknown key", "{ " + PATH + ", \"stroke\": { \"within\": 20, \"strokes\": 2 } }");
    }

    @Test
    void thePathNamesARegisteredSource() {
        refused("an unknown path type", "{ \"path\": { \"type\": \"stint:nowhere\", \"paths\": [ [[0, 1, 0], [1, 1, 0]] ] } }");
        refused("a path with no type", "{ \"path\": { \"paths\": [ [[0, 1, 0], [1, 1, 0]] ] } }");
        refused("a type that is no ID", "{ \"path\": { \"type\": 5, \"paths\": [ [[0, 1, 0], [1, 1, 0]] ] } }");
        refused("no path", "{ \"tolerance\": 0.1 }");
        refused("a path that is no object", "{ \"path\": [ [[0, 1, 0], [1, 1, 0]] ] }");
        refused("the source refuses its settings", "{ \"path\": { \"type\": \"stint:points\", \"paths\": [] } }");
        refused("the source refuses a key", "{ \"path\": { \"type\": \"stint:points\", \"paths\": [ [[0, 1, 0], [1, 1, 0]] ], \"surprise\": 1 } }");
        refused("an unknown key beside path", "{ " + PATH + ", \"speed\": 1 }");
    }

    /**
     * The shown data of a trace at its bounds (16 paths of 16 points, a 2,048-station covered bitset) stays under 4,096
     * bytes written as NBT: the quantised form, shaped as {@code TraceStep.shown} shapes it.
     */
    @Test
    void theShownDataAtItsBoundsIsUnderFourKiB() throws IOException {
        final Vec3 origin = new Vec3(100, 64, -200);
        final CompoundTag t = new CompoundTag();
        t.putDouble("tolerance", 0.06);
        t.putDouble("complete", 0.95);
        t.putInt("samples", 1_000_000);
        t.putInt("on", 999_999);
        t.putDouble("ox", origin.x);
        t.putDouble("oy", origin.y);
        t.putDouble("oz", origin.z);
        final ListTag paths = new ListTag();
        for (int p = 0; p < 16; p++) {
            final List<Vec3> pts = new ArrayList<>();
            for (int i = 0; i < 16; i++) pts.add(origin.add(i * 0.5 - 4, p * 0.25, 3.0 - i * 0.1));
            final short[] q = Tracing.quantise(pts, origin);
            final byte[] b = new byte[q.length * 2];
            for (int i = 0; i < q.length; i++) {
                b[2 * i] = (byte) (q[i] >> 8);
                b[2 * i + 1] = (byte) q[i];
            }
            final CompoundTag pt = new CompoundTag();
            pt.put("q", new ByteArrayTag(b));
            pt.put("f", new ByteArrayTag(new byte[pts.size()]));
            paths.add(pt);
        }
        t.put("paths", paths);
        final long[] covered = new long[32];
        java.util.Arrays.fill(covered, -1L);
        t.put("covered", new LongArrayTag(covered));
        final CompoundTag look = new CompoundTag();
        look.putInt("guide", 0x90E6D7B0);
        look.putInt("stroke", 0xE0FFC832);
        look.putFloat("width", 0.04F);
        t.put("look", look);
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        NbtIo.write(t, new DataOutputStream(out));
        assertTrue(out.size() < 4_096, "the shown data is " + out.size() + " bytes");
        assertTrue(out.size() > 2_000, "the sketch's count of 16 x 16 points and 256 bytes of coverage holds: " + out.size());
    }

    @Test
    void theLooksColoursReadInEitherSpellingAndNotInBoth() {
        final TraceStep.Settings s = ok("{ " + PATH + ", \"look\": { \"guide_color\": 5, \"stroke_color\": 6 } }");
        assertEquals(5, s.look().guide());
        assertEquals(6, s.look().stroke());
        refused("both guides", "{ " + PATH + ", \"look\": { \"guide_color\": 5, \"guide_colour\": 5 } }");
        refused("both strokes", "{ " + PATH + ", \"look\": { \"stroke_color\": 6, \"stroke_colour\": 6 } }");
    }
}
