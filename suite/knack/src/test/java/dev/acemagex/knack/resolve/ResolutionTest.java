package dev.acemagex.knack.resolve;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Condition;
import dev.acemagex.knack.TestEnv;
import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.api.KnackSlots;
import dev.acemagex.knack.api.KnackSource;
import dev.acemagex.knack.api.ToolType;
import dev.acemagex.knack.data.KnackReader;
import dev.acemagex.knack.data.KnackSet;
import dev.acemagex.knack.data.ToolTypeReader;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.LogicalSide;
import org.junit.jupiter.api.Test;

/** What a stack carries: its one tool type, conferred knacks in effect or stored, and innate picks. */
class ResolutionTest {

    private static final ResourceLocation SURGE = ResourceLocation.parse("mypack:surge");
    private static final ResourceLocation PULSE = ResourceLocation.parse("mypack:pulse");
    private static final ResourceLocation STEADY = ResourceLocation.parse("mypack:steady");

    private static KnackDefinition<?> knack(final ResourceLocation id, final String behaviour) {
        return KnackReader.read(id, TestEnv.json("{ \"format\": 1, \"behaviour\": \"" + behaviour + "\" }"), TestEnv.env(LogicalSide.SERVER)).getOrThrow();
    }

    private static final Map<ResourceLocation, KnackDefinition<?>> KNACKS = new TreeMap<>(Map.of(
            SURGE, knack(SURGE, "knack:test_flat"), PULSE, knack(PULSE, "knack:test_flat"), STEADY, knack(STEADY, "test:passive")));

    private static ToolType tool(final String id, final int order, final String tag, final String slots) {
        return ToolTypeReader.read(ResourceLocation.parse(id), TestEnv.json("{ \"format\": 1, \"stacks\": { \"type\": \"test:client_safe\", \"tag\": \"" + tag + "\" }, \"order\": "
                + order + ", \"slots\": " + slots + " }"), TestEnv.env(LogicalSide.SERVER), KNACKS, w -> { }).getOrThrow();
    }

    private static final String CONFERRED = "[ { \"id\": \"material\", \"kind\": \"passive\", \"source\": \"innate\", \"pick\": ["
            + "{ \"when\": { \"type\": \"test:client_safe\", \"tag\": \"never\" }, \"knack\": \"mypack:pulse\" },"
            + "{ \"when\": { \"type\": \"test:client_safe\", \"tag\": \"gold\" }, \"knack\": \"mypack:steady\" } ] },"
            + "{ \"id\": \"active\", \"kind\": \"active\", \"source\": \"conferred\", \"knacks\": [\"mypack:surge\"] } ]";
    private static final KnackSet SET = new KnackSet(KNACKS, List.of(
            tool("mypack:pickaxe", 100, "pick", CONFERRED),
            tool("mypack:any", 200, "any", "[ { \"id\": \"x\", \"kind\": \"passive\", \"source\": \"conferred\", \"knacks\": [] } ]")), Map.of(), List.of());

    /** A stack is described by the tags its conditions hold for. */
    private static Predicate<Condition> stack(final String... tags) {
        final List<String> t = List.of(tags);
        return c -> t.contains(c.source().getAsJsonObject().get("tag").getAsString());
    }

    @Test
    void theFirstToolTypeByOrder() {
        assertEquals(ResourceLocation.parse("mypack:pickaxe"), Resolution.of(SET, KnackSlots.EMPTY, stack("pick", "any")).toolType().orElseThrow().id());
        assertEquals(ResourceLocation.parse("mypack:any"), Resolution.of(SET, KnackSlots.EMPTY, stack("any")).toolType().orElseThrow().id());
        assertTrue(Resolution.of(SET, KnackSlots.EMPTY, stack()).toolType().isEmpty());
    }

    @Test
    void conferredInEffectOrStored() {
        final KnackSlots slots = KnackSlots.EMPTY.with("active", new KnackSlots.Conferred(SURGE, true)).with("gone", new KnackSlots.Conferred(SURGE, false));
        final Resolution r = Resolution.of(SET, slots, stack("pick", "gold"));
        assertEquals(List.of(STEADY, SURGE), r.on().stream().map(k -> k.knack().id()).toList());
        assertEquals(KnackSource.INNATE, r.on().get(0).source());
        assertEquals(SURGE, r.active().orElseThrow().knack().id());
        assertTrue(r.active().orElseThrow().fixed());
        assertEquals(List.of("gone"), r.stored().stream().map(s -> s.slot()).toList());

        final Resolution notAllowed = Resolution.of(SET, KnackSlots.EMPTY.with("active", new KnackSlots.Conferred(PULSE, false)), stack("pick"));
        assertTrue(notAllowed.on().isEmpty());
        assertEquals("knack.stored.not_allowed", key(notAllowed));
        final Resolution notLoaded = Resolution.of(SET, KnackSlots.EMPTY.with("active", new KnackSlots.Conferred(ResourceLocation.parse("mypack:gone"), false)), stack("pick"));
        assertEquals("knack.stored.not_loaded", key(notLoaded));
        final Resolution noType = Resolution.of(SET, KnackSlots.EMPTY.with("active", new KnackSlots.Conferred(SURGE, false)), stack());
        assertEquals("knack.stored.slot_gone", key(noType));
    }

    private static String key(final Resolution r) {
        return ((net.minecraft.network.chat.contents.TranslatableContents) r.stored().get(0).why().getContents()).getKey();
    }
}
