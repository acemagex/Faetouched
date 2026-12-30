package dev.acemagex.knack.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.mojang.serialization.DataResult;
import dev.acemagex.knack.TestEnv;
import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.api.KnackSource;
import dev.acemagex.knack.api.SlotKind;
import dev.acemagex.knack.api.ToolType;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.LogicalSide;
import org.junit.jupiter.api.Test;

/** The tool type reader: slots, sources, the one active slot, client-safe conditions and warnings (suite/knack/docs/knack-files.md). */
class ToolTypeReaderTest {

    private static final ResourceLocation ID = ResourceLocation.parse("mypack:pickaxe");
    private static final Map<ResourceLocation, KnackDefinition<?>> KNACKS = knacks();
    private final List<String> warnings = new ArrayList<>();

    private static Map<ResourceLocation, KnackDefinition<?>> knacks() {
        final Map<ResourceLocation, KnackDefinition<?>> m = new TreeMap<>();
        m.put(ResourceLocation.parse("mypack:surge"), KnackReader.read(ResourceLocation.parse("mypack:surge"),
                TestEnv.json("{ \"format\": 1, \"behaviour\": \"knack:test_flat\" }"), TestEnv.env(LogicalSide.SERVER)).getOrThrow());
        m.put(ResourceLocation.parse("mypack:steady"), KnackReader.read(ResourceLocation.parse("mypack:steady"),
                TestEnv.json("{ \"format\": 1, \"behaviour\": \"test:passive\" }"), TestEnv.env(LogicalSide.SERVER)).getOrThrow());
        return m;
    }

    private DataResult<ToolType> read(final String json) {
        return ToolTypeReader.read(ID, TestEnv.json(json), TestEnv.env(LogicalSide.SERVER), KNACKS, warnings::add);
    }

    private void refused(final String json, final String part) {
        final DataResult<ToolType> r = read(json);
        assertTrue(r.error().isPresent(), "accepted: " + json);
        final String m = r.error().get().message();
        assertTrue(m.startsWith("tool type mypack:pickaxe: "), m);
        assertTrue(m.contains(part), "message " + m + " lacks " + part);
    }

    private static final String STACKS = "\"stacks\": { \"type\": \"test:client_safe\" }";

    @Test
    void readsSlotsOfEachSource() {
        final ToolType t = read("{ \"format\": 1, " + STACKS + ", \"order\": 100, \"slots\": ["
                + "{ \"id\": \"material\", \"kind\": \"passive\", \"source\": \"innate\", \"pick\": [ { \"when\": { \"type\": \"test:client_safe\" }, \"knack\": \"mypack:steady\" } ] },"
                + "{ \"id\": \"temper\", \"kind\": \"passive\", \"source\": \"derived\", \"pick\": [ { \"when\": { \"type\": \"not\", \"condition\": { \"type\": \"test:client_safe\" } }, \"knack\": \"mypack:steady\" } ] },"
                + "{ \"id\": \"active\", \"kind\": \"active\", \"source\": \"conferred\", \"knacks\": [\"mypack:surge\", \"mypack:surge\"] } ] }").getOrThrow();
        assertEquals(100, t.order());
        assertEquals(3, t.slots().size());
        assertEquals(KnackSource.INNATE, t.slots().get(0).source());
        assertEquals(KnackSource.DERIVED, t.slots().get(1).source());
        assertEquals(List.of(ResourceLocation.parse("mypack:surge")), t.activeSlot().orElseThrow().knacks());
        assertEquals(SlotKind.ACTIVE, t.slot("active").orElseThrow().kind());
        assertTrue(warnings.isEmpty(), warnings.toString());
    }

    @Test
    void twoActiveSlotsAreRefused() {
        refused("{ \"format\": 1, " + STACKS + ", \"slots\": ["
                + "{ \"id\": \"active\", \"kind\": \"active\", \"source\": \"conferred\", \"knacks\": [] },"
                + "{ \"id\": \"second\", \"kind\": \"active\", \"source\": \"conferred\", \"knacks\": [] } ] }",
                "two active slots (\"active\" and \"second\"): a tool never has more than one active knack");
    }

