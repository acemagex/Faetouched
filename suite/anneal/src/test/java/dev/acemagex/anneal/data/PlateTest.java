package dev.acemagex.anneal.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.acemagex.heddle.api.Sheet;
import dev.acemagex.stint.api.marks.MarkPlan;
import dev.acemagex.stint.api.marks.MarkState;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** A work's {@code plate}: the knee that the server rows play, and what is refused. */
class PlateTest {

    private static final Path KNEE = Path.of(System.getProperty("anneal.data")).resolveSibling("anneal_test/data/anneal_test/anneal/work/knee.json");

    private static JsonObject knee() {
        try {
            final JsonObject o = JsonParser.parseString(Files.readString(KNEE)).getAsJsonObject();
            // read by Definitions, before the rest
            o.remove("format");
            return o;
        } catch (final IOException e) {
            throw new AssertionError(e);
        }
    }

    private static DataResult<WorkFile<String>> read(final JsonObject o) {
        return WorkFile.codec(Codec.STRING).parse(JsonOps.INSTANCE, o);
    }

    private static void refused(final Consumer<JsonObject> change, final String why) {
        final JsonObject o = knee();
        change.accept(o);
        final String said = read(o).error().map(DataResult.Error::message).orElse("nothing: it loaded");
        assertTrue(said.contains(why), "\"" + why + "\" in: " + said);
    }

    private static Consumer<JsonObject> plate(final String key, final String json) {
        return o -> o.getAsJsonObject("plate").add(key, JsonParser.parseString(json));
    }

    @Test
    void theKneeLoadsAndIsSentWhole() {
        final WorkFile<String> work = read(knee()).getOrThrow();
        final Plate plate = work.plate().orElseThrow();
        assertEquals(6, plate.plan().marks().size());
        assertEquals(work.shaping().blows(), plate.plan().blows());
        assertEquals(4, plate.plan().dents().most(), "what the file leaves out");
        assertTrue(plate.stake().model().isEmpty());
        final Codec<WorkFile<String>> codec = WorkFile.codec(Codec.STRING);
        assertEquals(work, codec.parse(JsonOps.INSTANCE, codec.encodeStart(JsonOps.INSTANCE, work).getOrThrow()).getOrThrow());
    }

    /** Over the whole of its head the stake stays under the metal, whatever was done to the sheet. */
    @Test
    void theStakeNeverSticksOutThroughTheSheet() {
        final Plate plate = read(knee()).getOrThrow().plate().orElseThrow();
        final MarkPlan plan = plate.plan();
        assertEquals(0, plate.stake().sink(plan.sheet(MarkState.START)), 1e-9, "a flat sheet rests on it");
        MarkState s = plan.strike(MarkState.START, new Vec3(0.09, 0, 0.03)).after();
        assertEquals(1, s.dents().size());
        for (int blow = 0; blow <= plan.blows(); blow++) {
            final Sheet sheet = plan.sheet(s);
            final double top = -plan.form().thick() - plate.stake().sink(sheet);
            for (int k = 0; k < 400; k++) {
                final double far = Plate.Stake.HEAD * (k % 20) / 19, way = 2 * Math.PI * (k / 20) / 20;
                final Sheet.Spot over = sheet.at(far * Math.cos(way), far * Math.sin(way)).orElseThrow();
                assertTrue(over.point().y - plan.form().thick() >= top - 1e-6, "after " + blow + " blows, " + far + " from the middle");
            }
            if (blow < plan.blows()) s = plan.strike(s, plan.place(s, plan.due(s).orElseThrow())).after();
        }
        assertTrue(plate.stake().sink(plan.sheet(s)) > 0.02, "the finished knee pushes it down");
    }

    @Test
    void whatCannotBeHammeredIsRefused() {
        refused(o -> o.addProperty("blows", 11), "blows: 11, but the plate's marks take 12 together");
        refused(o -> o.add("quench", JsonParser.parseString("{ \"soft\": 0.3, \"warp\": 0.3 }")), "quench: a plate");
        refused(plate("marks", "[ { \"at\": [0.3, 0], \"hits\": 12 } ]"), "is not on the sheet");
        refused(plate("marks", "[ { \"at\": [0, 0], \"hits\": 6 }, { \"at\": [0], \"hits\": 6 } ]"), "too short");
        refused(plate("stake", "{ \"height\": 0.2, \"model\": \"minecraft:block/anvil\" }"), "heddle_prop/");
        refused(plate("steps", "3"), "steps");
        refused(o -> o.getAsJsonObject("plate").getAsJsonObject("form").add("bow", JsonParser.parseString("[0.6, 0.1]")), "bow");
    }
}
