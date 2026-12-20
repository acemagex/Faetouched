package dev.acemagex.qualia;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.life.LifeReader;
import dev.acemagex.qualia.life.LifeRule;
import dev.acemagex.qualia.quale.QualeLoader;
import dev.acemagex.qualia.quale.QualeReader;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * Every refusal of the breeding and spawn files that EntitiesFilesTest does not already show, each naming its file, and
 * the quale file refused for an {@code on_death} outcome that does not read.
 */
class LifeRefusalsTest {

    private static void refused(final LifeRule.Kind kind, final String id, final String json, final String expect) {
        final ResourceLocation rl = TestQualia.id(id);
        final DataResult<LifeRule> r = EntitiesFilesTest.READER.read(kind, rl, LifeReader.fileOf(kind, rl), JsonParser.parseString(json));
        assertTrue(r.error().isPresent(), "should be refused: " + json);
        final String m = r.error().get().message();
        assertTrue(m.startsWith(rl.getNamespace() + ":" + kind.folder() + "/"), "names its file: " + m);
        assertTrue(m.contains(expect), "says why (" + expect + "): " + m);
    }

    private static void breeding(final String json, final String expect) {
        refused(LifeRule.Kind.BREEDING, "pack:rule", json, expect);
    }

    private static void spawn(final String json, final String expect) {
        refused(LifeRule.Kind.SPAWN, "pack:rule", json, expect);
    }

    private static String entry(final String e) {
        return "{\"format\":1,\"entities\":[\"minecraft:cow\"],\"carry\":[" + e + "]}";
    }

    @Test
    void theFileItself() {
        refused(LifeRule.Kind.BREEDING, "minecraft:rule", "{\"format\":1,\"entities\":[\"minecraft:cow\"],\"inherit\":[\"m:coat\"]}", "own namespace");
        refused(LifeRule.Kind.SPAWN, "qualia:rule", "{\"format\":1,\"entities\":[\"minecraft:zombie\"],\"outcome\":[]}", "own namespace");
        breeding("[]", "holds one JSON object");
        breeding("{\"format\":1,\"entities\":[],\"inherit\":[\"m:coat\"]}", "\"entities\" is a list of one or more");
        breeding("{\"format\":1,\"entities\":[5],\"inherit\":[\"m:coat\"]}", "is an ID or a #tag");
        breeding("{\"format\":1,\"entities\":[\"minecraft:cow\"],\"inherit\":\"m:coat\"}", "\"inherit\" is a list");
        breeding("{\"format\":1,\"entities\":[\"minecraft:cow\"],\"carry\":{}}", "\"carry\" is a list");
        spawn("{\"format\":1,\"entities\":[\"minecraft:zombie\"],\"spawn_types\":\"natural\",\"outcome\":[]}", "\"spawn_types\" is a list");
        spawn("{\"format\":1,\"entities\":[\"minecraft:zombie\"],\"spawn_types\":[],\"outcome\":[]}", "\"spawn_types\" is a list");
        spawn("{\"format\":1,\"entities\":[\"minecraft:zombie\"],\"player_within\":2.5,\"outcome\":[]}", "a whole number of blocks");
        spawn("{\"format\":1,\"entities\":[\"minecraft:zombie\"],\"outcome\":\"bad\"}", "\"outcome\": unreadable");
    }

