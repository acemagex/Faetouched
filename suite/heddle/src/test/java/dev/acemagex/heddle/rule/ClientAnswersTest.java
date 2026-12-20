package dev.acemagex.heddle.rule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.acemagex.heddle.TestContexts;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.ConditionType;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.OutcomeType;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.QuantityType;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.heddle.vanilla.PredicateRules;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Heddle 0.6.0's client-side capability declarations and guards (B-114, H8): every type is server-only by default,
 * Heddle combines a type's declaration for its settings with every nested rule its {@code parse} read through the
 * handed reader (recomputed at every re-parse and isolated per parse across threads), every built-in declares its
 * own capability, and a rule evaluated on a client where it cannot answer gives its stand-in and logs once per rule.
 */
class ClientAnswersTest {

    private static final ResourceLocation COND_DEFAULT = ResourceLocation.fromNamespaceAndPath("pack", "cond_default");
    private static final ResourceLocation COND_YES = ResourceLocation.fromNamespaceAndPath("pack", "cond_yes");
    private static final ResourceLocation COND_FAIL = ResourceLocation.fromNamespaceAndPath("pack", "cond_fail");
    private static final ResourceLocation QTY_DEFAULT = ResourceLocation.fromNamespaceAndPath("pack", "qty_default");
    private static final ResourceLocation QTY_YES = ResourceLocation.fromNamespaceAndPath("pack", "qty_yes");
    private static final ResourceLocation QTY_BY_FLAG = ResourceLocation.fromNamespaceAndPath("pack", "qty_by_flag");
    private static final ResourceLocation QTY_CODEC = ResourceLocation.fromNamespaceAndPath("pack", "qty_codec");
    private static final ResourceLocation OUT_DEFAULT = ResourceLocation.fromNamespaceAndPath("pack", "out_default");
    private static final ResourceLocation OUT_YES = ResourceLocation.fromNamespaceAndPath("pack", "out_yes");
    private static final ResourceLocation DYNAMIC = ResourceLocation.fromNamespaceAndPath("pack", "dynamic");

    private TypeLookup lookup;
    private Reader reader;
    private final AtomicReference<JsonObject> condParsedSettings = new AtomicReference<>();
    private final AtomicReference<JsonObject> condDeclaredSettings = new AtomicReference<>();
    private final AtomicBoolean failDeclaredCalled = new AtomicBoolean();
    private final AtomicReference<JsonObject> qtyParsedSettings = new AtomicReference<>();
    private final AtomicReference<JsonObject> qtyDeclaredSettings = new AtomicReference<>();
    private final AtomicInteger serverCondCalls = new AtomicInteger();
    private final AtomicInteger serverQtyCalls = new AtomicInteger();

