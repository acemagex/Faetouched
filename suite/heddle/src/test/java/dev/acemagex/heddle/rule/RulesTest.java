package dev.acemagex.heddle.rule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.acemagex.heddle.TestContexts;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.ConditionType;
import dev.acemagex.heddle.api.OutcomeType;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.QuantityType;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.Verdict;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Reading rules, Heddle's joining types, the unknown-type rule and late binding, with no game running. */
class RulesTest {

    private static final ResourceLocation PACK_TEST = ResourceLocation.fromNamespaceAndPath("pack", "test");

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

    private static JsonElement json(final String text) {
        return JsonParser.parseString(text);
    }

    private Condition condition(final String text) {
        return reader.condition(json(text)).getOrThrow();
    }

    private double quantity(final String text, final RuleContext c) {
        return reader.quantity(json(text)).getOrThrow().value(c);
    }

    private String error(final DataResult<?> r) {
        assertTrue(r.error().isPresent(), "expected an error, got " + r);
        return r.error().get().message();
    }

    /** A source holding one condition type that says yes when {@code answer} is true. */
    private static TypeSource conditionSource(final boolean answer) {
        final ConditionType t = (s, r) -> DataResult.success(new Builtins.Rule.Cond(s, c -> Verdict.of(answer, Component.literal("said no"))));
        return new TypeSource("script", Map.of(PACK_TEST, t), Map.of(), Map.of());
    }

    // ---------- conditions ----------

    @Test
    void allAnyNot() {
        final String yes = "{\"type\":\"compare\",\"left\":1,\"op\":\"<\",\"right\":2}";
        final String no = "{\"type\":\"compare\",\"left\":3,\"op\":\"<\",\"right\":2}";
        assertTrue(condition("{\"type\":\"all\",\"conditions\":[" + yes + "," + yes + "]}").test(ctx).passed());
        assertFalse(condition("{\"type\":\"all\",\"conditions\":[" + yes + "," + no + "]}").test(ctx).passed());
        assertTrue(condition("{\"type\":\"all\",\"conditions\":[]}").test(ctx).passed());
        assertTrue(condition("{\"type\":\"any\",\"conditions\":[" + no + "," + yes + "]}").test(ctx).passed());
        assertFalse(condition("{\"type\":\"any\",\"conditions\":[" + no + "," + no + "]}").test(ctx).passed());
        assertFalse(condition("{\"type\":\"any\",\"conditions\":[]}").test(ctx).passed());
        assertFalse(condition("{\"type\":\"not\",\"condition\":" + yes + "}").test(ctx).passed());
        assertTrue(condition("{\"type\":\"not\",\"condition\":" + no + "}").test(ctx).passed());
    }

    @Test
    void allGivesTheFirstNosReason() {
        final Verdict v = condition("{\"type\":\"all\",\"conditions\":[{\"type\":\"compare\",\"left\":3,\"op\":\"<=\",\"right\":2}]}").test(ctx);
        assertEquals("3 is not <= 2", v.reason().orElseThrow().getString());
    }

    @Test
    void compareOperatorsAndExactEquality() {
        assertTrue(condition("{\"type\":\"compare\",\"left\":2,\"op\":\"=\",\"right\":2}").test(ctx).passed());
        assertTrue(condition("{\"type\":\"compare\",\"left\":2,\"op\":\"!=\",\"right\":3}").test(ctx).passed());
        assertTrue(condition("{\"type\":\"compare\",\"left\":2,\"op\":\">=\",\"right\":2}").test(ctx).passed());
        assertFalse(condition("{\"type\":\"compare\",\"left\":2,\"op\":\">\",\"right\":2}").test(ctx).passed());
        // = compares the doubles exactly, as documented.
        assertFalse(condition("{\"type\":\"compare\",\"left\":{\"type\":\"sum\",\"terms\":[0.1,0.2]},\"op\":\"=\",\"right\":0.3}").test(ctx).passed());
        assertTrue(error(reader.condition(json("{\"type\":\"compare\",\"left\":1,\"op\":\"~\",\"right\":2}"))).contains("op"));
    }

    @Test
    void aReasonSettingReplacesTheConditionsOwn() {
        final Verdict v = condition("{\"type\":\"compare\",\"left\":3,\"op\":\"<\",\"right\":2,\"reason\":\"pack.too_hot\"}").test(ctx);
        assertEquals("pack.too_hot", v.reason().orElseThrow().getString());
        // A reason written as a text component needs the game's registries to read: tested in the test world (H1).
    }

    @Test
    void aTypeWithNoNamespaceIsHeddles() {
        assertTrue(condition("{\"type\":\"heddle:all\",\"conditions\":[]}").test(ctx).passed());
        assertEquals(ResourceLocation.fromNamespaceAndPath("heddle", "all"), Reader.typeId("all").getOrThrow());
        assertTrue(error(reader.condition(json("{\"type\":\"Not Valid\"}"))).contains("not a valid type ID"));
    }

