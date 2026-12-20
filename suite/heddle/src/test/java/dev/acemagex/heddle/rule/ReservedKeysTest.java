package dev.acemagex.heddle.rule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.TestContexts;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.ConditionType;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.OutcomeType;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.QuantityType;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.api.Verdict;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Heddle 0.6.0's reserved setting names (B-114, H2): {@link RuleReader#RESERVED}, {@link RuleReader#RESERVED_PREFIX}
 * and {@link RuleReader#reserved(String)}, and {@link Reader} stripping {@code reason}, {@code subject} and every
 * {@code heddle_} key on a copy before any type's {@code parse} sees its settings while keeping {@code type}, reading
 * {@code reason} first, and leaving the caller's JSON and {@code source()} untouched.
 */
class ReservedKeysTest {

    private static final ResourceLocation SPY_C = ResourceLocation.fromNamespaceAndPath("pack", "spy_condition");
    private static final ResourceLocation SPY_Q = ResourceLocation.fromNamespaceAndPath("pack", "spy_quantity");
    private static final ResourceLocation SPY_O = ResourceLocation.fromNamespaceAndPath("pack", "spy_outcome");

    private Reader reader;
    private final List<JsonObject> seen = new ArrayList<>();

    @BeforeEach
    void setUp() {
        final TypeLookup lookup = new TypeLookup();
        Builtins.register(lookup);
        final ConditionType c = (s, r) -> {
            seen.add(s);
            return DataResult.success(new Builtins.Rule.Cond(s, ctx -> Verdict.no(Component.literal("spy no"))));
        };
        final QuantityType q = (s, r) -> {
            seen.add(s);
            return DataResult.success(new Builtins.Rule.Num(s, ctx -> 7.0));
        };
        final OutcomeType o = (s, r) -> {
            seen.add(s);
            return DataResult.success(new Builtins.Rule.Out(s, (ctx, out) -> {
            }));
        };
        lookup.registerJava(RuleKind.CONDITION, SPY_C, c);
        lookup.registerJava(RuleKind.QUANTITY, SPY_Q, q);
        lookup.registerJava(RuleKind.OUTCOME, SPY_O, o);
        lookup.fixJava();
        reader = new Reader(lookup, null);
    }

    private static JsonObject object(final String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    /**
     * Proves {@link RuleReader#RESERVED}, {@link RuleReader#RESERVED_PREFIX} and {@link RuleReader#reserved(String)}
     * cover Heddle's keys, handle null as false, and leave non-reserved names free (B-114, H2).
     */
    @Test
    void reservedPredicateCoversOwnNamesPrefixAndNull() {
        assertEquals(Set.of("type", "reason", "subject"), RuleReader.RESERVED);
        assertEquals("heddle_", RuleReader.RESERVED_PREFIX);
        assertFalse(RuleReader.reserved(null));
        assertTrue(RuleReader.reserved("type"));
        assertTrue(RuleReader.reserved("reason"));
        assertTrue(RuleReader.reserved("subject"));
        assertTrue(RuleReader.reserved("heddle_x"));
        assertTrue(RuleReader.reserved("heddle_note"));
        assertTrue(RuleReader.reserved("heddle_"));
        assertFalse(RuleReader.reserved("quale"));
        assertFalse(RuleReader.reserved("heddle"));
        assertFalse(RuleReader.reserved("x_heddle_"));
        assertFalse(RuleReader.reserved(""));
    }

    /**
     * Proves a spy type of each kind (condition, quantity, outcome) is handed settings with {@code type} and without
     * {@code reason}, {@code subject} and any {@code heddle_} key, while the caller's JSON and {@code source()} stay
     * whole and unchanged, nested objects keep their own keys, and {@code reason} is still read by Heddle (B-114, H2).
     */
    @Test
    void spyTypesReceiveStrippedCopyWhileCallerJsonAndSourceStayWhole() {
        final String suffix = ",\"reason\":\"pack.why\",\"subject\":\"parent_a\",\"heddle_note\":\"x\",\"heddle_\":1,\"x\":2,\"nested\":{\"reason\":\"keep\",\"heddle_note\":\"keep\"}}";
        final JsonObject cIn = object("{\"type\":\"pack:spy_condition\"" + suffix);
        final JsonObject qIn = object("{\"type\":\"pack:spy_quantity\"" + suffix);
        final JsonObject oIn = object("{\"type\":\"pack:spy_outcome\"" + suffix);
        final JsonObject cBefore = cIn.deepCopy();
        final JsonObject qBefore = qIn.deepCopy();
        final JsonObject oBefore = oIn.deepCopy();

        final Condition c = reader.condition(cIn).getOrThrow();
        final Quantity q = reader.quantity(qIn).getOrThrow();
        final Outcome o = reader.outcome(oIn).getOrThrow();

        assertEquals(3, seen.size());
        final JsonElement[] originals = {cIn, qIn, oIn};
        final JsonElement[] expected = {cBefore, qBefore, oBefore};
        final JsonElement[] sources = {c.source(), q.source(), o.source()};
        for (int i = 0; i < 3; i++) {
            final JsonObject s = seen.get(i);
            assertTrue(s.has("type"), "type stays in settings");
            assertTrue(s.has("x"), "non-reserved setting stays");
            assertFalse(s.has("reason"), "reason stripped");
            assertFalse(s.has("subject"), "subject stripped");
            assertFalse(s.has("heddle_note"), "heddle_ key stripped");
            assertFalse(s.has("heddle_"), "bare heddle_ prefix stripped");
            assertTrue(s.getAsJsonObject("nested").has("reason"), "nested object keys stay");
            assertTrue(s.getAsJsonObject("nested").has("heddle_note"), "nested heddle_ key stays");
            assertEquals(expected[i], originals[i], "caller JSON unchanged");
            assertEquals(expected[i], sources[i], "source() holds the caller's JSON whole");
            // Mutating the settings handed to the type must not change the caller's JSON or source() (deep copy).
            s.addProperty("mutated", true);
            s.getAsJsonObject("nested").addProperty("mutated", true);
            assertEquals(expected[i], originals[i], "caller JSON still unchanged after type mutation");
            assertEquals(expected[i], sources[i], "source() still unchanged after type mutation");
        }

        // Heddle reads reason before stripping it, on unfocused and focused conditions alike.
        final Condition unfocused = reader.condition(object("{\"type\":\"pack:spy_condition\",\"reason\":\"pack.why\",\"heddle_note\":\"x\"}")).getOrThrow();
        final Verdict v = unfocused.test(TestContexts.empty());
        assertFalse(v.passed());
        assertEquals("pack.why", ((TranslatableContents) v.reason().orElseThrow().getContents()).getKey());
        final Verdict focused = c.test(TestContexts.empty());
        assertFalse(focused.passed());
        assertEquals("pack.why", ((TranslatableContents) focused.reason().orElseThrow().getContents()).getKey());
    }
}