    @BeforeEach
    void setUp() {
        lookup = new TypeLookup();
        Builtins.register(lookup);
        PredicateRules.register(lookup);

        lookup.registerJava(RuleKind.CONDITION, COND_DEFAULT, (ConditionType) (s, r) -> DataResult.success(new Builtins.Rule.Cond(s, ctx -> {
            serverCondCalls.incrementAndGet();
            return Verdict.yes();
        })));
        lookup.registerJava(RuleKind.CONDITION, COND_YES, new ConditionType() {
            @Override
            public DataResult<Condition> parse(final JsonObject s, final RuleReader r) {
                condParsedSettings.set(s);
                return DataResult.success(new Builtins.Rule.Cond(s, ctx -> Verdict.yes()));
            }

            @Override
            public boolean answersOnClient(final JsonObject s) {
                condDeclaredSettings.set(s);
                return true;
            }
        });
        lookup.registerJava(RuleKind.CONDITION, COND_FAIL, new ConditionType() {
            @Override
            public DataResult<Condition> parse(final JsonObject s, final RuleReader r) {
                return DataResult.error(() -> "bad settings");
            }

            @Override
            public boolean answersOnClient(final JsonObject s) {
                failDeclaredCalled.set(true);
                return true;
            }
        });

        lookup.registerJava(RuleKind.QUANTITY, QTY_DEFAULT, (QuantityType) (s, r) -> DataResult.success(new Builtins.Rule.Num(s, ctx -> {
            serverQtyCalls.incrementAndGet();
            return 42.0;
        })));
        lookup.registerJava(RuleKind.QUANTITY, QTY_YES, new QuantityType() {
            @Override
            public DataResult<Quantity> parse(final JsonObject s, final RuleReader r) {
                qtyParsedSettings.set(s);
                return DataResult.success(new Builtins.Rule.Num(s, ctx -> 7.0));
            }

            @Override
            public boolean answersOnClient(final JsonObject s) {
                qtyDeclaredSettings.set(s);
                return true;
            }
        });
        lookup.registerJava(RuleKind.QUANTITY, QTY_BY_FLAG, new QuantityType() {
            @Override
            public DataResult<Quantity> parse(final JsonObject s, final RuleReader r) {
                return DataResult.success(new Builtins.Rule.Num(s, ctx -> 1.0));
            }

            @Override
            public boolean answersOnClient(final JsonObject s) {
                return s.has("ok") && s.get("ok").getAsBoolean();
            }
        });
        lookup.registerJava(RuleKind.QUANTITY, QTY_CODEC, new QuantityType() {
            @Override
            public DataResult<Quantity> parse(final JsonObject s, final RuleReader r) {
                return r.quantityCodec().parse(JsonOps.INSTANCE, s.get("inner")).map(inner -> new Builtins.Rule.Num(s, inner::value));
            }

            @Override
            public boolean answersOnClient(final JsonObject s) {
                return true;
            }
        });

        lookup.registerJava(RuleKind.OUTCOME, OUT_DEFAULT, (OutcomeType) (s, r) -> DataResult.success(new Builtins.Rule.Out(s, (ctx, out) -> {
        })));
        lookup.registerJava(RuleKind.OUTCOME, OUT_YES, new OutcomeType() {
            @Override
            public DataResult<Outcome> parse(final JsonObject s, final RuleReader r) {
                return DataResult.success(new Builtins.Rule.Out(s, (ctx, out) -> {
                }));
            }

            @Override
            public boolean answersOnClient(final JsonObject s) {
                return true;
            }
        });

        lookup.fixJava();
        reader = new Reader(lookup, null);
    }

    private static JsonElement json(final String text) {
        return JsonParser.parseString(text);
    }

    private Condition condition(final String text) {
        return reader.condition(json(text)).getOrThrow();
    }

    private Quantity quantity(final String text) {
        return reader.quantity(json(text)).getOrThrow();
    }

    private Outcome outcome(final String text) {
        return reader.outcome(json(text)).getOrThrow();
    }

    private static String key(final Verdict v) {
        return ((TranslatableContents) v.reason().orElseThrow().getContents()).getKey();
    }

