package dev.acemagex.heddle.script;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.acemagex.heddle.TestContexts;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.heddle.rule.Builtins;
import dev.acemagex.heddle.rule.Reader;
import dev.acemagex.heddle.rule.RuleKind;
import dev.acemagex.heddle.rule.TypeLookup;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Script-registered types, with plain Java functions standing in for script functions (no script engine runs). */
class ScriptTypesTest {

    private static final Set<String> RESERVED = Set.of("minecraft", "heddle", "qualia");

    private TypeLookup lookup;
    private Reader reader;
    private final RuleContext ctx = TestContexts.empty();

    @BeforeEach
    void setUp() {
        lookup = new TypeLookup();
        Builtins.register(lookup);
        lookup.fixJava();
        reader = new Reader(lookup, null);
    }

    private ScriptTypes load() {
        return new ScriptTypes(RESERVED::contains);
    }

    private Condition condition(final String json) {
        return reader.condition(JsonParser.parseString(json)).getOrThrow();
    }

    private Quantity quantity(final String json) {
        return reader.quantity(JsonParser.parseString(json)).getOrThrow();
    }

    private static String key(final Verdict v) {
        return ((TranslatableContents) v.reason().orElseThrow().getContents()).getKey();
    }

    @Test
    void scriptTypesAnswerThroughRulesReadFromData() {
        final ScriptTypes t = load();
        t.condition("pack:ok", (c, s) -> s.get("ok"));
        t.quantity("pack:twice", (c, s) -> 2 * (Double) s.get("n"));
        final List<Object> seen = new ArrayList<>();
        t.outcome("pack:note", (c, o, s) -> seen.add(s.get("text")));
        lookup.putSource(t.source());

        assertTrue(condition("{\"type\":\"pack:ok\",\"ok\":true}").test(ctx).passed());
        final Verdict no = condition("{\"type\":\"pack:ok\",\"ok\":false}").test(ctx);
        assertFalse(no.passed());
        assertEquals("heddle.script.no", key(no));
        assertEquals(7.0, quantity("{\"type\":\"pack:twice\",\"n\":3.5}").value(ctx));
        reader.outcome(JsonParser.parseString("{\"type\":\"pack:note\",\"text\":\"hi\"}")).getOrThrow().apply(ctx, Outputs.none());
        assertEquals(List.of("hi"), seen);
        assertEquals(ScriptTypes.SOURCE, lookup.sourceOf(RuleKind.CONDITION, ResourceLocation.fromNamespaceAndPath("pack", "ok")));
    }

    @Test
    void settingsArrivePlainWithoutTypeOrReason() {
        final ScriptTypes t = load();
        final List<Map<String, Object>> seen = new ArrayList<>();
        t.condition("pack:look", (c, s) -> {
            seen.add(s);
            return false;
        });
        lookup.putSource(t.source());
        final Verdict v = condition("{\"type\":\"pack:look\",\"reason\":\"pack.why\",\"n\":1,\"list\":[1,\"a\",true],\"o\":{\"k\":null}}").test(ctx);
        assertEquals("pack.why", key(v), "the rule's own reason replaces the script's");
        final Map<String, Object> s = seen.get(0);
        assertEquals(Set.of("n", "list", "o"), s.keySet());
        assertEquals(1.0, s.get("n"));
        assertEquals(List.of(1.0, "a", true), s.get("list"));
        assertTrue(((Map<?, ?>) s.get("o")).containsKey("k"));
    }

    /**
     * Proves the script binding strips Heddle's reserved keys through {@code RuleReader::reserved} (including
     * {@code heddle_} keys) even when its type's {@code parse} is called directly without {@link Reader}, while
     * keeping nested keys (B-114, H2).
     */
    @Test
    void scriptBindingStripsAllHeddleReservedKeysDirectlyAndThroughReader() {
        final ScriptTypes t = load();
        final List<Map<String, Object>> seen = new ArrayList<>();
        t.condition("pack:look", (c, s) -> {
            seen.add(s);
            return true;
        });
        lookup.putSource(t.source());

        assertTrue(condition("{\"type\":\"pack:look\",\"reason\":\"pack.why\",\"heddle_note\":\"x\",\"n\":2,\"o\":{\"heddle_inner\":1}}").test(ctx).passed());
        assertEquals(Set.of("n", "o"), seen.get(0).keySet());
        assertTrue(((Map<?, ?>) seen.get(0).get("o")).containsKey("heddle_inner"));

        // Direct parse (bypassing Reader): proves ScriptTypes uses RuleReader::reserved, not a fixed set missing heddle_*.
        final JsonObject raw = JsonParser.parseString(
                "{\"type\":\"pack:look\",\"reason\":\"pack.why\",\"subject\":\"a\",\"heddle_note\":\"x\",\"n\":3}").getAsJsonObject();
        final Condition direct = t.source().conditions().get(ResourceLocation.fromNamespaceAndPath("pack", "look")).parse(raw, reader).getOrThrow();
        assertTrue(direct.test(ctx).passed());
        assertEquals(Set.of("n"), seen.get(1).keySet());
    }

