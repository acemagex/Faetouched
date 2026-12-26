package dev.acemagex.heddle.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** Heddle 0.26.0: the examples in the jar are read, and the schema an editor goes by names what the reader takes. */
class ShippedEffectsTest {

    /** Given by the build: the tests run in a folder of their own. */
    private static final Path HEDDLE = Path.of(System.getProperty("heddle.dir"));
    private static final Path ASSETS = HEDDLE.resolve("src/main/resources/assets");
    private static final Path SCHEMAS = HEDDLE.resolve("schemas");

    @Test
    void theExamplesAreReadAndStayCheap() throws IOException {
        final LiveFolder.Change c = new LiveFolder(ASSETS).look();
        assertTrue(c.broken().isEmpty(), c.broken().toString());
        final var layers = c.layers().entrySet().stream().collect(Collectors.toMap(e -> e.getKey(), e -> e.getValue().orElseThrow()));
        final var files = c.effects().entrySet().stream().filter(e -> LayeredEffect.is(e.getValue().orElseThrow())).collect(Collectors.toMap(e -> e.getKey(), e -> e.getValue().orElseThrow()));
        final LayeredEffect.Library l = LayeredEffect.Library.read(files, layers);
        assertTrue(l.refused().isEmpty(), l.refused().toString());
        assertEquals(4, l.effects().size());
        assertEquals(java.util.Set.of(EffectMoment.values()), l.effects().get(net.minecraft.resources.ResourceLocation.parse("heddle:plain_mark")).moments().keySet(), "the mark stands in for every moment");
        l.effects().forEach((id, e) -> {
            if (e.moments().isEmpty()) cheap(id.toString(), e.plain(), 0);
            e.moments().forEach((m, of) -> cheap(id + " " + m, of, 200));
        });
    }

    private static void cheap(final String what, final java.util.List<EffectLayer> layers, final int ticks) {
        final int sprites = LayeredEffect.Cost.of(layers, ticks).sprites();
        assertTrue(sprites > 0 && sprites <= 100, what + ": " + sprites + " sprites in an example people copy");
    }

    @Test
    void theSchemaNamesEveryKeyTheReaderTakes() throws IOException {
        final JsonObject defs = JsonParser.parseString(Files.readString(SCHEMAS.resolve("layer.schema.json"))).getAsJsonObject().getAsJsonObject("$defs");
        final TreeSet<String> named = new TreeSet<>(defs.getAsJsonObject("layer").getAsJsonObject("properties").keySet());
        assertTrue(named.remove("color"), "the other spelling");
        assertEquals(new TreeSet<>(EffectLayer.KEYS), named);
        final JsonObject moments = JsonParser.parseString(Files.readString(SCHEMAS.resolve("layered_effect.schema.json"))).getAsJsonObject()
                .getAsJsonObject("properties").getAsJsonObject("moments").getAsJsonObject("properties");
        assertEquals(java.util.stream.Stream.of(EffectMoment.values()).map(EffectMoment::word).collect(Collectors.toCollection(TreeSet::new)), new TreeSet<>(moments.keySet()));
    }
}