    /**
     * Proves a spy type of each kind keeps the default false, condition and quantity types declaring true answer true
     * and receive the exact same settings {@code parse} was handed (only after a successful parse), an outcome type's
     * declaration is ignored so every outcome answers false, and a rule built outside a type keeps the default false
     * (B-114, H8).
     */
    @Test
    void spyTypesFollowTheirDeclarationAndReceiveTheParsedSettings() {
        assertFalse(condition("{\"type\":\"pack:cond_default\"}").answersOnClient());
        assertFalse(quantity("{\"type\":\"pack:qty_default\"}").answersOnClient());
        assertFalse(outcome("{\"type\":\"pack:out_default\"}").answersOnClient());
        assertFalse(lookup.outcome(OUT_DEFAULT).orElseThrow().answersOnClient(new JsonObject()));

        final Condition cy = condition("{\"type\":\"pack:cond_yes\",\"reason\":\"pack.why\",\"heddle_note\":\"x\",\"v\":3}");
        assertTrue(cy.answersOnClient());
        assertSame(condParsedSettings.get(), condDeclaredSettings.get(), "condition answersOnClient receives the same settings parse did");
        assertTrue(condDeclaredSettings.get().has("type") && condDeclaredSettings.get().has("v"));
        assertFalse(condDeclaredSettings.get().has("reason") || condDeclaredSettings.get().has("heddle_note"));

        final Quantity qy = quantity("{\"type\":\"pack:qty_yes\",\"heddle_note\":\"x\",\"v\":4}");
        assertTrue(qy.answersOnClient());
        assertSame(qtyParsedSettings.get(), qtyDeclaredSettings.get(), "quantity answersOnClient receives the same settings parse did");
        assertTrue(qtyDeclaredSettings.get().has("type") && qtyDeclaredSettings.get().has("v"));
        assertFalse(qtyDeclaredSettings.get().has("heddle_note"));

        // Outcomes never answer on a client: an OutcomeType declaring true is ignored.
        assertFalse(outcome("{\"type\":\"pack:out_yes\"}").answersOnClient());

        // answersOnClient(settings) is not called when parse fails.
        assertTrue(reader.condition(json("{\"type\":\"pack:cond_fail\"}")).error().isPresent());
        assertFalse(failDeclaredCalled.get(), "answersOnClient is called only after a successful parse");

        // A type's answer can depend on its settings.
        assertTrue(quantity("{\"type\":\"pack:qty_by_flag\",\"ok\":true}").answersOnClient());
        assertFalse(quantity("{\"type\":\"pack:qty_by_flag\",\"ok\":false}").answersOnClient());

        // A rule built directly outside Heddle's reader inherits the default false (and answersOn(server) is true).
        final Condition rawCond = new Builtins.Rule.Cond(json("{}"), ctx -> Verdict.yes());
        final Quantity rawQty = new Builtins.Rule.Num(json("{}"), ctx -> 1.0);
        final Outcome rawOut = new Builtins.Rule.Out(json("{}"), (ctx, out) -> {
        });
        assertFalse(rawCond.answersOnClient());
        assertFalse(rawQty.answersOnClient());
        assertFalse(rawOut.answersOnClient());
        assertTrue(rawCond.answersOn(TestContexts.level()));
        assertTrue(rawQty.answersOn(TestContexts.level()));
        assertTrue(rawOut.answersOn(TestContexts.level()));
    }

    /**
     * Proves a combining rule answers true only when every nested rule its {@code parse} read through the handed
     * reader (directly or through a codec) answers true, at any nesting depth (B-114, H8).
     */
    @Test
    void combiningRulesFoldTheirNestedRulesAnswers() {
        assertFalse(quantity("{\"type\":\"sum\",\"terms\":[{\"type\":\"pack:qty_yes\"},{\"type\":\"pack:qty_default\"}]}").answersOnClient());
        assertTrue(quantity("{\"type\":\"sum\",\"terms\":[{\"type\":\"pack:qty_yes\"},{\"type\":\"pack:qty_yes\"}]}").answersOnClient());
        assertFalse(quantity("{\"type\":\"sum\",\"terms\":[1,{\"type\":\"product\",\"factors\":[2,{\"type\":\"pack:qty_default\"}]}]}").answersOnClient());
        assertTrue(quantity("{\"type\":\"sum\",\"terms\":[1,{\"type\":\"product\",\"factors\":[2,{\"type\":\"pack:qty_yes\"}]}]}").answersOnClient());
        assertFalse(quantity("{\"type\":\"sum\",\"terms\":[1,{\"type\":\"absentmod:unknown\"}]}").answersOnClient());

        assertFalse(condition("{\"type\":\"all\",\"conditions\":[{\"type\":\"pack:cond_yes\"},{\"type\":\"pack:cond_default\"}]}").answersOnClient());
        assertTrue(condition("{\"type\":\"all\",\"conditions\":[{\"type\":\"pack:cond_yes\"},{\"type\":\"pack:cond_yes\"}]}").answersOnClient());

        // Quantity if folds condition, then and else (even a branch that might not run).
        assertFalse(quantity("{\"type\":\"if\",\"condition\":{\"type\":\"pack:cond_yes\"},\"then\":1,\"else\":{\"type\":\"pack:qty_default\"}}").answersOnClient());
        assertFalse(quantity("{\"type\":\"if\",\"condition\":{\"type\":\"pack:cond_default\"},\"then\":1,\"else\":2}").answersOnClient());
        assertTrue(quantity("{\"type\":\"if\",\"condition\":{\"type\":\"pack:cond_yes\"},\"then\":{\"type\":\"pack:qty_yes\"},\"else\":2}").answersOnClient());

        // Quotient folds its fallback too.
        assertFalse(quantity("{\"type\":\"quotient\",\"dividend\":1,\"divisor\":2,\"fallback\":{\"type\":\"pack:qty_default\"}}").answersOnClient());
        assertTrue(quantity("{\"type\":\"quotient\",\"dividend\":1,\"divisor\":2,\"fallback\":0}").answersOnClient());

        // A type reading a nested rule via the handed reader's codec also records it.
        assertTrue(quantity("{\"type\":\"pack:qty_codec\",\"inner\":{\"type\":\"pack:qty_yes\"}}").answersOnClient());
        assertFalse(quantity("{\"type\":\"pack:qty_codec\",\"inner\":{\"type\":\"pack:qty_default\"}}").answersOnClient());
    }