    @Test
    void breedingEntries() {
        breeding(entry("{\"quale\":\"m:vigour\",\"value\":5,\"x\":1}"), "unknown key \"x\"");
        breeding(entry("{\"quale\":\"m:vigour\",\"value\":5,\"aggregate\":\"mean\"}"), "\"aggregate\" goes with \"from\"");
        breeding(entry("{\"quale\":\"m:vigour\",\"value\":5,\"through\":{\"offset\":1}}"), "\"through\" does not go with \"value\"");
        breeding(entry("{\"quale\":\"m:vigour\",\"value\":5,\"to\":[\"player\"]}"), "names subjects");
        breeding(entry("{\"quale\":\"m:vigour\",\"value\":\"lots\"}"), "\"value\":");
        breeding(entry("{\"quale\":\"m:grit\",\"number\":\"bad\"}"), "\"number\":");
        breeding(entry("{\"quale\":\"m:coat\",\"from\":[\"parent_a\"],\"aggregate\":\"lowest\"}"), "\"aggregate\": the shape");
        breeding(entry("{\"quale\":\"m:vigour\",\"from\":[\"parent_a\"],\"aggregate\":{\"rule\":\"lowest\",\"x\":1}}"), "unknown key \"x\"");
        breeding(entry("{\"quale\":\"m:vigour\",\"from\":[\"parent_a\"],\"aggregate\":{\"min_share\":10}}"), "\"rule\" is required");
        breeding(entry("{\"quale\":\"m:vigour\",\"from\":[\"parent_a\"],\"aggregate\":{\"rule\":\"lowest\",\"min_share\":51}}"), "whole percent from 1 to 50");
        breeding(entry("{\"quale\":\"m:vigour\",\"from\":[\"parent_a\"],\"aggregate\":{\"rule\":\"pick\",\"min_share\":10}}"), "takes no \"min_share\"");
        breeding(entry("{\"quale\":\"m:vigour\",\"from\":[\"parent_a\"],\"aggregate\":{\"rule\":\"pick_each\",\"min_share\":10}}"), "takes no \"min_share\"");
        breeding(entry("{\"quale\":\"m:vigour\",\"from\":[\"parent_a\"],\"aggregate\":{\"rule\":\"mean\",\"min_share\":10}}"), "takes no \"min_share\"");
        breeding(entry("{\"quale\":\"m:vigour\",\"from\":[\"parent_a\"],\"aggregate\":5}"), "\"aggregate\" is a rule's name");
        breeding(entry("{\"quale\":\"m:vigour\",\"from\":[\"parent_a\"],\"aggregate\":{\"rule\":\"weighted\",\"min_share\":10}}"), "takes no \"min_share\"");
        breeding(entry("5"), "an entry is an object");
        breeding(entry("{\"quale\":\"m:vigour\"}"), "not none");
        breeding(entry("{\"quale\":\"m:coat\",\"from\":[\"parent_a\"],\"aggregate\":\"pick\",\"through\":{\"offset\":1}}"), "\"through\": the shape");
        breeding(entry("{\"quale\":\"m:vigour\",\"from\":[\"parent_a\"],\"aggregate\":\"mean\",\"through\":{\"x\":1}}"), "\"through\" has one key");
        breeding(entry("{\"quale\":\"m:vigour\",\"from\":[],\"aggregate\":\"mean\"}"), "\"from\" is a list of one or more");
        breeding(entry("{\"quale\":\"m:vigour\",\"value\":5,\"to\":[]}"), "\"to\" is a list of one or more");
        breeding(entry("{\"quale\":\"nocolon\",\"value\":5}"), "a quale's ID");
        breeding("{\"format\":1,\"entities\":[\"minecraft:cow\"],\"inherit\":[\"m:coat\",\"m:coat\"]}", "is written twice");
    }

    @Test
    void anOnDeathOutcomeThatDoesNotReadRefusesTheQualeFile() {
        final Quale q = TestQualia.quale("m:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"entity\"],\"on_death\":{\"keep\":true,\"then\":\"bad\"}}");
        final ResourceLocation file = QualeReader.fileOf(q.id());
        final Optional<String> why = QualeLoader.deathOutcomeRefusal(q, file, json -> json.isJsonPrimitive() && json.getAsString().equals("bad")
                ? DataResult.error(() -> "unreadable") : DataResult.success(Boolean.TRUE));
        assertTrue(why.isPresent() && why.get().startsWith("m:qualia/quale/a.json: \"on_death\": \"then\": unreadable"), "refused, naming its file: " + why);
        final Quale fine = TestQualia.quale("m:b", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"entity\"],\"on_death\":{\"keep\":true,\"then\":[]}}");
        assertTrue(QualeLoader.deathOutcomeRefusal(fine, QualeReader.fileOf(fine.id()), json -> DataResult.success(Boolean.TRUE)).isEmpty(), "an outcome that reads is accepted");
        final Quale none = TestQualia.quale("m:c", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"entity\"],\"on_death\":\"keep\"}");
        assertTrue(QualeLoader.deathOutcomeRefusal(none, QualeReader.fileOf(none.id()), json -> DataResult.error(() -> "never asked")).isEmpty(), "no outcome, nothing to read");
    }
}
