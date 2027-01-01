package dev.acemagex.stint.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.acemagex.stint.TestEnv;
import dev.acemagex.stint.data.Defs.SequenceFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 0.16.0: where a {@code stint:trace} may be optional: alone among Stint's steps between two required ones, told from the file. */
class OptionalTraceTest {

    @BeforeAll
    static void theGamesItems() {
        if (LoadingModList.get() == null) LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static final ResourceLocation S = ResourceLocation.parse("mypack:seq");
    private static final Pattern OTHERS = Pattern.compile("\"type\":\"(?!heddle:|stint:)");
    private static final String MARK = "{ \"id\": \"mark\", \"type\": \"stint:mark\" }";
    private static final String SPIKES = "{ \"id\": \"spikes\", \"type\": \"stint:set_props\", \"settings\": { \"prop\": { \"model\": \"mypack:heddle_prop/spike\" }, \"count\": 3 } }";

    private static String line(final String id, final String type, final boolean optional) {
        return "{ \"id\": \"" + id + "\", \"type\": \"" + type + "\", \"optional\": " + optional + ", \"settings\": { \"path\": { \"type\": \"stint:web\", \"along\": \"spikes\" } } }";
    }

    private static String trace(final String id) {
        return line(id, "stint:trace", true);
    }

    private static String plain(final String id, final boolean optional) {
        return "{ \"id\": \"" + id + "\", \"type\": \"test:plain\", \"optional\": " + optional + " }";
    }

    private static String hammer(final String id) {
        return "{ \"id\": \"" + id + "\", \"type\": \"stint:hammer\", \"settings\": { \"props\": \"spikes\" } }";
    }

    private static final String FLAW = "{ \"id\": \"flaw\", \"type\": \"stint:sound\" }";
    private static final String DRIVE = "{ \"id\": \"drive\", \"type\": \"stint:drive\", \"settings\": { \"props\": \"spikes\" } }";

    /** A step with more keys. */
    private static String with(final String step, final String more) {
        return step.substring(0, step.lastIndexOf(" }")) + more;
    }

    private static Optional<SequenceFile> read(final List<String> log, final String more, final String... steps) {
        final JsonElement json = TestEnv.json("{ \"format\": 1, \"steps\": [ " + MARK + ", " + SPIKES + ", " + String.join(", ", steps) + " ]" + more + " }");
        return StintData.readAll(Map.of(), Map.of(S, json), TestEnv.ENV, log::add).sequence(S);
    }

    private static SequenceFile loads(final String... steps) {
        final List<String> log = new ArrayList<>();
        return read(log, "", steps).orElseThrow(() -> new AssertionError(log.toString()));
    }

    /** Refused with a line that names both. */
    private static void refused(final String one, final String other, final String... steps) {
        final List<String> log = new ArrayList<>();
        assertTrue(read(log, "", steps).isEmpty(), one + " and " + other + " can be open at once, and loaded");
        assertTrue(log.toString().contains("steps " + one + " and " + other + " could be open at once"), "not named: " + log);
    }

    @Test
    void anOptionalTraceMayBeAloneBesideAnotherModsSteps() {
        assertEquals(List.of(false, false, true, false), loads(trace("line"), plain("go", false)).optionals());
        loads(plain("look", true), trace("line"), plain("listen", true), plain("go", false));
    }

    @Test
    void tracesWithARequiredStepBetweenThemNeverMeet() {
        loads(trace("line"), plain("go", false), trace("other"), plain("end", false));
        loads(line("first", "stint:trace", false), trace("line"), plain("go", false), line("last", "stint:trace", false));
    }

    @Test
    void tracesThatCouldBeOpenTogetherAreRefusedByName() {
        refused("line", "other", trace("line"), trace("other"), plain("go", false));
        refused("line", "other", trace("line"), plain("look", true), trace("other"), plain("go", false));
        refused("line", "last", trace("line"), line("last", "stint:trace", false));
        refused("line", "last", trace("line"), plain("look", true), line("last", "stint:trace", false));
        // needs that exclude each other are asked as each step begins, and may both have been true by then
        final String needs = ", \"needs\": { \"type\": \"heddle:tool_can\", \"ability\": \"pickaxe_dig\" } }";
        final String not = ", \"needs\": { \"type\": \"heddle:not\", \"condition\": { \"type\": \"heddle:tool_can\", \"ability\": \"pickaxe_dig\" } } }";
        refused("line", "other", with(trace("line"), needs), with(trace("other"), not), plain("go", false));
        // after a stretch that is as it should be
        refused("two", "three", trace("one"), plain("go", false), trace("two"), trace("three"), plain("end", false));
    }

    @Test
    void norMayAnotherStepOfStintsThatTakesClicksBeOpenBesideIt() {
        refused("line", "hammer", trace("line"), hammer("hammer"));
        refused("line", "cut", trace("line"), line("cut", "stint:chisel", false));
        refused("line", "flaw", trace("line"), FLAW);
        loads(trace("line"), plain("go", false), hammer("hammer"));
        loads(trace("line"), plain("go", false), FLAW);
        // one that takes none may
        loads(trace("line"), DRIVE);
        loads(DRIVE.replace("\"stint:drive\"", "\"stint:drive\", \"optional\": true"), trace("line"), plain("go", false));
    }

    /** A step type of Stint's that is added later must say here whether it takes clicks, or an optional trace could stand beside it. */
    @Test
    void everyStepOfStintsOwnIsKnownToTakeClicksOrNone() throws Exception {
        final String source = Files.readString(Path.of(System.getProperty("stint.sources"), "dev/acemagex/stint/Stint.java"));
        final Matcher m = Pattern.compile("e\\.stepType\\((?:[\\w.]*\\.)?(\\w+)\\.ID,").matcher(source);
        final Set<String> clicked = new TreeSet<>();
        final Set<String> others = new TreeSet<>();
        int read = 0;
        while (m.find()) {
            read++;
            final ResourceLocation id = (ResourceLocation) Class.forName("dev.acemagex.stint." + (m.group(1).startsWith("Test") ? "test." : m.group(1).equals("LinkStep") ? "link." : "step.") + m.group(1)).getField("ID").get(null);
            (Readers.CLICKED.contains(id) ? clicked : others).add(m.group(1));
        }
        assertEquals(source.split("stepType\\(", -1).length - 1, read, "a step registered in another way of writing, which this test does not see");
        assertEquals(Set.of("Mark", "Drive", "TestOpen"), others, "steps that take no click");
        assertEquals(Readers.CLICKED.size(), clicked.size(), "a step in the list that Stint does not register: " + clicked);
    }

    @Test
    void aFinishRunsAlongNoLineThatMayBeSkipped() {
        final List<String> log = new ArrayList<>();
        assertTrue(read(log, ", \"finish\": { \"along\": \"line\" }", trace("line"), plain("go", false)).isEmpty());
        assertTrue(log.toString().contains("names a required stint:chisel or stint:trace step"), log.toString());
    }

    @Test
    void aChiselIsStillNeverOptional() {
        final List<String> log = new ArrayList<>();
        assertTrue(read(log, "", line("cut", "stint:chisel", true), plain("go", false)).isEmpty());
        assertTrue(log.toString().contains("never optional"), log.toString());
    }

    /**
     * Every sequence of the pack around this suite loads. Left out are its yields, which are other mods', its tools, which name blocks
     * of a running game, what a stint:link step makes of what (the pack's own items), and what a step needs where a condition of another mod's or of the pack's own is in it. A copy of the suite
     * alone has none. A sequence with a step of another mod of the suite (Pollard's felled log) is left out, and named in the output: only a
     * running game has that step. Its own steps of Stint's must be known all the same.
     */
    @Test
    void thePacksOwnSequencesLoad() throws Exception {
        final Path data = Path.of(System.getProperty("stint.sources")).resolve("../../../../../minecraft/kubejs/data").normalize();
        assumeTrue(Files.isDirectory(data), "no pack around this copy: " + data);
        final Path suite = data.resolve("../../../suite").normalize();
        final List<String> skipped = new ArrayList<>();
        int read = 0;
        try (Stream<Path> files = Files.walk(data)) {
            for (final Path f : files.filter(p -> p.toString().endsWith(".json") && p.toString().replace('\\', '/').contains("/stint/sequence/")).toList()) {
                final JsonObject json = JsonParser.parseString(Files.readString(f)).getAsJsonObject();
                if (hasStepOfAnotherMod(json, suite, f)) {
                    skipped.add(data.relativize(f).toString());
                    continue;
                }
                json.remove("yield");
                for (final JsonElement step : json.getAsJsonArray("steps")) {
                    if (step.getAsJsonObject().has("settings")) step.getAsJsonObject().getAsJsonObject("settings").remove("tool");
                    if (step.getAsJsonObject().get("type").getAsString().equals("stint:link")) {
                        step.getAsJsonObject().getAsJsonObject("settings").addProperty("rings", "minecraft:iron_nugget");
                        step.getAsJsonObject().getAsJsonObject("settings").addProperty("sheet", "minecraft:iron_bars");
                    }
                    final JsonElement needs = step.getAsJsonObject().get("needs");
                    if (needs != null && OTHERS.matcher(needs.toString()).find()) step.getAsJsonObject().remove("needs");
                }
                final List<String> log = new ArrayList<>();
                assertTrue(StintData.readAll(Map.of(), Map.of(S, json), TestEnv.ENV, log::add).sequence(S).isPresent(), f + ": " + log);
                read++;
            }
        }
        System.out.println("sequences of the pack read: " + read + ", left out for another mod's step: " + skipped);
        assertTrue(read > 0, "the pack has no sequence of Stint's own steps: is it kept elsewhere? Left out: " + skipped);
    }

    /** Whether a step is another suite mod's. A type of no mod in the suite is a slip of the pen, and so is an unknown stint: one: both fail. */
    private static boolean hasStepOfAnotherMod(final JsonObject sequence, final Path suite, final Path file) {
        boolean another = false;
        for (final JsonElement step : sequence.getAsJsonArray("steps")) {
            final ResourceLocation type = ResourceLocation.parse(step.getAsJsonObject().get("type").getAsString());
            if (type.getNamespace().equals("stint")) {
                assertTrue(TestEnv.ENV.types().apply(type).isPresent(), file + ": Stint has no step " + type);
            } else {
                assertTrue(Files.isDirectory(suite.resolve(type.getNamespace())), file + ": no mod of the suite has the step " + type);
                another = true;
            }
        }
        return another;
    }
}
