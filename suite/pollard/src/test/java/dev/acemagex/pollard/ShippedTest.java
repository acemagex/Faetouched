package dev.acemagex.pollard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.rule.Builtins;
import dev.acemagex.heddle.rule.Reader;
import dev.acemagex.heddle.rule.TypeLookup;
import dev.acemagex.heddle.rule.TypeSource;
import dev.acemagex.pollard.fell.NotchPath;
import dev.acemagex.pollard.fell.SawStep;
import dev.acemagex.pollard.fell.WedgesStep;
import dev.acemagex.pollard.log.CutStep;
import dev.acemagex.pollard.rules.Cuts;
import dev.acemagex.pollard.rules.LogRules;
import dev.acemagex.pollard.rules.Soundness;
import dev.acemagex.pollard.rules.Tool;
import dev.acemagex.pollard.rules.TreeRules;
import dev.acemagex.pollard.tree.FellOutcome;
import dev.acemagex.pollard.tree.Graded;
import dev.acemagex.stint.api.StepType;
import dev.acemagex.stint.data.Defs.SequenceFile;
import dev.acemagex.stint.data.Readers;
import dev.acemagex.stint.data.StintData;
import dev.acemagex.stint.step.HammerStep;
import dev.acemagex.stint.step.Mark;
import dev.acemagex.stint.step.TraceStep;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The files that make a felling and the work on a log, read as the game reads them. A test may name Heddle's and Stint's internals; the jar may not. */
class ShippedTest {

    private static final Map<ResourceLocation, StepType<?, ?, ?>> TYPES = Map.of(SawStep.ID, new SawStep(), WedgesStep.ID, new WedgesStep(), Mark.ID, Mark.INSTANCE, HammerStep.ID, new HammerStep(),
            CutStep.LIMB, new CutStep(Cuts.LIMBS), CutStep.BUCK, new CutStep(Cuts.LENGTHS), TraceStep.ID, new TraceStep(id -> id.equals(NotchPath.ID) ? Optional.of(new NotchPath()) : Optional.empty()));
    private static final ResourceLocation FELL = ResourceLocation.fromNamespaceAndPath("pollard", "fell");
    private static final ResourceLocation LOG = ResourceLocation.fromNamespaceAndPath("pollard", "log");

    /** Stint's hammer looks its tool's block up in the game's own registries, so those are filled first. */
    @BeforeAll
    static void theGamesRegistries() {
        // the game's own classes ask NeoForge for the mods found at launch; here there are none
        if (LoadingModList.get() == null) LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static JsonObject file(final String path) throws IOException {
        return JsonParser.parseString(Files.readString(Path.of(System.getProperty("pollard.data"), "stint", path))).getAsJsonObject();
    }

    /** What Stint makes of a sequence of ours. */
    private static SequenceFile sequence(final ResourceLocation id) throws IOException {
        final TypeLookup lookup = new TypeLookup();
        Builtins.register(lookup);
        lookup.fixJava();
        lookup.putSource(new TypeSource("pollard", Map.of(), Map.of(), Map.of(FellOutcome.ID, FellOutcome::parse)));
        final Readers.Env env = new Readers.Env(new Reader(lookup, null), type -> Optional.ofNullable(TYPES.get(type)), (json, keys, rules) -> DataResult.error(() -> "targets are Heddle's to read"));
        final List<String> log = new ArrayList<>();
        final StintData read = StintData.readAll(Map.of(), Map.of(id, file("sequence/" + id.getPath() + ".json")), env, log::add);
        return read.sequence(id).orElseThrow(() -> new AssertionError(log.toString()));
    }

    @Test
    void stintTakesTheSequences() throws IOException {
        assertEquals(List.of("mark", "notch", "back_cut", "set_wedges", "drive"), sequence(FELL).steps().stream().map(step -> step.id()).toList());
        assertEquals(List.of(CutStep.LIMB, CutStep.BUCK), sequence(LOG).steps().stream().map(step -> step.typeId()).toList());
    }

    /** A tree felled by hand leaves its log, whose own file takes it as the tree's does. */
    @Test
    void aLogIsLeftAndTaken() throws IOException {
        final JsonObject falls = file("sequence/fell.json").getAsJsonArray("yield").get(0).getAsJsonObject().getAsJsonObject("run");
        assertTrue(((FellOutcome) FellOutcome.parse(falls, null).getOrThrow()).lies());
        final JsonObject target = file("target/log.json");
        assertEquals(LOG.toString(), target.get("sequence").getAsString());
        for (final String stints : new String[] {"format", "kind", "floor", "sequence", "session"}) assertTrue(target.remove(stints) != null, stints);
        assertEquals(new LogRules(Optional.of(new Tool(ResourceLocation.withDefaultNamespace("axes"), true)), true), LogRules.read(target).getOrThrow());
    }

    /** An axe in the hand of one who sneaks: without both, a click on a trunk does what it always did. */
    @Test
    void aTreeIsTakenByAnAxeAndASneak() throws IOException {
        final JsonObject target = file("target/tree.json");
        assertEquals(FELL.toString(), target.get("sequence").getAsString());
        for (final String stints : new String[] {"format", "kind", "floor", "sequence", "session"}) assertTrue(target.remove(stints) != null, stints);
        final TreeRules rules = TreeRules.read(target).getOrThrow();
        assertEquals(new TreeRules(5, 3, Set.of(), Optional.of(new Tool(ResourceLocation.withDefaultNamespace("axes"), true)), true), rules);
    }

    /** What Qualia writes on the wood of a well-felled tree: a level the quale has for each grade there is but plain, which is its default. */
    @Test
    void theWoodIsGradedByItsFiles() throws IOException {
        final Path qualia = Path.of(System.getProperty("pollard.data"), "qualia");
        final JsonObject shape = JsonParser.parseString(Files.readString(qualia.resolve("quale/soundness.json"))).getAsJsonObject().getAsJsonObject("shape");
        final List<String> steps = shape.getAsJsonArray("steps").asList().stream().map(JsonElement::getAsString).toList();
        assertEquals(Arrays.stream(Soundness.values()).map(s -> s.name().toLowerCase(Locale.ROOT)).toList(), steps);
        final Map<ResourceLocation, String> written = new HashMap<>();
        try (Stream<Path> files = Files.list(qualia.resolve("carry"))) {
            for (final Path file : files.toList()) {
                final JsonObject carry = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                final JsonObject entry = carry.getAsJsonArray("carry").get(0).getAsJsonObject();
                assertEquals("pollard:soundness", entry.get("quale").getAsString());
                assertEquals("[\"#pollard:keeps_soundness\"]", entry.get("to").toString());
                written.put(ResourceLocation.parse(carry.get("target").getAsString()), entry.get("value").getAsString());
            }
        }
        assertEquals(Map.of(Graded.SOUND, "sound", Graded.CLEAR, "clear"), written);
    }
}