    /**
     * Proves focused rules follow their inner rule's answer and bare numbers answer true (B-114, H8).
     */
    @Test
    void focusedRulesFollowTheirInnerRuleAndBareNumbersAnswerYes() {
        assertTrue(quantity("42").answersOnClient());
        assertTrue(quantity("3.5").answersOnClient());

        assertTrue(condition("{\"type\":\"pack:cond_yes\",\"subject\":\"a\"}").answersOnClient());
        assertFalse(condition("{\"type\":\"pack:cond_default\",\"subject\":\"a\"}").answersOnClient());
        assertTrue(quantity("{\"type\":\"pack:qty_yes\",\"subject\":\"a\"}").answersOnClient());
        assertFalse(quantity("{\"type\":\"pack:qty_default\",\"subject\":\"a\"}").answersOnClient());
        assertFalse(outcome("{\"type\":\"pack:out_yes\",\"subject\":\"a\"}").answersOnClient());

        assertTrue(quantity("{\"type\":\"sum\",\"terms\":[{\"type\":\"pack:qty_yes\",\"subject\":\"a\"},1]}").answersOnClient());
        assertFalse(quantity("{\"type\":\"sum\",\"terms\":[{\"type\":\"pack:qty_default\",\"subject\":\"a\"},1]}").answersOnClient());
    }

