package dev.acemagex.qualia.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.QuantityType;
import dev.acemagex.heddle.rule.Builtins;
import dev.acemagex.heddle.rule.Reader;
import dev.acemagex.heddle.rule.RuleKind;
import dev.acemagex.heddle.rule.TypeLookup;
import dev.acemagex.qualia.QualiaCore;
import dev.acemagex.qualia.TestQualia;
import dev.acemagex.qualia.quale.Definitions;
import dev.acemagex.qualia.quale.QualeSet;
import dev.acemagex.qualia.rule.QualeIs;
import dev.acemagex.qualia.rule.QualeQuantity;
import dev.acemagex.qualia.value.StackValues;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.junit.jupiter.api.Test;

/** The effect file's reader, with no game (suite/qualia/docs/effects-attributes.md): each part read, every refusal naming the file. */
class EffectReaderTest {

    static final QualeSet SET = new QualeSet(List.of(
            TestQualia.quale("m:toughness", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"entity\"]}"),
            TestQualia.quale("m:edge", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"]}"),
            TestQualia.quale("m:coat", "{\"format\":1,\"shape\":{\"type\":\"labels\",\"labels\":[\"silver\",\"dusk\"]},\"carriers\":[\"entity\"]}"),
            TestQualia.quale("m:mark", "{\"format\":1,\"shape\":{\"type\":\"test:origin\"},\"carriers\":[\"entity\"]}")));

    static final Quantity SEVEN = new Quantity() {
        @Override
        public double value(final dev.acemagex.heddle.api.RuleContext ctx) {
            return 7;
        }

        @Override
        public JsonElement source() {
            return new com.google.gson.JsonPrimitive(7);
        }
    };
    static final ParticleOptions FLAME = () -> null;

    static final EffectReader READER = new EffectReader(SET.lookup(), rl -> rl.toString().startsWith("minecraft:"), rl -> rl.toString().startsWith("minecraft:"),
            rl -> rl.toString().startsWith("minecraft:generic."), rl -> rl.toString().equals("minecraft:regeneration") || rl.toString().equals("minecraft:glowing"),
            j -> j.isJsonPrimitive() && j.getAsString().equals("minecraft:flame") ? DataResult.success(FLAME) : DataResult.error(() -> "no particle " + j),
            j -> j.isJsonPrimitive() && j.getAsString().equals("bad") ? DataResult.error(() -> "unreadable") : DataResult.success(SEVEN));
    static final ResourceLocation ID = TestQualia.id("pack:tough");

    static DataResult<EffectFile> read(final String json) {
        return READER.read(ID, EffectReader.fileOf(ID), JsonParser.parseString(json));
    }

    static EffectFile ok(final String json) {
        final DataResult<EffectFile> r = read(json);
        r.error().ifPresent(e -> {
            throw new AssertionError(e.message());
        });
        return r.getOrThrow();
    }

    static void refused(final String json, final String part) {
        final DataResult<EffectFile> r = read(json);
        assertTrue(r.error().isPresent(), "should be refused: " + json);
        final String m = r.error().get().message();
        assertTrue(m.startsWith("pack:qualia/effect/tough.json: "), "names the file: " + m);
        assertTrue(m.contains(part), "says \"" + part + "\": " + m);
    }

    static final String ENTITY_ON = "\"format\":1,\"quale\":\"m:toughness\",\"on\":{\"entities\":[\"minecraft:zombie\",\"#minecraft:undead\"]}";
    static final String ITEM_ON = "\"format\":1,\"quale\":\"m:edge\",\"on\":{\"items\":[\"#minecraft:swords\"],\"slots\":\"mainhand\"}";

