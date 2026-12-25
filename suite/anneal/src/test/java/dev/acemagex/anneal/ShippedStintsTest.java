package dev.acemagex.anneal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import dev.acemagex.anneal.quench.PlungeLine;
import dev.acemagex.anneal.quench.Plunges;
import dev.acemagex.anneal.quench.QuenchStep;
import dev.acemagex.anneal.strike.StrikeStep;
import dev.acemagex.heddle.rule.Builtins;
import dev.acemagex.heddle.rule.Reader;
import dev.acemagex.heddle.rule.TypeLookup;
import dev.acemagex.stint.api.StepType;
import dev.acemagex.stint.data.Defs.SequenceFile;
import dev.acemagex.stint.data.Readers;
import dev.acemagex.stint.data.StintData;
import dev.acemagex.stint.step.TraceStep;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * Stint's own reader takes every sequence Anneal ships. The schema and the build pass files it refuses, and then only a server's log
 * says so. A test may name Stint's internals; the jar may not.
 */
class ShippedStintsTest {

    private static final Map<ResourceLocation, StepType<?, ?, ?>> TYPES = Map.of(StrikeStep.ID, new StrikeStep(), QuenchStep.ID, new QuenchStep(),
            TraceStep.ID, new TraceStep(id -> id.equals(PlungeLine.ID) ? Optional.of(new PlungeLine()) : Optional.empty()));

    private static Readers.Env env() {
        final TypeLookup lookup = new TypeLookup();
        Builtins.register(lookup);
        lookup.fixJava();
        return new Readers.Env(new Reader(lookup, null), id -> Optional.ofNullable(TYPES.get(id)), (json, keys, rules) -> DataResult.error(() -> "targets are Heddle's to read"));
    }

    @Test
    void stintTakesEverySequence() throws Exception {
        final Map<ResourceLocation, JsonElement> files = new HashMap<>();
        final Path dir = Path.of(System.getProperty("anneal.data"), "anneal", "stint", "sequence");
        try (Stream<Path> all = Files.list(dir)) {
            for (final Path f : all.toList()) files.put(ResourceLocation.fromNamespaceAndPath("anneal", f.getFileName().toString().replace(".json", "")), JsonParser.parseString(Files.readString(f)));
        }
        final List<String> log = new ArrayList<>();
        final StintData read = StintData.readAll(Map.of(), files, env(), log::add);
        assertEquals(files.keySet(), read.sequences().keySet(), log.toString());

        final SequenceFile quench = read.sequence(ResourceLocation.fromNamespaceAndPath("anneal", "quench")).orElseThrow();
        assertEquals(Plunges.STEP, quench.steps().get(1).id());
        assertTrue(quench.steps().get(0).optional() && ((TraceStep.Settings) quench.steps().get(0).settings()).within().isPresent(), "the plunge is one stroke, and may be left undone");
    }
}