    /**
     * Proves every Heddle built-in declares its documented client capability for the settings that matter (B-114, H8).
     */
    @Test
    void everyBuiltinDeclaresItsClientCapability() {
        // light: combined and omitted kind answer no; sky and block answer yes.
        assertFalse(quantity("{\"type\":\"light\"}").answersOnClient(), "light with no kind defaults to combined (server-only)");
        assertFalse(quantity("{\"type\":\"light\",\"kind\":\"combined\"}").answersOnClient(), "light combined is server-only");
        assertTrue(quantity("{\"type\":\"light\",\"kind\":\"sky\"}").answersOnClient(), "light sky answers on a client");
        assertTrue(quantity("{\"type\":\"light\",\"kind\":\"block\"}").answersOnClient(), "light block answers on a client");
        assertFalse(quantity("{\"type\":\"sum\",\"terms\":[{\"type\":\"light\"},1]}").answersOnClient());
        assertTrue(quantity("{\"type\":\"sum\",\"terms\":[{\"type\":\"light\",\"kind\":\"sky\"},1]}").answersOnClient());

        // Built-in quantities declaring yes.
        assertTrue(quantity("{\"type\":\"constant\",\"value\":5}").answersOnClient());
        assertTrue(quantity("{\"type\":\"sum\",\"terms\":[1,2]}").answersOnClient());
        assertTrue(quantity("{\"type\":\"product\",\"factors\":[2,3]}").answersOnClient());
        assertTrue(quantity("{\"type\":\"clamp\",\"value\":5,\"min\":0,\"max\":10}").answersOnClient());
        assertTrue(quantity("{\"type\":\"curve\",\"input\":1,\"points\":[[0,0],[1,10]]}").answersOnClient());
        assertTrue(quantity("{\"type\":\"score\"}").answersOnClient());
        assertTrue(quantity("{\"type\":\"min\",\"values\":[1,2]}").answersOnClient());
        assertTrue(quantity("{\"type\":\"max\",\"values\":[1,2]}").answersOnClient());
        assertTrue(quantity("{\"type\":\"difference\",\"left\":3,\"right\":1}").answersOnClient());
        assertTrue(quantity("{\"type\":\"quotient\",\"dividend\":6,\"divisor\":2}").answersOnClient());
        assertTrue(quantity("{\"type\":\"round\",\"value\":2.5}").answersOnClient());
        assertTrue(quantity("{\"type\":\"if\",\"condition\":{\"type\":\"compare\",\"left\":1,\"op\":\"<\",\"right\":2},\"then\":1,\"else\":2}").answersOnClient());
        assertTrue(quantity("{\"type\":\"time_of_day\"}").answersOnClient());
        assertTrue(quantity("{\"type\":\"moon_phase\"}").answersOnClient());
        assertTrue(quantity("{\"type\":\"health\"}").answersOnClient());
        assertTrue(quantity("{\"type\":\"health\",\"of\":\"points\"}").answersOnClient());

        // Built-in conditions declaring yes.
        assertTrue(condition("{\"type\":\"all\",\"conditions\":[{\"type\":\"compare\",\"left\":1,\"op\":\"<\",\"right\":2}]}").answersOnClient());
        assertTrue(condition("{\"type\":\"any\",\"conditions\":[{\"type\":\"compare\",\"left\":1,\"op\":\"<\",\"right\":2}]}").answersOnClient());
        assertTrue(condition("{\"type\":\"not\",\"condition\":{\"type\":\"compare\",\"left\":1,\"op\":\"<\",\"right\":2}}").answersOnClient());
        assertTrue(condition("{\"type\":\"compare\",\"left\":1,\"op\":\"<\",\"right\":2}").answersOnClient());
        assertTrue(condition("{\"type\":\"fluid_is\",\"fluid\":\"minecraft:water\"}").answersOnClient());

        // Built-ins answering no.
        assertFalse(condition("{\"type\":\"chance\",\"probability\":0.5}").answersOnClient());
        assertFalse(quantity("{\"type\":\"random\"}").answersOnClient());
        assertFalse(quantity("{\"type\":\"random\",\"min\":0,\"max\":10,\"whole\":true}").answersOnClient());
        assertFalse(outcome("{\"type\":\"pick\",\"options\":[{\"weight\":1,\"outcome\":[]}]}").answersOnClient());
        assertFalse(outcome("{\"type\":\"sequence\",\"outcomes\":[]}").answersOnClient());
        assertFalse(outcome("[]").answersOnClient());
        assertFalse(outcome("{\"type\":\"if\",\"condition\":{\"type\":\"compare\",\"left\":1,\"op\":\"<\",\"right\":2},\"then\":[]}").answersOnClient());
        assertFalse(condition("{\"type\":\"predicate\",\"predicate\":\"mypack:night\"}").answersOnClient());
        // loot_number's parse reaches NumberProviders.CODEC (bootstrapped registries), so check its registered type directly.
        final QuantityType lootNumberType = lookup.quantity(Builtins.id("loot_number")).orElseThrow();
        assertFalse(lootNumberType.answersOnClient(json("{\"type\":\"loot_number\",\"provider\":5}").getAsJsonObject()));
    }