    @Test
    void readsAnEntityFile() {
        final EffectFile f = ok("{" + ENTITY_ON + ",\"attributes\":[{\"attribute\":\"minecraft:generic.max_health\",\"operation\":\"add_multiplied_base\",\"through\":{\"points\":[[0,0],[100,1]]}},"
                + "{\"attribute\":\"minecraft:generic.attack_damage\",\"operation\":\"add_value\",\"number\":7,\"when\":{\"at_least\":50}}],"
                + "\"effects\":[{\"effect\":\"minecraft:regeneration\"},{\"effect\":\"minecraft:glowing\",\"amplifier\":{\"through\":{\"offset\":-1}},\"particles\":false,\"icon\":false,\"cures\":[\"milk\"],\"when\":{\"at_least\":95}}],"
                + "\"particles\":[{\"particle\":\"minecraft:flame\",\"every\":20},{\"particle\":\"minecraft:flame\",\"every\":5,\"count\":3,\"spread\":[1,2,3],\"speed\":0.5,\"on_gain\":true}]}");
        assertFalse(f.onItems());
        assertEquals(List.of(TestQualia.id("minecraft:zombie")), List.copyOf(f.types()));
        assertEquals(List.of(TestQualia.id("minecraft:undead")), List.copyOf(f.tags()));
        assertTrue(f.slots().isEmpty());
        assertEquals(2, f.attributes().size());
        final EffectFile.AttributeEntry health = f.attributes().get(0);
        assertEquals(0, health.index());
        assertEquals(AttributeModifier.Operation.ADD_MULTIPLIED_BASE, health.operation());
        assertTrue(health.through().isPresent() && health.number().isEmpty() && health.when().isEmpty());
        final EffectFile.AttributeEntry damage = f.attributes().get(1);
        assertEquals(1, damage.index());
        assertTrue(damage.number().isPresent() && damage.when().isPresent());
        assertTrue(damage.when().get().test(50) && !damage.when().get().test(49));
        assertTrue(f.hasNumber());
        // effect defaults: amplifier 0, particles and icon shown, no cures, no when
        final EffectFile.EffectEntry regen = f.effects().get(0);
        assertEquals(0, regen.amplifier().fixed());
        assertTrue(regen.particles() && regen.icon() && regen.cures().isEmpty() && regen.when().isEmpty());
        final EffectFile.EffectEntry glow = f.effects().get(1);
        assertTrue(glow.amplifier().through().isPresent());
        assertFalse(glow.particles() || glow.icon());
        assertEquals(List.of("milk"), glow.cures());
        // particle defaults: count 1, spread 0.3 0.5 0.3, speed 0, no burst on gain
        final EffectFile.ParticleEntry p0 = f.particles().get(0);
        assertEquals(20, p0.every());
        assertEquals(1, p0.count());
        assertEquals(0.3, p0.spreadX());
        assertEquals(0.5, p0.spreadY());
        assertEquals(0.0, p0.speed());
        assertFalse(p0.onGain());
        final EffectFile.ParticleEntry p1 = f.particles().get(1);
        assertEquals(3, p1.count());
        assertEquals(2.0, p1.spreadY());
        assertTrue(p1.onGain());
    }

    @Test
    void readsAnItemFile() {
        final EffectFile f = ok("{" + ITEM_ON + ",\"attributes\":[{\"attribute\":\"minecraft:generic.attack_damage\",\"operation\":\"add_value\"}]}");
        assertTrue(f.onItems());
        assertEquals(Optional.of(EquipmentSlotGroup.MAINHAND), f.slots());
        assertFalse(f.hasNumber());
        for (final EquipmentSlotGroup g : EquipmentSlotGroup.values()) {
            final EffectFile any = ok("{\"format\":1,\"quale\":\"m:edge\",\"on\":{\"items\":[\"minecraft:iron_helmet\"],\"slots\":\"" + g.getSerializedName()
                    + "\"},\"attributes\":[{\"attribute\":\"minecraft:generic.armor\",\"operation\":\"add_value\"}]}");
            assertEquals(Optional.of(g), any.slots());
        }
    }

    @Test
    void readsEveryOperationAndAmplifierForm() {
        for (final String op : List.of("add_value", "add_multiplied_base", "add_multiplied_total")) {
            ok("{" + ENTITY_ON + ",\"attributes\":[{\"attribute\":\"minecraft:generic.armor\",\"operation\":\"" + op + "\"}]}");
        }
        assertEquals(255, ok("{" + ENTITY_ON + ",\"effects\":[{\"effect\":\"minecraft:regeneration\",\"amplifier\":255}]}").effects().get(0).amplifier().fixed());
        assertTrue(ok("{" + ENTITY_ON + ",\"effects\":[{\"effect\":\"minecraft:regeneration\",\"amplifier\":{\"number\":3}}]}").hasNumber());
        // has on a labels quale
        ok("{\"format\":1,\"quale\":\"m:coat\",\"on\":{\"entities\":[\"minecraft:cow\"]},\"effects\":[{\"effect\":\"minecraft:glowing\",\"when\":{\"has\":\"silver\"}}]}");
    }