    @Test
    void slotRefusals() {
        refused("{ \"format\": 1, " + STACKS + ", \"slots\": [ { \"id\": \"active\", \"kind\": \"active\", \"source\": \"conferred\", \"knacks\": [], \"pick\": [] } ] }",
                "slot \"active\": one source per slot");
        refused("{ \"format\": 1, " + STACKS + ", \"slots\": [ { \"id\": \"Active\", \"kind\": \"active\", \"source\": \"conferred\", \"knacks\": [] } ] }",
                "slot \"Active\": an ID is 1 to 32 of a-z, 0-9 and _");
        refused("{ \"format\": 1, " + STACKS + ", \"slots\": [ { \"id\": \"a\", \"kind\": \"passive\", \"source\": \"conferred\", \"knacks\": [] },"
                + "{ \"id\": \"a\", \"kind\": \"passive\", \"source\": \"conferred\", \"knacks\": [] } ] }", "two slots named \"a\"");
        refused("{ \"format\": 1, " + STACKS + ", \"slots\": [] }", "slots: a list of at least one slot");
        refused("{ \"format\": 1, " + STACKS + ", \"slots\": [ { \"id\": \"a\", \"kind\": \"loud\", \"source\": \"conferred\", \"knacks\": [] } ] }",
                "slot \"a\": \"kind\" is active or passive");
        refused("{ \"format\": 1, " + STACKS + ", \"slot\": [] }", "unknown key \"slot\": a tool type file holds format, stacks, order, slots");
        refused("{ \"format\": 1, " + STACKS + ", \"order\": 1.5, \"slots\": [ { \"id\": \"a\", \"kind\": \"passive\", \"source\": \"conferred\", \"knacks\": [] } ] }",
                "order: a whole number");
    }

    @Test
    void conditionsMustAnswerOnAClient() {
        final String slots = ", \"slots\": [ { \"id\": \"a\", \"kind\": \"passive\", \"source\": \"conferred\", \"knacks\": [] } ] }";
        refused("{ \"format\": 1, \"stacks\": { \"type\": \"test:server_only\" }" + slots,
                "stacks: test:server_only needs the server; a tool type's condition must answer on a client");
        refused("{ \"format\": 1, \"stacks\": { \"type\": \"heddle:tool_cann\" }" + slots.replace("heddle", "x"),
                "stacks: no rule type heddle:tool_cann is registered");
        refused("{ \"format\": 1, \"stacks\": { \"type\": \"test:client_safe\" }, \"slots\": [ { \"id\": \"m\", \"kind\": \"passive\", \"source\": \"innate\","
                + " \"pick\": [ { \"when\": { \"type\": \"test:server_only\" }, \"knack\": \"mypack:steady\" } ] } ] }",
                "slot \"m\": pick.when: test:server_only needs the server");
    }

    @Test
    void vanillaJsonInsideARuleIsNotARuleType() {
        assertTrue(ToolTypeReader.unknownType(TestEnv.json("{ \"type\": \"test:client_safe\", \"entity\": { \"type\": \"minecraft:zombie\" } }"),
                TestEnv.env(LogicalSide.SERVER)).isEmpty());
    }

    @Test
    void unprefixedTypesAreHeddles() {
        final JsonElement json = TestEnv.json("{ \"type\": \"if\", \"condition\": { \"type\": \"compare\", \"left\": { \"type\": \"mymod:nope\" } } }");
        assertEquals(ResourceLocation.parse("mymod:nope"), ToolTypeReader.unknownType(json, TestEnv.env(LogicalSide.SERVER)).orElseThrow());
        assertTrue(ToolTypeReader.unknownType(TestEnv.json("{ \"type\": \"not\" }"), TestEnv.env(LogicalSide.SERVER)).isEmpty());
    }

    @Test
    void missingAndActivatedKnacksAreLeftOutWithAWarning() {
        final ToolType t = read("{ \"format\": 1, " + STACKS + ", \"slots\": ["
                + "{ \"id\": \"active\", \"kind\": \"active\", \"source\": \"conferred\", \"knacks\": [\"mypack:surgee\", \"mypack:surge\"] },"
                + "{ \"id\": \"side\", \"kind\": \"passive\", \"source\": \"conferred\", \"knacks\": [\"mypack:surge\", \"mypack:steady\"] } ] }").getOrThrow();
        assertEquals(List.of(ResourceLocation.parse("mypack:surge")), t.slot("active").orElseThrow().knacks());
        assertEquals(List.of(ResourceLocation.parse("mypack:steady")), t.slot("side").orElseThrow().knacks());
        assertEquals(List.of("tool type mypack:pickaxe: slot \"active\": no knack mypack:surgee (left out)",
                "tool type mypack:pickaxe: slot \"side\": mypack:surge is activated (knack:test_flat) and cannot sit in a passive slot (left out)"), warnings);
    }

    @Test
    void theSetMatchesByOrderThenId() {
        final KnackSet set = new KnackSet(KNACKS, List.of(tool("aa:b", 5), tool("zz:a", 5), tool("mypack:c", -1)), Map.of(), List.of());
        assertEquals(List.of("mypack:c", "aa:b", "zz:a"), set.toolTypes().stream().map(x -> x.id().toString()).toList());
        assertEquals(1, set.sameOrder().size());
    }

    private ToolType tool(final String id, final int order) {
        return ToolTypeReader.read(ResourceLocation.parse(id), TestEnv.json("{ \"format\": 1, " + STACKS + ", \"order\": " + order
                + ", \"slots\": [ { \"id\": \"a\", \"kind\": \"passive\", \"source\": \"conferred\", \"knacks\": [] } ] }"),
                TestEnv.env(LogicalSide.SERVER), KNACKS, warnings::add).getOrThrow();
    }
}