    /**
     * Proves that after the lookup's generation moves on (late binding / reload), {@code answersOnClient()} is
     * recomputed from the new type's declaration and never kept from the previous generation (B-114, H8).
     */
    @Test
    void reparseFollowsTheNewTypesDeclaration() {
        final Condition c = condition("{\"type\":\"pack:dynamic\"}");
        final Quantity sum = quantity("{\"type\":\"sum\",\"terms\":[{\"type\":\"pack:dynamic\"},1]}");
        assertFalse(c.answersOnClient(), "unregistered: server-only");
        assertFalse(sum.answersOnClient(), "sum with unregistered child: server-only");

        final ConditionType condYes = new ConditionType() {
            @Override
            public DataResult<Condition> parse(final JsonObject s, final RuleReader r) {
                return DataResult.success(new Builtins.Rule.Cond(s, ctx -> Verdict.yes()));
            }

            @Override
            public boolean answersOnClient(final JsonObject s) {
                return true;
            }
        };
        final QuantityType qtyYes = new QuantityType() {
            @Override
            public DataResult<Quantity> parse(final JsonObject s, final RuleReader r) {
                return DataResult.success(new Builtins.Rule.Num(s, ctx -> 2.0));
            }

            @Override
            public boolean answersOnClient(final JsonObject s) {
                return true;
            }
        };
        lookup.putSource(new TypeSource("script", Map.of(DYNAMIC, condYes), Map.of(DYNAMIC, qtyYes), Map.of()));
        assertTrue(c.answersOnClient(), "replaced by client-safe condition type");
        assertTrue(sum.answersOnClient(), "sum re-parses and picks up the new child declaration");

        final ConditionType condNo = (s, r) -> DataResult.success(new Builtins.Rule.Cond(s, ctx -> Verdict.yes()));
        final QuantityType qtyNo = (s, r) -> DataResult.success(new Builtins.Rule.Num(s, ctx -> 2.0));
        lookup.putSource(new TypeSource("script", Map.of(DYNAMIC, condNo), Map.of(DYNAMIC, qtyNo), Map.of()));
        assertFalse(c.answersOnClient(), "replaced by server-only condition type");
        assertFalse(sum.answersOnClient(), "sum drops back to server-only");

        // A late re-parse that rejects the rule's settings also becomes server-only, even if the type declares true.
        final QuantityType qtyStrictYes = new QuantityType() {
            @Override
            public DataResult<Quantity> parse(final JsonObject s, final RuleReader r) {
                return DataResult.error(() -> "needed: missing");
            }

            @Override
            public boolean answersOnClient(final JsonObject s) {
                return true;
            }
        };
        lookup.putSource(new TypeSource("script", Map.of(DYNAMIC, condYes), Map.of(DYNAMIC, qtyStrictYes), Map.of()));
        assertTrue(c.answersOnClient());
        assertFalse(sum.answersOnClient(), "failed late re-parse answers false");

        lookup.removeSource("script");
        assertFalse(c.answersOnClient(), "removed again: server-only");
        assertFalse(sum.answersOnClient());
    }

