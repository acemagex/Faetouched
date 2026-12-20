package dev.acemagex.heddle.rule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.TestContexts;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.Verdict;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Heddle 0.5.0's world types (the author's call, 2026-12-03), the parts that need no game: every refusal when read, and
 * the stand-in answer for a missing position, entity or fluid. Light, the time, the moon, a living entity's health and a
 * present fluid need the game: the test world's H7.
 */
class WorldRulesTest {

    private Reader reader;

    @BeforeEach
    void setUp() {
        final TypeLookup lookup = new TypeLookup();
        Builtins.register(lookup);
        reader = new Reader(lookup, null);
    }

    private String conditionError(final String json) {
        final DataResult<Condition> r = reader.condition(JsonParser.parseString(json));
        assertTrue(r.error().isPresent(), "expected a read error for " + json);
        return r.error().get().message();
    }

    private String quantityError(final String json) {
        final DataResult<?> r = reader.quantity(JsonParser.parseString(json));
        assertTrue(r.error().isPresent(), "expected a read error for " + json);
        return r.error().get().message();
    }

    private static String key(final Verdict v) {
        return ((TranslatableContents) v.reason().orElseThrow().getContents()).getKey();
    }

    @Test
    void lightRefusesAnUnknownKindAndIsZeroWithNoPosition() {
        assertTrue(quantityError("{\"type\":\"light\",\"kind\":\"moon\"}").contains("kind: combined, sky or block"));
        for (final String kind : new String[] { "combined", "sky", "block" }) {
            assertEquals(0.0, reader.quantity(JsonParser.parseString("{\"type\":\"light\",\"kind\":\"" + kind + "\"}")).getOrThrow().value(TestContexts.empty()));
        }
    }

    @Test
    void healthRefusesAnUnknownOfAndIsZeroWithNoEntity() {
        assertTrue(quantityError("{\"type\":\"health\",\"of\":\"hearts\"}").contains("of: share or points"));
        assertEquals(0.0, reader.quantity(JsonParser.parseString("{\"type\":\"health\"}")).getOrThrow().value(TestContexts.empty()));
        assertEquals(0.0, reader.quantity(JsonParser.parseString("{\"type\":\"health\",\"of\":\"points\"}")).getOrThrow().value(TestContexts.empty()));
    }

    @Test
    void timeAndMoonReadWithNoSettings() {
        assertTrue(reader.quantity(JsonParser.parseString("{\"type\":\"time_of_day\"}")).result().isPresent());
        assertTrue(reader.quantity(JsonParser.parseString("{\"type\":\"moon_phase\"}")).result().isPresent());
    }

    @Test
    void fluidIsRefusesWhatIsNotAFluidOrARange() {
        assertTrue(conditionError("{\"type\":\"fluid_is\"}").contains("fluid: missing"));
        assertTrue(conditionError("{\"type\":\"fluid_is\",\"fluid\":3}").contains("fluid: a fluid's ID or #a tag"));
        assertTrue(conditionError("{\"type\":\"fluid_is\",\"fluid\":\"Not Valid\"}").contains("is not a valid fluid ID"));
        assertTrue(conditionError("{\"type\":\"fluid_is\",\"fluid\":\"#Not Valid\"}").contains("is not a valid tag"));
        assertTrue(conditionError("{\"type\":\"fluid_is\",\"fluid\":\"minecraft:empty\"}").contains("minecraft:empty is no fluid"));
        assertTrue(conditionError("{\"type\":\"fluid_is\",\"fluid\":\"minecraft:water\",\"amount\":5}").contains("amount: an object"));
        assertTrue(conditionError("{\"type\":\"fluid_is\",\"fluid\":\"minecraft:water\",\"amount\":{\"least\":5}}").contains("only min and max"));
        assertTrue(conditionError("{\"type\":\"fluid_is\",\"fluid\":\"minecraft:water\",\"amount\":{\"min\":-1}}").contains("a whole number of mB from 0"));
        assertTrue(conditionError("{\"type\":\"fluid_is\",\"fluid\":\"minecraft:water\",\"amount\":{\"max\":2.5}}").contains("a whole number of mB from 0"));
        assertTrue(conditionError("{\"type\":\"fluid_is\",\"fluid\":\"minecraft:water\",\"amount\":{\"min\":10,\"max\":5}}").contains("min 10 is above max 5"));
    }

    @Test
    void fluidIsReadsATagAndARangeWithEitherEnd() {
        assertTrue(reader.condition(JsonParser.parseString("{\"type\":\"fluid_is\",\"fluid\":\"#c:water\",\"amount\":{\"min\":100}}")).result().isPresent());
        assertTrue(reader.condition(JsonParser.parseString("{\"type\":\"fluid_is\",\"fluid\":\"minecraft:water\",\"amount\":{\"max\":100}}")).result().isPresent());
        assertTrue(reader.condition(JsonParser.parseString("{\"type\":\"fluid_is\",\"fluid\":\"minecraft:water\",\"amount\":{\"min\":5,\"max\":5}}")).result().isPresent());
    }

    @Test
    void fluidIsSaysNoFluidHereWithNoFluid() {
        final Verdict v = reader.condition(JsonParser.parseString("{\"type\":\"fluid_is\",\"fluid\":\"minecraft:water\"}")).getOrThrow().test(TestContexts.empty());
        assertFalse(v.passed());
        assertEquals("heddle.condition.fluid_is.none", key(v));
    }

    @Test
    void fluidIsFocusedOnAMissingSubjectIsAStandIn() {
        final Verdict v = reader.condition(JsonParser.parseString("{\"type\":\"fluid_is\",\"subject\":\"tank\",\"fluid\":\"minecraft:water\"}")).getOrThrow().test(TestContexts.empty());
        assertEquals("heddle.rule.no_subject", key(v));
    }
}