    @Test
    void refusals() {
        final String attr = "\"attributes\":[{\"attribute\":\"minecraft:generic.armor\",\"operation\":\"add_value\"}]";
        refused("[]", "one JSON object");
        refused("{\"quale\":\"m:toughness\",\"on\":{\"entities\":[\"minecraft:zombie\"]}," + attr + "}", "format");
        refused("{\"format\":9," + ENTITY_ON.substring(11) + "," + attr + "}", "format");
        refused("{\"format\":1,\"quale\":\"m:toughness\",\"on\":{\"entities\":[\"minecraft:zombie\"],\"items\":[\"minecraft:stick\"]}," + attr + "}", "not both");
        refused("{\"format\":1,\"quale\":\"m:toughness\",\"on\":{}," + attr + "}", "not neither");
        refused("{" + ITEM_ON + ",\"effects\":[{\"effect\":\"minecraft:regeneration\"}]}", "\"effects\" go on an entity file only");
        refused("{" + ITEM_ON + ",\"particles\":[{\"particle\":\"minecraft:flame\",\"every\":20}]}", "\"particles\" go on an entity file only");
        refused("{\"format\":1,\"quale\":\"m:edge\",\"on\":{\"items\":[\"minecraft:stick\"]}," + attr + "}", "names its \"slots\"");
        refused("{\"format\":1,\"quale\":\"m:edge\",\"on\":{\"items\":[\"minecraft:stick\"],\"slots\":\"tail\"}," + attr + "}", "\"slots\" is one of");
        refused("{" + ENTITY_ON + "," + attr + ",\"refresh\":20}", "unknown key \"refresh\"");
        refused("{" + ENTITY_ON + ",\"attributes\":[{\"attribute\":\"minecraft:generic.armor\",\"operation\":\"add_value\",\"refresh\":20}]}", "unknown key \"refresh\"");
        refused("{" + ENTITY_ON + ",\"attributes\":[{\"attribute\":\"minecraft:generic.armor\",\"operation\":\"add_value\",\"number\":1,\"through\":{\"offset\":1}}]}", "not both");
        refused("{" + ENTITY_ON + ",\"attributes\":[{\"attribute\":\"minecraft:generic.armor\",\"operation\":\"add_value\",\"number\":\"bad\"}]}", "\"attributes\"[0]: \"number\": unreadable");
        refused("{" + ENTITY_ON + ",\"attributes\":[{\"attribute\":\"minecraft:generic.armor\",\"operation\":\"multiply\"}]}", "\"operation\" is one of");
        refused("{" + ENTITY_ON + ",\"attributes\":[{\"attribute\":\"minecraft:luck\",\"operation\":\"add_value\"}]}", "no attribute minecraft:luck");
        refused("{" + ENTITY_ON + ",\"effects\":[{\"effect\":\"minecraft:regeneration\",\"amplifier\":256}]}", "0 to 255");
        refused("{" + ENTITY_ON + ",\"effects\":[{\"effect\":\"minecraft:regeneration\",\"amplifier\":1.5}]}", "0 to 255");
        refused("{" + ENTITY_ON + ",\"effects\":[{\"effect\":\"minecraft:speed\"}]}", "no mob effect minecraft:speed");
        refused("{" + ENTITY_ON + ",\"effects\":[{\"effect\":\"minecraft:regeneration\",\"cures\":[\"water\"]}]}", "is not a cure");
        refused("{" + ENTITY_ON + ",\"particles\":[{\"particle\":\"minecraft:flame\",\"every\":0}]}", "\"every\" is a whole number of ticks, 1 or more");
        refused("{" + ENTITY_ON + ",\"particles\":[{\"particle\":\"minecraft:smoke\",\"every\":5}]}", "\"particle\": no particle");
        refused("{" + ENTITY_ON + "}", "at least one of");
        refused("{\"format\":1,\"quale\":\"m:nothing\",\"on\":{\"entities\":[\"minecraft:zombie\"]}," + attr + "}", "no quale m:nothing is declared");
        refused("{\"format\":1,\"quale\":\"m:edge\",\"on\":{\"entities\":[\"minecraft:zombie\"]}," + attr + "}", "does not sit on entities");
        refused("{\"format\":1,\"quale\":\"m:toughness\",\"on\":{\"entities\":[\"other:thing\"]}," + attr + "}", "no entity type other:thing");
        // when: refused as quale_is refuses it
        refused("{\"format\":1,\"quale\":\"m:mark\",\"on\":{\"entities\":[\"minecraft:zombie\"]},\"effects\":[{\"effect\":\"minecraft:glowing\",\"when\":{\"at_least\":1}}]}", "offers the tests");
        refused("{" + ENTITY_ON + ",\"effects\":[{\"effect\":\"minecraft:glowing\",\"when\":{\"at_least\":1,\"at_most\":5}}]}", "\"when\" is one test");
        // a file in the minecraft or qualia namespace
        final ResourceLocation own = TestQualia.id("minecraft:x");
        final DataResult<EffectFile> r = READER.read(own, EffectReader.fileOf(own), JsonParser.parseString("{" + ENTITY_ON + "," + attr + "}"));
        assertTrue(r.error().isPresent() && r.error().get().message().startsWith("minecraft:qualia/effect/x.json: "), "the minecraft namespace is refused, naming the file");
    }

