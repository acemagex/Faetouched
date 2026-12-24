package dev.acemagex.knack.rule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.knack.TestEnv;
import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.api.KnackSlots;
import dev.acemagex.knack.api.ToolType;
import dev.acemagex.knack.data.KnackReader;
import dev.acemagex.knack.data.ToolTypeReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.LogicalSide;
import org.junit.jupiter.api.Test;

/** The outcomes' decisions and what each takes off (R2: those knacks' modes end; OutcomesTest of the sketch). Which runs
 *  end for a real actor is module K's (endModeOf ends only a mode, never a knack:run run). */
class OutcomesTest {

    private static final ResourceLocation A = ResourceLocation.parse("mypack:a");
    private static final ResourceLocation B = ResourceLocation.parse("mypack:b");
    private static final ResourceLocation C = ResourceLocation.parse("mypack:c");
    private static final Map<ResourceLocation, KnackDefinition<?>> KNACKS = new TreeMap<>();

    static {
        for (final ResourceLocation id : List.of(A, B, C)) {
            KNACKS.put(id, KnackReader.read(id, TestEnv.json("{ \"format\": 1, \"behaviour\": \"knack:test_flat\" }"), TestEnv.env(LogicalSide.SERVER)).getOrThrow());
        }
    }

    private static final ToolType TYPE = ToolTypeReader.read(ResourceLocation.parse("mypack:pick"), TestEnv.json("{ \"format\": 1, \"stacks\": { \"type\": \"test:client_safe\" },"
            + " \"slots\": [ { \"id\": \"active\", \"kind\": \"active\", \"source\": \"conferred\", \"knacks\": [\"mypack:a\", \"mypack:b\"] },"
            + " { \"id\": \"side\", \"kind\": \"passive\", \"source\": \"innate\", \"pick\": [] } ] }"), TestEnv.env(LogicalSide.SERVER), KNACKS, w -> { }).getOrThrow();

    private static KnackRules.Grant grant(final String json) {
        return KnackRules.Grant.parse(TestEnv.json(json)).getOrThrow();
    }

    @Test
    void grantAndItsRefusals() {
        final List<ResourceLocation> off = new ArrayList<>();
        final KnackSlots a = KnackRules.grant(grant("{ \"knack\": \"mypack:a\" }"), TYPE, KnackSlots.EMPTY, off).orElseThrow();
        assertEquals(A, a.get("active").orElseThrow().knack(), "the first conferred slot that allows it");
        assertTrue(KnackRules.grant(grant("{ \"knack\": \"mypack:c\" }"), TYPE, KnackSlots.EMPTY, off).isEmpty(), "a knack no slot allows");
        assertTrue(KnackRules.grant(grant("{ \"knack\": \"mypack:a\", \"slot\": \"side\" }"), TYPE, KnackSlots.EMPTY, off).isEmpty(), "a slot that is not conferred");
        assertTrue(KnackRules.grant(grant("{ \"knack\": \"mypack:b\" }"), TYPE, a, off).isEmpty(), "a held slot without replace");
        assertTrue(off.isEmpty());
        final KnackSlots b = KnackRules.grant(grant("{ \"knack\": \"mypack:b\", \"replace\": true }"), TYPE, a, off).orElseThrow();
        assertEquals(B, b.get("active").orElseThrow().knack());
        assertEquals(List.of(A), off, "the knack replaced is taken off (R2)");
        final KnackSlots fixed = KnackSlots.EMPTY.with("active", new KnackSlots.Conferred(A, true));
        assertTrue(KnackRules.grant(grant("{ \"knack\": \"mypack:b\", \"replace\": true }"), TYPE, fixed, off).isEmpty(), "a fixed knack is never replaced");
    }

    @Test
    void removeWithAndWithoutForce() {
        final List<ResourceLocation> off = new ArrayList<>();
        final KnackSlots a = KnackSlots.EMPTY.with("active", new KnackSlots.Conferred(A, false));
        assertTrue(KnackRules.remove(KnackRules.Remove.parse(TestEnv.json("{ \"knack\": \"mypack:a\" }")).getOrThrow(), a, off).orElseThrow().isEmpty());
        assertEquals(List.of(A), off);
        final KnackSlots fixed = KnackSlots.EMPTY.with("active", new KnackSlots.Conferred(A, true));
        final List<ResourceLocation> none = new ArrayList<>();
        assertTrue(KnackRules.remove(KnackRules.Remove.parse(TestEnv.json("{ \"slot\": \"active\" }")).getOrThrow(), fixed, none).isEmpty());
        assertTrue(none.isEmpty(), "nothing taken off when nothing changes");
        assertTrue(KnackRules.remove(KnackRules.Remove.parse(TestEnv.json("{ \"slot\": \"active\", \"force\": true }")).getOrThrow(), fixed, none).orElseThrow().isEmpty());
    }

