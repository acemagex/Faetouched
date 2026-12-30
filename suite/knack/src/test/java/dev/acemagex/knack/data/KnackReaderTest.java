package dev.acemagex.knack.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.knack.TestEnv;
import dev.acemagex.knack.api.CostWhen;
import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.test.TestFlat;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.LogicalSide;
import org.junit.jupiter.api.Test;

/** The knack file reader: what it accepts, each refusal's message, and the client's copy (suite/knack/docs/knack-files.md). */
class KnackReaderTest {

    private static final ResourceLocation ID = ResourceLocation.parse("mypack:surge");

    private static DataResult<KnackDefinition<?>> read(final String json) {
        return KnackReader.read(ID, TestEnv.json(json), TestEnv.env(LogicalSide.SERVER));
    }

    private static void refused(final String json, final String part) {
        final DataResult<KnackDefinition<?>> r = read(json);
        assertTrue(r.error().isPresent(), "accepted: " + json);
        final String m = r.error().get().message();
        assertTrue(m.startsWith("knack mypack:surge: "), m);
        assertTrue(m.contains(part), "message " + m + " lacks " + part);
    }

    @Test
    void readsAWholeFile() {
        final KnackDefinition<?> d = read("""
                { "format": 1, "behaviour": "knack:test_flat", "settings": { "multiplier": 4, "duration_ticks": 40, "cooldown_ticks": 100 },
                  "cost": { "when": "activation", "amount": 3 }, "sounds": { "start": { "sound": "minecraft:block.note_block.bell", "volume": 0.5 } },
                  "cues": { "timer": "#40C0FF" } }""").getOrThrow();
        assertEquals(ResourceLocation.parse("knack:test_flat"), d.behaviourId());
        assertEquals(new TestFlat.Settings(4, 40, 100), d.settings());
        assertEquals(1, d.costs().size());
        assertEquals(CostWhen.ACTIVATION, d.costs().get(0).when());
        assertTrue(d.cost(CostWhen.BLOCK).isEmpty());
        assertEquals(0.5f, d.sounds().get("start").volume());
        assertEquals(1f, d.sounds().get("start").pitch());
        assertEquals(0xFF40C0FF, d.cues().get("timer"));
        assertEquals("knack.mypack.surge", ((net.minecraft.network.chat.contents.TranslatableContents) d.name().getContents()).getKey());
        assertTrue(d.onActivate().isEmpty());
    }

    @Test
    void aCostIsAnObjectOrAListOfDistinctWhens() {
        final KnackDefinition<?> d = read("""
                { "format": 1, "behaviour": "knack:test_flat",
                  "cost": [ { "when": "activation", "amount": 1 }, { "when": "block", "amount": 2 } ] }""").getOrThrow();
        assertEquals(2, d.costs().size());
        assertTrue(d.cost(CostWhen.BLOCK).isPresent());
        refused("""
                { "format": 1, "behaviour": "knack:test_flat", "cost": [ { "when": "block", "amount": 1 }, { "when": "block", "amount": 2 } ] }""",
                "cost: two costs per block: a knack has at most one cost for each \"when\"");
        refused("""
                { "format": 1, "behaviour": "knack:burst", "cost": { "when": "block", "amount": 1 } }""",
                "cost: knack:burst is costed on activation only, not per block");
        refused("""
                { "format": 1, "behaviour": "knack:test_mode", "cost": { "when": "activation", "amount": 1 } }""",
                "cost: knack:test_mode is never costed, not on activation");
        refused("""
                { "format": 1, "behaviour": "knack:test_flat", "cost": { "when": "block", "amount": { "type": "heddle:clamp" } } }""",
                "cost.amount: ");
    }

    @Test
    void anOmittedKnackMeansThisFilesOwn() {
        final JsonObject in = TestEnv.json("""
                { "type": "if", "condition": { "type": "knack:running" },
                  "then": { "type": "knack:charge", "knack": "mypack:other" } }""");
        final JsonObject out = KnackReader.withOwnKnack(in, ID).getAsJsonObject();
        assertEquals("mypack:surge", out.getAsJsonObject("condition").get("knack").getAsString());
        assertEquals("mypack:other", out.getAsJsonObject("then").get("knack").getAsString());
        assertTrue(!in.getAsJsonObject("condition").has("knack"), "the input is left as it was");
    }

