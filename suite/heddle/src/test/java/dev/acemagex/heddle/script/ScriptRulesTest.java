package dev.acemagex.heddle.script;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import dev.acemagex.heddle.TestContexts;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.rule.Builtins;
import dev.acemagex.heddle.rule.Reader;
import dev.acemagex.heddle.rule.TypeLookup;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The {@code Heddle} script binding: script values to JSON, reading at once with a server and late without one. */
class ScriptRulesTest {

    private final AtomicBoolean serverUp = new AtomicBoolean(true);
    private final AtomicInteger readers = new AtomicInteger();
    private ScriptRules heddle;
    private final RuleContext ctx = TestContexts.empty();

    @BeforeEach
    void setUp() {
        final TypeLookup lookup = new TypeLookup();
        Builtins.register(lookup);
        lookup.fixJava();
        final Reader reader = new Reader(lookup, null);
        heddle = new ScriptRules(() -> {
            readers.incrementAndGet();
            return reader;
        }, serverUp::get);
    }

    private static Map<String, Object> map(final Object... kv) {
        final Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return m;
    }

    @Test
    void scriptValuesBecomeJson() {
        // a script's object arrives as a Map, an array as a List, numbers as doubles
        final Object rule = map("type", "compare", "left", 2.0, "op", ">", "right", map("type", "sum", "terms", List.of(0.5, 0.25)));
        assertEquals(JsonParser.parseString("{\"type\":\"compare\",\"left\":2,\"op\":\">\",\"right\":{\"type\":\"sum\",\"terms\":[0.5,0.25]}}"), ScriptRules.json(rule));
        assertEquals("70", ScriptRules.json(map("v", 70.0)).getAsJsonObject().get("v").toString(), "a whole number stays whole");
        assertEquals(JsonParser.parseString("{\"type\":\"all\",\"conditions\":[]}"), ScriptRules.json("{\"type\":\"all\",\"conditions\":[]}"), "text is JSON");
        assertThrows(IllegalArgumentException.class, () -> ScriptRules.json("{not json"));
        assertThrows(IllegalArgumentException.class, () -> ScriptRules.json(map("v", Double.NaN)));
        assertThrows(IllegalArgumentException.class, () -> ScriptRules.json(map("v", new Object())));
    }

    @Test
    void withAServerARuleReadsAtOnce() {
        assertTrue(heddle.isReady());
        final Condition c = heddle.condition(map("type", "compare", "left", 2.0, "op", ">", "right", 1.0));
        assertEquals(1, readers.get());
        assertTrue(heddle.test(c, ctx));
        assertNull(heddle.reason(c, ctx));
        final Condition no = heddle.condition(map("type", "compare", "left", 0.0, "op", ">", "right", 1.0));
        assertEquals("0 is not > 1", heddle.reason(no, ctx));
        assertEquals(3.0, heddle.value(heddle.quantity(map("type", "sum", "terms", List.of(1.0, 2.0))), ctx));
        final IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> heddle.condition(map("type", "compare", "left", 1.0)));
        assertTrue(e.getMessage().contains("heddle:compare: right: missing"), e.getMessage());
    }

    @Test
    void beforeTheServerStartsARuleReadsAtItsFirstUse() {
        serverUp.set(false);
        assertFalse(heddle.isReady());
        final Quantity q = heddle.quantity(map("type", "sum", "terms", List.of(1.0, 2.0)));
        assertEquals(0, readers.get(), "nothing is read while no server runs");
        assertEquals(JsonParser.parseString("{\"type\":\"sum\",\"terms\":[1,2]}"), q.source());
        assertThrows(IllegalStateException.class, () -> q.value(ctx), "used before the server starts: says so");
        serverUp.set(true);
        assertEquals(3.0, q.value(ctx));
        assertEquals(3.0, q.value(ctx));
        assertEquals(1, readers.get(), "read once, at its first use");
    }

    @Test
    void aLateRuleThatDoesNotReadThrowsAtEveryUse() {
        serverUp.set(false);
        final Condition c = heddle.condition(map("type", "compare", "left", 1.0));
        serverUp.set(true);
        final IllegalArgumentException first = assertThrows(IllegalArgumentException.class, () -> c.test(ctx));
        assertTrue(first.getMessage().contains("heddle:compare: right: missing"), first.getMessage());
        assertThrows(IllegalArgumentException.class, () -> c.test(ctx));
        assertEquals(1, readers.get(), "the error is kept, not read again");
    }

    /** Proves the script binding's late rules always answer {@code answersOnClient()} false, before and after first use (B-114, H8). */
    @Test
    void lateRulesAreAlwaysServerOnly() {
        serverUp.set(false);
        final Condition c = heddle.condition(map("type", "compare", "left", 2.0, "op", ">", "right", 1.0));
        final Quantity q = heddle.quantity(5.0);
        final Outcome o = heddle.outcome(List.of());
        assertFalse(c.answersOnClient());
        assertFalse(q.answersOnClient());
        assertFalse(o.answersOnClient());
        assertEquals(0, readers.get(), "asking answersOnClient does not force a premature read");

        serverUp.set(true);
        assertTrue(heddle.test(c, ctx));
        assertEquals(5.0, heddle.value(q, ctx));
        assertFalse(c.answersOnClient(), "still false after first use");
        assertFalse(q.answersOnClient(), "still false after first use");
        assertFalse(o.answersOnClient());
    }
}