    @Test
    void badSettingsOfAKnownTypeAreAnErrorNamingThePath() {
        final String m = error(reader.condition(json("{\"type\":\"all\",\"conditions\":[{\"type\":\"compare\",\"left\":1,\"op\":\"<\"}]}")));
        assertTrue(m.contains("conditions[0]") && m.contains("right"), m);
        assertTrue(error(reader.condition(json("{\"conditions\":[]}"))).contains("type"));
        assertTrue(error(reader.condition(json("3"))).contains("condition"));
    }

    // ---------- quantities ----------

    @Test
    void quantities() {
        assertEquals(4.5, quantity("4.5", ctx));
        assertEquals(7, quantity("{\"type\":\"constant\",\"value\":7}", ctx));
        assertEquals(6, quantity("{\"type\":\"sum\",\"terms\":[1,2,3]}", ctx));
        assertEquals(0, quantity("{\"type\":\"sum\",\"terms\":[]}", ctx));
        assertEquals(24, quantity("{\"type\":\"product\",\"factors\":[2,3,4]}", ctx));
        assertEquals(1, quantity("{\"type\":\"product\",\"factors\":[]}", ctx));
        assertEquals(10, quantity("{\"type\":\"clamp\",\"value\":15,\"min\":0,\"max\":10}", ctx));
        assertEquals(0, quantity("{\"type\":\"clamp\",\"value\":-5,\"min\":0}", ctx));
        assertEquals(-5, quantity("{\"type\":\"clamp\",\"value\":-5,\"max\":10}", ctx));
        assertEquals(5, quantity("{\"type\":\"clamp\",\"value\":0,\"min\":5,\"max\":1}", ctx), "crossed bounds: min wins");
    }

    @Test
    void curveIsStraightBetweenPointsAndFlatBeyond() {
        final String curve = "{\"type\":\"curve\",\"input\":%s,\"points\":[[0,0],[1,10],[3,30]]}";
        assertEquals(0, quantity(curve.formatted("-4"), ctx));
        assertEquals(5, quantity(curve.formatted("0.5"), ctx));
        assertEquals(20, quantity(curve.formatted("2"), ctx));
        assertEquals(30, quantity(curve.formatted("9"), ctx));
        assertTrue(error(reader.quantity(json("{\"type\":\"curve\",\"input\":1,\"points\":[[1,0],[1,2]]}"))).contains("points[1]"));
        assertTrue(error(reader.quantity(json("{\"type\":\"curve\",\"input\":1,\"points\":[]}"))).contains("at least one"));
    }

    @Test
    void scoreReadsTheContext() {
        assertEquals(0.75, quantity("{\"type\":\"score\"}", TestContexts.withScore(0.75)));
        assertEquals(0, quantity("{\"type\":\"score\"}", ctx));
        assertEquals(0.5, quantity("{\"type\":\"score\",\"default\":0.5}", ctx));
        assertEquals(15, quantity("{\"type\":\"curve\",\"input\":{\"type\":\"score\"},\"points\":[[0,10],[1,20]]}", TestContexts.withScore(0.5)));
    }

    // ---------- outcomes ----------

    @Test
    void aBareArrayIsASequenceRunInOrder() {
        final List<String> ran = new ArrayList<>();
        final ResourceLocation note = ResourceLocation.fromNamespaceAndPath("pack", "note");
        final OutcomeType t = (s, r) -> {
            final String text = s.get("text").getAsString();
            return DataResult.success(new Builtins.Rule.Out(s, (c, o) -> ran.add(text)));
        };
        lookup.putSource(new TypeSource("script", Map.of(), Map.of(), Map.of(note, t)));
        reader.outcome(json("[{\"type\":\"pack:note\",\"text\":\"a\"},[{\"type\":\"pack:note\",\"text\":\"b\"}],{\"type\":\"pack:note\",\"text\":\"c\"}]"))
                .getOrThrow().apply(ctx, Outputs.none());
        assertEquals(List.of("a", "b", "c"), ran);
    }

    @Test
    void outputsAreFixedInSize() {
        final Outputs o = Outputs.of(new ArrayList<>(), new ArrayList<>());
        assertThrows(UnsupportedOperationException.class, () -> o.items().add(null));
        assertThrows(UnsupportedOperationException.class, () -> Outputs.none().fluids().clear());
    }

    // ---------- the unknown-type rule ----------

    @Test
    void anUnknownTypeReadsAndAnswersAsAStandIn() {
        final DataResult<Condition> c = reader.condition(json("{\"type\":\"absentmod:thing\",\"x\":1}"));
        assertTrue(c.result().isPresent(), "an unknown type is not an error");
        final Verdict v = c.getOrThrow().test(ctx);
        assertFalse(v.passed());
        assertTrue(v.reason().orElseThrow().getString().contains("absentmod:thing"));
        assertEquals(0, quantity("{\"type\":\"absentmod:thing\"}", ctx));
        reader.outcome(json("{\"type\":\"absentmod:thing\"}")).getOrThrow().apply(ctx, Outputs.none());
    }