    /**
     * Builds a real Heddle {@link Reader} over a {@link TypeLookup} holding Heddle's built-ins
     * ({@link Builtins#register}), Qualia's two read types ({@code qualia:quale}, {@code qualia:quale_is}) and one
     * stand-in server-only quantity type ({@code pack:server_only}, keeping the default declaration rather than
     * {@code loot_number}, whose codec reaches unloaded game registries in plain tests). Shared with
     * {@link EffectsTest} (B-114, H8).
     */
    static Reader realRuleReader(final QualiaCore core) {
        final TypeLookup lookup = new TypeLookup();
        Builtins.register(lookup);
        lookup.registerJava(RuleKind.QUANTITY, QualeQuantity.ID, QualeQuantity.type(core));
        lookup.registerJava(RuleKind.CONDITION, QualeIs.ID, QualeIs.type(core));
        lookup.registerJava(RuleKind.QUANTITY, TestQualia.id("pack:server_only"), (QuantityType) (settings, reader) -> DataResult.success(SEVEN));
        lookup.fixJava();
        return new Reader(lookup, null);
    }

    /**
     * Proves {@link EffectReader} preserves Heddle's {@link Quantity#answersOnClient()} on parsed item {@code number}
     * formulas and {@link EffectPlan#clientFormulaSummary} reports them without needing a client level: a {@code sum}
     * of {@code qualia:quale} and a constant (or an {@code if} using {@code qualia:quale_is}) answers on a client,
     * while a {@code sum} naming {@code random} or a server-only quantity type does not (B-114, H8).
     */
    @Test
    void itemFormulasReportWhetherTheyAnswerOnAClient() {
        final Definitions defs = new Definitions(TestQualia.reader(), Optional::empty);
        defs.setServer(SET, Map.of());
        final QualiaCore core = new QualiaCore(TestQualia.shapes(), defs, new StackValues(() -> null), () -> false);
        final Reader heddle = realRuleReader(core);
        final EffectReader real = new EffectReader(SET.lookup(), rl -> rl.toString().startsWith("minecraft:"), rl -> rl.toString().startsWith("minecraft:"),
                rl -> rl.toString().startsWith("minecraft:generic."), rl -> rl.toString().equals("minecraft:regeneration") || rl.toString().equals("minecraft:glowing"),
                j -> j.isJsonPrimitive() && j.getAsString().equals("minecraft:flame") ? DataResult.success(FLAME) : DataResult.error(() -> "no particle " + j),
                heddle::quantity);

        final EffectFile clientSum = real.read(ID, EffectReader.fileOf(ID), JsonParser.parseString("{" + ITEM_ON
                + ",\"attributes\":[{\"attribute\":\"minecraft:generic.attack_damage\",\"operation\":\"add_value\","
                + "\"number\":{\"type\":\"sum\",\"terms\":[{\"type\":\"qualia:quale\",\"quale\":\"m:edge\"},2]}}]}")).getOrThrow();
        assertTrue(clientSum.attributes().get(0).number().orElseThrow().answersOnClient(), "sum of qualia:quale and constant answers on a client");
        assertEquals("formula answers on client", EffectPlan.clientFormulaSummary(clientSum));

        final EffectFile clientIf = real.read(ID, EffectReader.fileOf(ID), JsonParser.parseString("{" + ITEM_ON
                + ",\"attributes\":[{\"attribute\":\"minecraft:generic.attack_damage\",\"operation\":\"add_value\","
                + "\"number\":{\"type\":\"if\",\"condition\":{\"type\":\"qualia:quale_is\",\"quale\":\"m:edge\",\"at_least\":50},"
                + "\"then\":{\"type\":\"qualia:quale\",\"quale\":\"m:edge\"},\"else\":0}}]}")).getOrThrow();
        assertTrue(clientIf.attributes().get(0).number().orElseThrow().answersOnClient(), "if over qualia:quale_is and qualia:quale answers on a client");

        final EffectFile withRandom = real.read(ID, EffectReader.fileOf(ID), JsonParser.parseString("{" + ITEM_ON
                + ",\"attributes\":[{\"attribute\":\"minecraft:generic.attack_damage\",\"operation\":\"add_value\","
                + "\"number\":{\"type\":\"sum\",\"terms\":[{\"type\":\"qualia:quale\",\"quale\":\"m:edge\"},{\"type\":\"random\",\"min\":0,\"max\":5}]}}]}")).getOrThrow();
        assertFalse(withRandom.attributes().get(0).number().orElseThrow().answersOnClient(), "sum naming random is server-only");
        assertEquals("formula is server-only (no tooltip bonus)", EffectPlan.clientFormulaSummary(withRandom));

        final EffectFile withServerOnly = real.read(ID, EffectReader.fileOf(ID), JsonParser.parseString("{" + ITEM_ON
                + ",\"attributes\":[{\"attribute\":\"minecraft:generic.attack_damage\",\"operation\":\"add_value\","
                + "\"number\":{\"type\":\"sum\",\"terms\":[{\"type\":\"qualia:quale\",\"quale\":\"m:edge\"},{\"type\":\"pack:server_only\"}]}}]}")).getOrThrow();
        assertFalse(withServerOnly.attributes().get(0).number().orElseThrow().answersOnClient(), "sum naming a server-only type is server-only");

        final EffectFile bareServerOnly = real.read(ID, EffectReader.fileOf(ID), JsonParser.parseString("{" + ITEM_ON
                + ",\"attributes\":[{\"attribute\":\"minecraft:generic.attack_damage\",\"operation\":\"add_value\","
                + "\"number\":{\"type\":\"pack:server_only\"}}]}")).getOrThrow();
        assertFalse(bareServerOnly.attributes().get(0).number().orElseThrow().answersOnClient(), "stand-in server-only type keeps default false");

        // Command summaries: none for entity files or curve-only item files; multi-formula item files report all or mixed entries.
        final EffectFile entityFormula = real.read(ID, EffectReader.fileOf(ID), JsonParser.parseString("{" + ENTITY_ON
                + ",\"attributes\":[{\"attribute\":\"minecraft:generic.attack_damage\",\"operation\":\"add_value\","
                + "\"number\":{\"type\":\"qualia:quale\",\"quale\":\"m:toughness\"}}]}")).getOrThrow();
        assertEquals("", EffectPlan.clientFormulaSummary(entityFormula));

        final EffectFile curveOnly = real.read(ID, EffectReader.fileOf(ID), JsonParser.parseString("{" + ITEM_ON
                + ",\"attributes\":[{\"attribute\":\"minecraft:generic.attack_damage\",\"operation\":\"add_value\",\"through\":{\"offset\":1}}]}")).getOrThrow();
        assertEquals("", EffectPlan.clientFormulaSummary(curveOnly));

        final EffectFile twoClient = real.read(ID, EffectReader.fileOf(ID), JsonParser.parseString("{" + ITEM_ON
                + ",\"attributes\":["
                + "{\"attribute\":\"minecraft:generic.attack_damage\",\"operation\":\"add_value\",\"number\":{\"type\":\"qualia:quale\",\"quale\":\"m:edge\"}},"
                + "{\"attribute\":\"minecraft:generic.armor\",\"operation\":\"add_value\",\"number\":3}]}")).getOrThrow();
        assertEquals("all 2 formulas answer on client", EffectPlan.clientFormulaSummary(twoClient));

        final EffectFile twoServer = real.read(ID, EffectReader.fileOf(ID), JsonParser.parseString("{" + ITEM_ON
                + ",\"attributes\":["
                + "{\"attribute\":\"minecraft:generic.attack_damage\",\"operation\":\"add_value\",\"number\":{\"type\":\"random\"}},"
                + "{\"attribute\":\"minecraft:generic.armor\",\"operation\":\"add_value\",\"number\":{\"type\":\"pack:server_only\"}}]}")).getOrThrow();
        assertEquals("all 2 formulas are server-only (no tooltip bonus)", EffectPlan.clientFormulaSummary(twoServer));

        final EffectFile mixed = real.read(ID, EffectReader.fileOf(ID), JsonParser.parseString("{" + ITEM_ON
                + ",\"attributes\":["
                + "{\"attribute\":\"minecraft:generic.attack_damage\",\"operation\":\"add_value\",\"number\":{\"type\":\"qualia:quale\",\"quale\":\"m:edge\"}},"
                + "{\"attribute\":\"minecraft:generic.armor\",\"operation\":\"add_value\",\"number\":{\"type\":\"pack:server_only\"}}]}")).getOrThrow();
        assertEquals("1 of 2 formulas answer on client (server-only entries: [1])", EffectPlan.clientFormulaSummary(mixed));
    }
}