    @Test
    void theRefusals() {
        refused("{ \"behaviour\": \"knack:test_flat\" }", "\"format\"");
        refused("{ \"format\": 1 }", "no \"behaviour\": name one of the registered behaviours (knack:burst, knack:ramp, knack:test_flat, knack:test_mode, test:passive)");
        refused("{ \"format\": 1, \"behaviour\": \"knack:rampp\" }", "behaviour knack:rampp is not registered (registered: knack:burst, knack:ramp, knack:test_flat, knack:test_mode, test:passive)");
        refused("{ \"format\": 1, \"behaviour\": \"knack:test_flat\", \"cooldown\": 5 }",
                "unknown key \"cooldown\": a knack file holds format, behaviour, name, settings, cost, sounds, cues, on_activate");
        refused("{ \"format\": 1, \"behaviour\": \"knack:test_flat\", \"settings\": 4 }", "settings: an object");
        refused("{ \"format\": 1, \"behaviour\": \"knack:test_flat\", \"settings\": { \"multiplier\": 100 } }", "settings: multiplier: 1 to 64, not 100.0");
        refused("{ \"format\": 1, \"behaviour\": \"knack:test_flat\", \"sounds\": { \"boom\": \"minecraft:x\" } }",
                "sounds: \"boom\" is not a sound of knack:test_flat (it names end, start)");
        refused("{ \"format\": 1, \"behaviour\": \"knack:test_flat\", \"sounds\": { \"start\": \"mymod:nope\" } }", "sounds.start: no sound event mymod:nope");
        refused("{ \"format\": 1, \"behaviour\": \"knack:test_flat\", \"sounds\": { \"start\": { \"sound\": \"minecraft:x\", \"volume\": 5 } } }",
                "sounds.start.volume: from 0.0 to 4.0, not 5.0");
        refused("{ \"format\": 1, \"behaviour\": \"knack:test_flat\", \"cues\": { \"glow\": \"#FFFFFF\" } }",
                "cues: \"glow\" is not a cue of knack:test_flat (it names timer)");
        refused("{ \"format\": 1, \"behaviour\": \"knack:test_flat\", \"cues\": { \"timer\": \"#4C0FF\" } }", "cues.timer: \"#4C0FF\" is not #RRGGBB or #AARRGGBB");
        refused("{ \"format\": 1, \"behaviour\": \"test:passive\", \"on_activate\": { \"type\": \"heddle:nothing\" } }", "on_activate: test:passive is never activated");
    }

    @Test
    void thePacksNamespaceOnly() {
        for (final String ns : new String[] {"minecraft", "knack"}) {
            final DataResult<KnackDefinition<?>> r = KnackReader.read(ResourceLocation.fromNamespaceAndPath(ns, "surge"),
                    TestEnv.json("{ \"format\": 1, \"behaviour\": \"knack:test_flat\" }"), TestEnv.env(LogicalSide.SERVER));
            assertTrue(r.error().isPresent() && r.error().get().message().contains("the " + ns + " namespace is"), ns);
        }
    }

    @Test
    void aClientReadsTheFileWithoutItsAmounts() {
        final KnackDefinition<?> d = KnackReader.read(ID, TestEnv.json("""
                { "format": 1, "behaviour": "knack:test_flat", "cost": { "when": "block" } }"""), TestEnv.env(LogicalSide.CLIENT)).getOrThrow();
        assertEquals(1, d.costs().size());
        assertTrue(d.costs().get(0).amount().answersOnClient());
        assertTrue(d.onActivate().isEmpty());
    }

    @Test
    void aFormatRefusalNamesTheFileOnce() {
        final String m = read("{ \"behaviour\": \"knack:test_flat\" }").error().orElseThrow().message();
        assertTrue(m.startsWith("knack mypack:surge: no \"format\""), m);
    }

    @Test
    void anUnknownRuleTypeLoadsAsAStandIn() {
        // Heddle reads a type nobody registered as a stand-in (one log line), never a read error
        final KnackDefinition<?> d = read("{ \"format\": 1, \"behaviour\": \"knack:test_flat\", \"cost\": { \"when\": \"block\", \"amount\": { \"type\": \"mymod:typo\" } } }").getOrThrow();
        // and answers 0: a misspelt type costs nothing
        assertEquals(0.0, d.cost(CostWhen.BLOCK).orElseThrow().amount().value(TestEnv.context()));
    }

    @Test
    void theDefaultNameAndBounds() {
        assertEquals("knack.mypack.tools.surge", KnackReader.defaultKey(ResourceLocation.parse("mypack:tools/surge")));
        refused("{ \"format\": 1, \"behaviour\": \"knack:test_flat\", \"sounds\": { \"start\": { \"sound\": \"minecraft:x\", \"pitch\": 3 } } }",
                "sounds.start.pitch: from 0.5 to 2.0, not 3.0");
    }

    @Test
    void onActivateGetsTheFilesOwnKnackToo() {
        final KnackDefinition<?> d = read("{ \"format\": 1, \"behaviour\": \"knack:test_flat\", \"on_activate\": { \"type\": \"mymod:mark\", \"then\": { \"type\": \"knack:charge\" } } }").getOrThrow();
        assertEquals("mypack:surge", d.onActivate().orElseThrow().source().getAsJsonObject().getAsJsonObject("then").get("knack").getAsString());
    }

    @Test
    void anEmptyCostListAndAnEmptyNameAreRefused() {
        refused("{ \"format\": 1, \"behaviour\": \"knack:test_flat\", \"cost\": [] }", "cost: an empty list");
        refused("{ \"format\": 1, \"behaviour\": \"knack:test_flat\", \"name\": \"\" }", "name: an empty translation key");
    }

    @Test
    void colours() {
        assertEquals(0xFF112233, KnackReader.colour("#112233").orElseThrow());
        assertEquals(0x80112233, KnackReader.colour("#80112233").orElseThrow());
        assertTrue(KnackReader.colour("#12345").isEmpty());
        assertTrue(KnackReader.colour("112233").isEmpty());
    }

    @Test
    void aBehaviourIsNamedInEitherSpellingAndNotInBoth() {
        final KnackDefinition<?> d = read("{ \"format\": 1, \"behavior\": \"knack:test_flat\", \"settings\": { \"multiplier\": 4 } }").getOrThrow();
        assertEquals(ResourceLocation.parse("knack:test_flat"), d.behaviourId());
        refused("{ \"format\": 1, \"behaviour\": \"knack:test_flat\", \"behavior\": \"knack:test_flat\" }", "\"behaviour\" and \"behavior\" are two spellings of one key");
    }
}