    @Test
    void removeByKnackTakesItOffEverySlotThatHoldsIt() {
        final KnackRules.Remove remove = KnackRules.Remove.parse(TestEnv.json("{ \"knack\": \"mypack:a\" }")).getOrThrow();
        final KnackSlots two = KnackSlots.EMPTY.with("active", new KnackSlots.Conferred(A, false)).with("left", new KnackSlots.Conferred(B, false))
                .with("side", new KnackSlots.Conferred(A, false));
        final List<ResourceLocation> off = new ArrayList<>();
        final KnackSlots after = KnackRules.remove(remove, two, off).orElseThrow();
        assertEquals(KnackSlots.EMPTY.with("left", new KnackSlots.Conferred(B, false)), after, "a copy without that knack (docs/rules.md)");
        assertEquals(List.of(A), off, "taken off, told once");
        // a fixed one stays without force, and does not shield the other
        final KnackSlots fixedFirst = KnackSlots.EMPTY.with("active", new KnackSlots.Conferred(A, true)).with("side", new KnackSlots.Conferred(A, false));
        assertEquals(KnackSlots.EMPTY.with("active", new KnackSlots.Conferred(A, true)), KnackRules.remove(remove, fixedFirst, new ArrayList<>()).orElse(fixedFirst));
        final KnackRules.Remove force = KnackRules.Remove.parse(TestEnv.json("{ \"knack\": \"mypack:a\", \"force\": true }")).getOrThrow();
        assertTrue(KnackRules.remove(force, fixedFirst, new ArrayList<>()).orElseThrow().isEmpty(), "with force every one goes");
    }

    @Test
    void aModeEndsOnlyWhenTheStackNoLongerCarriesItsKnack() {
        assertEquals(List.of(A), KnackRules.gone(List.of(A), List.of(B)));
        assertEquals(List.of(), KnackRules.gone(List.of(A), List.of(B, A)), "another slot carries it yet, so its mode goes on");
        assertEquals(List.of(A), KnackRules.gone(List.of(A), List.of()), "a stored copy is not in effect, and keeps no mode");
    }

    @Test
    void swapLeavesAFixedKnack() {
        final List<ResourceLocation> off = new ArrayList<>();
        final KnackRules.Swap next = KnackRules.Swap.parse(TestEnv.json("{ \"slot\": \"active\" }")).getOrThrow();
        final KnackSlots a = KnackSlots.EMPTY.with("active", new KnackSlots.Conferred(A, false));
        assertEquals(B, KnackRules.swap(next, TYPE, a, off).orElseThrow().get("active").orElseThrow().knack());
        assertEquals(List.of(A), off, "the knack swapped off is taken off (R2)");
        assertTrue(KnackRules.swap(next, TYPE, KnackSlots.EMPTY.with("active", new KnackSlots.Conferred(A, true)), new ArrayList<>()).isEmpty());
        assertTrue(KnackRules.swap(KnackRules.Swap.parse(TestEnv.json("{ \"slot\": \"side\" }")).getOrThrow(), TYPE, a, new ArrayList<>()).isEmpty(), "not a conferred slot");
    }

    @Test
    void aToolTypeCannotAskKnackHas() {
        final var r = ToolTypeReader.read(ResourceLocation.parse("mypack:loop"), TestEnv.json("{ \"format\": 1,"
                + " \"stacks\": { \"type\": \"all\", \"conditions\": [ { \"type\": \"knack:has\", \"knack\": \"mypack:a\" } ] },"
                + " \"slots\": [ { \"id\": \"a\", \"kind\": \"passive\", \"source\": \"conferred\", \"knacks\": [] } ] }"), TestEnv.env(LogicalSide.SERVER), KNACKS, w -> { });
        assertTrue(r.error().isPresent() && r.error().get().message().contains("knack:has asks a stack's knacks"), String.valueOf(r.error()));
    }
}