    @Test
    void anUnknownTypeIsLoggedOncePerGeneration() {
        final ResourceLocation id = ResourceLocation.fromNamespaceAndPath("absentmod", "once");
        assertTrue(lookup.warnUnknown(RuleKind.CONDITION, id));
        assertFalse(lookup.warnUnknown(RuleKind.CONDITION, id));
        assertTrue(lookup.warnUnknown(RuleKind.QUANTITY, id), "each kind is its own");
        lookup.putSource(TypeSource.empty("script"));
        assertTrue(lookup.warnUnknown(RuleKind.CONDITION, id), "again after the generation moves");
    }

    // ---------- late binding ----------

    @Test
    void aRuleReadBeforeItsTypeArrivesHealsItself() {
        final Condition c = condition("{\"type\":\"pack:test\"}");
        assertFalse(c.test(ctx).passed());
        lookup.putSource(conditionSource(true));
        assertTrue(c.test(ctx).passed(), "the type arrived after the rule was read");
    }

    @Test
    void aReplacedTypeAnswersWithItsNewCode() {
        lookup.putSource(conditionSource(true));
        final Condition c = condition("{\"type\":\"all\",\"conditions\":[{\"type\":\"pack:test\"}]}");
        assertTrue(c.test(ctx).passed());
        lookup.putSource(conditionSource(false));
        assertFalse(c.test(ctx).passed(), "the source was replaced whole");
        lookup.removeSource("script");
        assertTrue(c.test(ctx).reason().orElseThrow().getString().contains("pack:test"), "gone again: the stand-in");
    }

    @Test
    void badSettingsAtALateResolveGiveTheStandIn() {
        lookup.putSource(conditionSource(true));
        final Condition c = condition("{\"type\":\"pack:test\"}");
        assertTrue(c.test(ctx).passed());
        final ConditionType strict = (s, r) -> s.has("needed") ? DataResult.success(new Builtins.Rule.Cond(s, x -> Verdict.yes())) : DataResult.error(() -> "needed: missing");
        lookup.putSource(new TypeSource("script", Map.of(PACK_TEST, strict), Map.of(), Map.of()));
        assertFalse(c.test(ctx).passed());
    }

    @Test
    void aLaterSourceCannotTakeAJavaId() {
        final ConditionType alwaysNo = (s, r) -> DataResult.success(new Builtins.Rule.Cond(s, x -> Verdict.no(Component.literal("hijacked"))));
        lookup.putSource(new TypeSource("script", Map.of(Builtins.id("all"), alwaysNo), Map.of(), Map.of()));
        assertTrue(condition("{\"type\":\"all\",\"conditions\":[]}").test(ctx).passed());
        assertEquals("java", lookup.sourceOf(RuleKind.CONDITION, Builtins.id("all")));
    }

    @Test
    void javaTypesAreFixedAfterRegistration() {
        assertThrows(IllegalStateException.class, () -> lookup.registerJava(RuleKind.CONDITION, PACK_TEST, (ConditionType) (s, r) -> DataResult.error(() -> "")));
        final TypeLookup fresh = new TypeLookup();
        Builtins.register(fresh);
        assertThrows(IllegalStateException.class, () -> Builtins.register(fresh), "a second registration of an ID throws");
    }

    // ---------- codecs and verdicts ----------

    @Test
    void theCodecReadsAndWritesBackTheSource() {
        final JsonElement src = json("{\"type\":\"sum\",\"terms\":[1,{\"type\":\"constant\",\"value\":2}]}");
        final Quantity q = reader.quantityCodec().parse(JsonOps.INSTANCE, src).getOrThrow();
        assertEquals(3, q.value(ctx));
        assertEquals(src, reader.quantityCodec().encodeStart(JsonOps.INSTANCE, q).getOrThrow());
    }

    @Test
    void aNoMustCarryAReason() {
        assertThrows(IllegalArgumentException.class, () -> new Verdict(false, Optional.empty()));
        assertThrows(IllegalArgumentException.class, () -> new Verdict(true, Optional.of(Component.literal("x"))));
    }

    @Test
    void aScoreOutsideZeroToOneIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> TestContexts.builder().score(1.5));
        assertThrows(IllegalArgumentException.class, () -> TestContexts.builder().score(Double.NaN));
    }

    @Test
    void quantityTypeRegistrationIsSeparateFromConditions() {
        final QuantityType one = (s, r) -> DataResult.success(new Builtins.Rule.Num(s, c -> 1));
        lookup.putSource(new TypeSource("script", Map.of(), Map.of(PACK_TEST, one), Map.of()));
        assertEquals(1, quantity("{\"type\":\"pack:test\"}", ctx));
        assertFalse(condition("{\"type\":\"pack:test\"}").test(ctx).passed(), "no condition type of that ID");
    }
}
