package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import dev.acemagex.stint.TestEnv;
import dev.acemagex.stint.data.Readers;
import dev.acemagex.stint.data.StintData;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * 0.7.0, after the review of e63fd8d7: the carve step's shown data at its bounds stays within a step's 4 KiB (each
 * member's own block sent as one int, never its ID), and an optional carve or trace step is refused at load.
 */
class CarveShownAndLoadTest {

    private static int bytes(final CompoundTag t) throws IOException {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        NbtIo.write(t, new DataOutputStream(out));
        return out.size();
    }

    @Test
    void theShownDataAtItsBoundsStaysUnderFourKibibytes() throws IOException {
        final List<int[]> boxes = new ArrayList<>();
        for (int i = 0; i < CarveStep.MAX_BOXES; i++) boxes.add(new int[] {0, 0, 0, 64, 64, 64});
        final List<Long> members = new ArrayList<>();
        final List<String> blocks = new ArrayList<>();
        final int[] guide = new int[64];
        for (int i = 0; i < 64; i++) {
            members.add(new BlockPos(30_000_000 - i, 300, -30_000_000 + i).asLong());
            // the longest IDs a pack could name: 64 of them, each 100 characters
            blocks.add("averyverylongmodnamespace:" + "x".repeat(74 - String.valueOf(i).length()) + i);
            guide[i] = i;
        }
        final CarveStep.Settings blocksAt1 = new CarveStep.Settings(1, boxes, Optional.of(ResourceLocation.parse("minecraft:raw_gold_block")), Optional.empty(), Optional.empty(), false, CarveStep.Look.DEFAULT);
        final CarveStep.State st = new CarveStep.State(Long.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, -1L, members, blocks, Optional.empty());
        final int n1 = bytes(CarveStep.shownTag(blocksAt1, st, guide));
        assertTrue(n1 < 4096, "resolution 1 at its bounds: " + n1 + " bytes");
        final List<int[]> boxes16 = new ArrayList<>();
        for (int i = 0; i < CarveStep.MAX_BOXES; i++) boxes16.add(new int[] {0, 0, 0, 16, 16, 16});
        final CarveStep.Settings at16 = new CarveStep.Settings(16, boxes16, Optional.empty(), Optional.empty(), Optional.empty(), false,
                new CarveStep.Look(ResourceLocation.parse("averyverylongmodnamespace:" + "y".repeat(200)), ResourceLocation.parse("averyverylongmodnamespace:" + "z".repeat(200)), -1));
        final CarveStep.Settings patterned = new CarveStep.Settings(16, List.of(), Optional.empty(), Optional.empty(), Optional.of(ResourceLocation.parse("mypack:ember")), false, at16.look());
        final dev.acemagex.heddle.api.CellMask mask = dev.acemagex.heddle.api.CellGrid.full(16, 16, 32, 16).mask();
        final CompoundTag withMask = CarveStep.shownTag(patterned, new CarveStep.State(1, 1, 0, 0, 0, List.of(), List.of(), Optional.of(mask)), new int[0]);
        assertTrue(bytes(withMask) < 4096, "a pattern at its bounds: " + bytes(withMask) + " bytes");
        assertTrue(withMask.contains("guide_mask") && !withMask.contains("guide"), "its cells, and no boxes");
        final int n16 = bytes(CarveStep.shownTag(at16, new CarveStep.State(1, 1, 0, 0, 0, List.of(), List.of(), Optional.empty()), new int[0]));
        assertTrue(n16 < 4096, "resolution 16 at its bounds: " + n16 + " bytes");
    }

    private static List<String> load(final String type) {
        final Readers.Env env = new Readers.Env(TestEnv.ENV.rules(), id -> id.equals(CarveStep.ID) ? Optional.of(new CarveStep())
                : id.equals(TraceStep.ID) ? Optional.of(new TraceStep(s -> s.equals(PointsSource.ID) ? Optional.of(PointsSource.INSTANCE) : Optional.empty()))
                : TestEnv.ENV.types().apply(id), TestEnv.ENV.targets());
        final String settings = type.equals("stint:carve")
                ? "{ \"resolution\": 16, \"guide\": { \"boxes\": [[7, 0, 7, 9, 16, 9]] } }"
                : "{ \"path\": { \"type\": \"stint:points\", \"paths\": [ [[0, 0, 0], [1, 0, 0]] ] } }";
        final String seq = "{ \"format\": 1, \"steps\": [ { \"id\": \"a\", \"type\": \"" + type + "\", \"optional\": true, \"settings\": " + settings + " },"
                + " { \"id\": \"b\", \"type\": \"test:plain\" } ] }";
        final List<String> log = new ArrayList<>();
        final Map<ResourceLocation, JsonElement> seqs = Map.of(ResourceLocation.parse("mypack:seq"), TestEnv.json(seq));
        final StintData d = StintData.readAll(Map.of(), seqs, env, log::add);
        assertTrue(d.sequence(ResourceLocation.parse("mypack:seq")).isEmpty(), type + " optional: the sequence should be refused");
        return log;
    }

    @Test
    void anOptionalCarveOrTraceStepIsRefusedAtLoad() {
        assertTrue(load("stint:carve").get(0).contains("never optional"), "carve");
        assertTrue(load("stint:trace").get(0).contains("never optional"), "trace");
    }
}