    @Test
    void aRuleReadBeforeItsScriptTypeHealsAndFollowsEachLoad() {
        final Quantity q = quantity("{\"type\":\"pack:n\"}");
        assertEquals(0.0, q.value(ctx), "unknown: the stand-in");

        final ScriptTypes first = load();
        first.quantity("pack:n", (c, s) -> 1);
        lookup.putSource(first.source());
        assertEquals(1.0, q.value(ctx), "the type arrived");

        final ScriptTypes second = load();
        second.quantity("pack:n", (c, s) -> 2);
        lookup.putSource(second.source());
        assertEquals(2.0, q.value(ctx), "the next load's function");

        lookup.putSource(load().source());
        assertEquals(0.0, q.value(ctx), "a load without it: the stand-in again");
    }

    @Test
    void aThrowOrAWrongAnswerGivesTheStandInAndLogsOncePerTypeAndLoad() {
        final ScriptTypes t = load();
        final AtomicInteger calls = new AtomicInteger();
        t.condition("pack:throws", (c, s) -> {
            calls.incrementAndGet();
            throw new IllegalStateException("boom");
        });
        t.condition("pack:string", (c, s) -> "yes");
        t.quantity("pack:throws", (c, s) -> {
            throw new IllegalStateException("boom");
        });
        t.quantity("pack:nan", (c, s) -> Double.NaN);
        t.quantity("pack:text", (c, s) -> "3");
        t.outcome("pack:throws", (c, o, s) -> {
            throw new IllegalStateException("boom");
        });
        lookup.putSource(t.source());

        final Condition throwing = condition("{\"type\":\"pack:throws\"}");
        assertEquals("heddle.script.failed", key(throwing.test(ctx)));
        throwing.test(ctx);
        assertEquals(2, calls.get());
        assertEquals("heddle.script.failed", key(condition("{\"type\":\"pack:string\"}").test(ctx)));
        assertEquals(0.0, quantity("{\"type\":\"pack:throws\"}").value(ctx));
        assertEquals(0.0, quantity("{\"type\":\"pack:nan\"}").value(ctx));
        assertEquals(0.0, quantity("{\"type\":\"pack:text\"}").value(ctx));
        reader.outcome(JsonParser.parseString("{\"type\":\"pack:throws\"}")).getOrThrow().apply(ctx, Outputs.none());
        assertEquals(6, t.faultsLogged(), "one line per kind and type, however often it fails");
        // As for an unknown type, a rule's own reason replaces the stand-in's: the log holds the failure.
        assertEquals("pack.why", key(condition("{\"type\":\"pack:throws\",\"reason\":\"pack.why\"}").test(ctx)));
    }

    @Test
    void theNamespaceRule() {
        final ScriptTypes t = load();
        t.condition("minecraft:x", (c, s) -> true);
        t.condition("qualia:x", (c, s) -> true);
        t.condition("roofed", (c, s) -> true);
        t.condition("Bad:Id", (c, s) -> true);
        t.condition("pack:ok", null);
        t.condition("pack:twice", (c, s) -> true);
        t.condition("pack:twice", (c, s) -> false);
        assertEquals(1, t.size(), "only the first pack:twice stays");
        lookup.putSource(t.source());
        assertTrue(condition("{\"type\":\"pack:twice\"}").test(ctx).passed(), "the first registration of a duplicate stays");
    }

    @Test
    void aJavaIdIsNeverTakenEvenWhenItsNamespaceIsNotReserved() {
        final ScriptTypes t = new ScriptTypes(ns -> false);
        t.condition("heddle:all", (c, s) -> false);
        lookup.putSource(t.source());
        assertEquals("java", lookup.sourceOf(RuleKind.CONDITION, ResourceLocation.fromNamespaceAndPath("heddle", "all")));
        assertTrue(condition("{\"type\":\"all\",\"conditions\":[]}").test(ctx).passed());
    }

    /** Proves every script-registered type stays server-only and taints enclosing rules (B-114, H8). */
    @Test
    void scriptTypesAreAlwaysServerOnly() {
        final ScriptTypes t = load();
        t.condition("pack:c", (c, s) -> true);
        t.quantity("pack:q", (c, s) -> 5);
        t.outcome("pack:o", (c, o, s) -> null);
        lookup.putSource(t.source());

        assertFalse(condition("{\"type\":\"pack:c\"}").answersOnClient());
        assertFalse(quantity("{\"type\":\"pack:q\"}").answersOnClient());
        assertFalse(reader.outcome(JsonParser.parseString("{\"type\":\"pack:o\"}")).getOrThrow().answersOnClient());
        assertFalse(quantity("{\"type\":\"sum\",\"terms\":[{\"type\":\"pack:q\"},1]}").answersOnClient());
    }
}