    /**
     * Proves nested-rule recording is per parse, not per reader: two threads parsing rules on the same {@link Reader}
     * at the exact same time never cross-contaminate each other's {@code answersOnClient()} (B-114, H8).
     */
    @Test
    void concurrentParsesOnOneReaderKeepIndependentRecorders() throws Exception {
        final CyclicBarrier bothParsing = new CyclicBarrier(2);
        final ResourceLocation barrierId = ResourceLocation.fromNamespaceAndPath("pack", "barrier");
        final QuantityType barrierType = new QuantityType() {
            @Override
            public DataResult<Quantity> parse(final JsonObject s, final RuleReader r) {
                try {
                    bothParsing.await(5, TimeUnit.SECONDS);
                    final DataResult<Quantity> child = r.quantity(s.get("child"));
                    bothParsing.await(5, TimeUnit.SECONDS);
                    return child.map(q -> new Builtins.Rule.Num(s, q::value));
                } catch (final Exception e) {
                    return DataResult.error(() -> "barrier failed: " + e);
                }
            }

            @Override
            public boolean answersOnClient(final JsonObject s) {
                return true;
            }
        };
        lookup.putSource(new TypeSource("script", Map.of(), Map.of(barrierId, barrierType), Map.of()));

        final ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            final Future<Quantity> yesFuture = pool.submit(() -> quantity("{\"type\":\"pack:barrier\",\"child\":{\"type\":\"pack:qty_yes\"}}"));
            final Future<Quantity> noFuture = pool.submit(() -> quantity("{\"type\":\"pack:barrier\",\"child\":{\"type\":\"pack:qty_default\"}}"));
            final Quantity yesRule = yesFuture.get(10, TimeUnit.SECONDS);
            final Quantity noRule = noFuture.get(10, TimeUnit.SECONDS);
            assertTrue(yesRule.answersOnClient(), "the client-safe parse was not tainted by the parallel server-only parse");
            assertFalse(noRule.answersOnClient(), "the server-only parse stayed server-only");
        } finally {
            pool.shutdownNow();
        }
    }

    /**
     * Proves a server-only condition or quantity evaluated on a client level gives its stand-in ({@code no} with
     * {@code heddle.rule.server_only}, or {@code 0}), never runs its body, and logs once per rule (counted through
     * {@link Bound#clientWarningsLogged()}), while a client-safe rule runs and logs nothing and server answers stay
     * unchanged (B-114, H8).
     */
    @Test
    void serverOnlyConditionAndQuantityOnAClientGiveStandInAndLogOnce() throws ReflectiveOperationException {
        final Level client = PromisesTest.clientLevel();
        final RuleContext clientCtx = RuleContext.of(client).build();
        final RuleContext serverCtx = TestContexts.empty();

        // Server-only quantity: runs on server, returns 0 and logs once on client.
        final Quantity q = quantity("{\"type\":\"pack:qty_default\"}");
        assertTrue(q.answersOn(TestContexts.level()));
        assertFalse(q.answersOn(client));
        assertEquals(42.0, q.value(serverCtx), "server answer unchanged");
        assertEquals(1, serverQtyCalls.get());
        assertEquals(0, ((Bound<?>) q).clientWarningsLogged());

        assertEquals(0.0, q.value(clientCtx), "stand-in 0 on client");
        assertEquals(1, serverQtyCalls.get(), "body never ran on client");
        assertEquals(1, ((Bound<?>) q).clientWarningsLogged(), "logged once");

        assertEquals(0.0, q.value(clientCtx));
        assertEquals(1, serverQtyCalls.get());
        assertEquals(1, ((Bound<?>) q).clientWarningsLogged(), "still logged once on repeated calls");

        // Once per rule, not once per type: a second rule of the same type logs its own once.
        final Quantity q2 = quantity("{\"type\":\"pack:qty_default\"}");
        assertEquals(0.0, q2.value(clientCtx));
        assertEquals(1, ((Bound<?>) q2).clientWarningsLogged());

        // Composite containing a server-only child gives stand-in 0 as a whole (not 5) and logs once.
        final Quantity sum = quantity("{\"type\":\"sum\",\"terms\":[5,{\"type\":\"pack:qty_default\"}]}");
        assertEquals(47.0, sum.value(serverCtx), "server composite answer unchanged");
        assertEquals(0.0, sum.value(clientCtx), "composite stops at the top with stand-in 0, not 5");
        assertEquals(1, ((Bound<?>) sum).clientWarningsLogged());

        // Client-safe quantity runs on a client and logs nothing.
        final Quantity yesSum = quantity("{\"type\":\"sum\",\"terms\":[5,{\"type\":\"pack:qty_yes\"}]}");
        assertTrue(yesSum.answersOn(client));
        assertEquals(12.0, yesSum.value(clientCtx));
        assertEquals(0, ((Bound<?>) yesSum).clientWarningsLogged());

        // Server-only condition: runs on server, returns heddle.rule.server_only and logs once on client.
        final Condition c = condition("{\"type\":\"pack:cond_default\"}");
        assertTrue(c.answersOn(TestContexts.level()));
        assertFalse(c.answersOn(client));
        assertTrue(c.test(serverCtx).passed(), "server answer unchanged");
        assertEquals(1, serverCondCalls.get());

        final Verdict v1 = c.test(clientCtx);
        assertFalse(v1.passed());
        assertEquals("heddle.rule.server_only", key(v1));
        assertEquals("This needs the server", v1.reason().orElseThrow().getString());
        assertEquals(1, serverCondCalls.get(), "body never ran on client");
        assertEquals(1, ((Bound<?>) c).clientWarningsLogged(), "logged once");

        final Verdict v2 = c.test(clientCtx);
        assertFalse(v2.passed());
        assertEquals("heddle.rule.server_only", key(v2));
        assertEquals(1, ((Bound<?>) c).clientWarningsLogged(), "still logged once on repeated calls");

        // A condition's own reason still overrides the stand-in's reason on a client, while still logging once.
        final Condition withReason = condition("{\"type\":\"pack:cond_default\",\"reason\":\"pack.custom\"}");
        final Verdict vr = withReason.test(clientCtx);
        assertFalse(vr.passed());
        assertEquals("pack.custom", key(vr));
        assertEquals(1, ((Bound<?>) withReason).clientWarningsLogged());

        // Client-safe condition runs on a client and logs nothing.
        final Condition ok = condition("{\"type\":\"compare\",\"left\":1,\"op\":\"<\",\"right\":2}");
        assertTrue(ok.answersOn(client));
        assertTrue(ok.test(clientCtx).passed());
        assertEquals(0, ((Bound<?>) ok).clientWarningsLogged());

        // Focused server-only rules on a client also give the stand-in and log once.
        final Quantity focusedQ = quantity("{\"type\":\"pack:qty_default\",\"subject\":\"missing\"}");
        assertEquals(0.0, focusedQ.value(clientCtx));
        assertEquals(1, ((BoundRules.FocusedQuantity) focusedQ).clientWarningsLogged());

        final Condition focusedC = condition("{\"type\":\"pack:cond_default\",\"subject\":\"missing\"}");
        final Verdict vf = focusedC.test(clientCtx);
        assertFalse(vf.passed());
        assertEquals("heddle.rule.server_only", key(vf));
        assertEquals(1, ((BoundRules.FocusedCondition) focusedC).clientWarningsLogged());
    }

    /**
     * Proves a rule whose type is not registered answers on a client as it does on a server, with no server-only warning
     * on top of the unknown-type one, while {@code answersOnClient()} stays false so a tooltip skips it: plain, it answers
     * "unknown type" (0 for a quantity); focused on a subject the context lacks (a plain test can make no present one),
     * it gives the server's answer (no subject) where it gave "needs the server" before (Gemini's last pass, finding 2)
     * (B-114).
     */
    @Test
    void anUnknownTypeOnAClientAnswersUnknownNotServerOnly() throws ReflectiveOperationException {
        final Level client = PromisesTest.clientLevel();
        final RuleContext clientCtx = RuleContext.of(client).build();

        final Condition c = condition("{\"type\":\"pack:no_such_condition\"}");
        assertFalse(c.answersOnClient(), "an unknown type still declares nothing for the client");
        final Verdict v = c.test(clientCtx);
        assertFalse(v.passed());
        assertEquals("heddle.rule.unknown_type", key(v));
        assertEquals(0, ((Bound<?>) c).clientWarningsLogged());

        final Quantity q = quantity("{\"type\":\"pack:no_such_quantity\"}");
        assertFalse(q.answersOnClient());
        assertEquals(0.0, q.value(clientCtx));
        assertEquals(0, ((Bound<?>) q).clientWarningsLogged());

        final Condition fc = condition("{\"type\":\"pack:no_such_condition\",\"subject\":\"missing\"}");
        final Verdict fv = fc.test(clientCtx);
        assertFalse(fv.passed());
        assertEquals(key(condition("{\"type\":\"pack:no_such_condition\",\"subject\":\"missing\"}").test(TestContexts.empty())), key(fv),
                "a focused unknown rule answers on a client as on a server");
        assertEquals(0, ((BoundRules.FocusedCondition) fc).clientWarningsLogged());

        final Quantity fq = quantity("{\"type\":\"pack:no_such_quantity\",\"subject\":\"missing\"}");
        assertEquals(0.0, fq.value(clientCtx));
        assertEquals(0, ((BoundRules.FocusedQuantity) fq).clientWarningsLogged());
    }
}
