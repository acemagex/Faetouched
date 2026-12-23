package dev.acemagex.qualia.rule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.rule.Reader;
import dev.acemagex.heddle.rule.RuleKind;
import dev.acemagex.heddle.rule.TypeLookup;
import dev.acemagex.qualia.QualiaCore;
import dev.acemagex.qualia.TestQualia;
import dev.acemagex.qualia.quale.Definitions;
import dev.acemagex.qualia.quale.QualeSet;
import dev.acemagex.qualia.value.StackValues;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * The refusals Qualia's rule types make when they are read against a quale that is already declared. (A rule's
 * answers need stacks, so they are checked in the test world, module H's H3.) The reader is not used by these types
 * except for set_quale_from_score's optional score, so null stands in for it.
 */
class RuleReadTest {

    private static QualiaCore core() {
        final Definitions d = new Definitions(TestQualia.reader(), Optional::empty);
        d.setServer(new QualeSet(List.of(
                TestQualia.quale("mypack:origin", "{\"format\":1,\"shape\":\"test:origin\",\"carriers\":[\"item\"],\"colour\":\"red\"}"),
                TestQualia.quale("mypack:purity", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\",\"fluid\"],\"combine\":\"weighted\",\"colour\":\"red\"}"),
                TestQualia.quale("mypack:cut", "{\"format\":1,\"shape\":{\"type\":\"levels\",\"steps\":[\"rough\",\"fair\",\"clean\"]},\"carriers\":[\"item\"],\"colour\":\"red\"}"),
                TestQualia.quale("mypack:marks", "{\"format\":1,\"shape\":{\"type\":\"labels\",\"labels\":[\"a\",\"weak\",\"strong\"],\"groups\":[[\"weak\",\"strong\"]]},\"carriers\":[\"item\"],\"colour\":\"red\"}"))), Map.of());
        return new QualiaCore(TestQualia.shapes(), d, new StackValues(() -> null), () -> false);
    }

    private static boolean refusedCondition(final String json) {
        return QualeIs.type(core()).parse(TestQualia.json(json), null).error().isPresent();
    }

    private static boolean refusedOutcome(final String json) {
        final JsonObject o = TestQualia.json(json);
        return SetQuale.toValue(core()).parse(o, null).error().isPresent();
    }

    @Test
    void atLeastOnAnUnorderedShapeIsRefused() {
        assertTrue(refusedCondition("{\"type\":\"qualia:quale_is\",\"quale\":\"mypack:origin\",\"at_least\":1}"));
        assertTrue(refusedCondition("{\"type\":\"qualia:quale_is\",\"quale\":\"mypack:origin\",\"at_most\":1}"));
        assertTrue(!refusedCondition("{\"type\":\"qualia:quale_is\",\"quale\":\"mypack:origin\",\"exactly\":1}"), "exactly is allowed");
    }

    @Test
    void theConditionsOtherRefusals() {
        assertTrue(refusedCondition("{\"type\":\"qualia:quale_is\",\"quale\":\"mypack:cut\"}"), "no test");
        assertTrue(refusedCondition("{\"type\":\"qualia:quale_is\",\"quale\":\"mypack:cut\",\"at_least\":\"fair\",\"exactly\":\"fair\"}"), "two tests");
        assertTrue(refusedCondition("{\"type\":\"qualia:quale_is\",\"quale\":\"mypack:cut\",\"at_least\":\"fine\"}"), "a value the shape cannot read");
        assertTrue(refusedCondition("{\"type\":\"qualia:quale_is\",\"quale\":\"cut\",\"at_least\":\"fair\"}"), "an ID with no namespace");
        assertTrue(!refusedCondition("{\"type\":\"qualia:quale_is\",\"quale\":\"mypack:later\",\"at_least\":\"fair\"}"), "an undeclared quale reads: it is resolved late");
    }

    /** 0.10.0: only a rule that names the item reads nothing but the stack; with no carrier named the quale chooses. */
    @Test
    void onlyARuleThatNamesTheItemReadsTheStackAlone() {
        final TypeLookup lookup = new TypeLookup();
        lookup.registerJava(RuleKind.QUANTITY, QualeQuantity.ID, QualeQuantity.type(core()));
        lookup.registerJava(RuleKind.CONDITION, QualeIs.ID, QualeIs.type(core()));
        lookup.fixJava();
        final Reader reader = new Reader(lookup, null);
        for (final String carrier : List.of("", "item", "fluid", "gas", "entity")) {
            final String named = carrier.isEmpty() ? "" : ",\"carrier\":\"" + carrier + "\"";
            final Quantity q = reader.quantity(TestQualia.json("{\"type\":\"qualia:quale\",\"quale\":\"mypack:cut\"" + named + "}")).getOrThrow();
            final Condition c = reader.condition(TestQualia.json("{\"type\":\"qualia:quale_is\",\"quale\":\"mypack:cut\",\"at_least\":\"fair\"" + named + "}")).getOrThrow();
            assertEquals(carrier.equals("item"), q.readsStackAlone(), carrier);
            assertEquals(carrier.equals("item"), c.readsStackAlone(), carrier);
        }
    }

    @Test
    void positionsNeedACarrierForAQualeOfBothKinds() {
        assertTrue(refusedOutcome("{\"type\":\"qualia:set_quale\",\"quale\":\"mypack:purity\",\"value\":70,\"outputs\":[0]}"));
        assertTrue(!refusedOutcome("{\"type\":\"qualia:set_quale\",\"quale\":\"mypack:purity\",\"value\":70,\"outputs\":[0],\"carrier\":\"fluid\"}"));
        assertTrue(!refusedOutcome("{\"type\":\"qualia:set_quale\",\"quale\":\"mypack:cut\",\"value\":\"fair\",\"outputs\":[0]}"), "a quale on one kind needs none");
        assertTrue(refusedOutcome("{\"type\":\"qualia:set_quale\",\"quale\":\"mypack:cut\",\"value\":\"fine\"}"), "a value the shape cannot read");
        assertTrue(refusedOutcome("{\"type\":\"qualia:set_quale\",\"quale\":\"mypack:cut\"}"), "no value");
        assertTrue(refusedOutcome("{\"type\":\"qualia:set_quale\",\"quale\":\"mypack:cut\",\"value\":\"fair\",\"carrier\":\"gas\"}"), "no rule writes gas");
    }

    @Test
    void aLabelsQualesTestsAndWriteModes() {
        assertTrue(!refusedCondition("{\"type\":\"qualia:quale_is\",\"quale\":\"mypack:marks\",\"has\":[\"weak\",\"strong\"]}"), "has, its own test, with any labels");
        assertTrue(refusedCondition("{\"type\":\"qualia:quale_is\",\"quale\":\"mypack:marks\",\"at_least\":\"a\"}"), "at_least on labels");
        assertTrue(refusedCondition("{\"type\":\"qualia:quale_is\",\"quale\":\"mypack:cut\",\"has\":\"fair\"}"), "has on levels");
        assertTrue(!refusedOutcome("{\"type\":\"qualia:set_quale\",\"quale\":\"mypack:marks\",\"mode\":\"remove\",\"value\":[\"weak\",\"strong\"]}"));
        assertTrue(refusedOutcome("{\"type\":\"qualia:set_quale\",\"quale\":\"mypack:marks\",\"mode\":\"add\",\"value\":[\"weak\",\"strong\"]}"), "add takes a value that could be stored");
        assertTrue(refusedOutcome("{\"type\":\"qualia:set_quale\",\"quale\":\"mypack:cut\",\"mode\":\"add\",\"value\":\"fair\"}"), "levels offers replace only");
        assertTrue(SetQuale.fromScore(core()).parse(TestQualia.json("{\"type\":\"qualia:set_quale_from_score\",\"quale\":\"mypack:marks\"}"), null).error().isPresent(),
                "a score on labels, which have no way back from one");
    }

    @Test
    void duringAReloadNothingIsCheckedAgainstTheOldSet() {
        final QualiaCore core = core();
        core.definitions().beginReload();
        assertTrue(QualeIs.type(core).parse(TestQualia.json("{\"type\":\"qualia:quale_is\",\"quale\":\"mypack:cut\",\"at_least\":\"fine\"}"), null).error().isEmpty(),
                "a value only the new file may hold reads while the reload is under way; it is checked at its first answer");
        core.definitions().clearServer();
        assertTrue(QualeIs.type(core).parse(TestQualia.json("{\"type\":\"qualia:quale_is\",\"quale\":\"mypack:cut\",\"at_least\":\"fine\"}"), null).error().isEmpty(),
                "after the server stops no set is left to check against");
    }

    /**
     * Proves {@code qualia:quale_is} with one test and a {@code heddle_} key (or {@code subject}) beside it reads with
     * {@code at_least} as its one test, both through Heddle's {@link Reader} and directly, while Qualia's non-condition
     * reserved names remain refused as tests (B-114, H2).
     */
    @Test
    void aHeddleReservedKeyBesideATestReads() {
        final Definitions d = new Definitions(TestQualia.reader(), Optional::empty);
        d.setServer(new QualeSet(List.of(
                TestQualia.quale("p:purity", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\",\"fluid\"],\"combine\":\"weighted\",\"colour\":\"red\"}"))), Map.of());
        final QualiaCore c = new QualiaCore(TestQualia.shapes(), d, new StackValues(() -> null), () -> false);

        final TypeLookup lookup = new TypeLookup();
        lookup.registerJava(RuleKind.CONDITION, QualeIs.ID, QualeIs.type(c));
        lookup.fixJava();
        final Reader reader = new Reader(lookup, null);

        final JsonObject ok = TestQualia.json("{\"type\":\"qualia:quale_is\",\"quale\":\"p:purity\",\"at_least\":50,\"heddle_note\":\"x\"}");
        final JsonObject before = ok.deepCopy();
        final Condition cond = reader.condition(ok).getOrThrow();
        assertEquals(before, ok, "caller JSON untouched");
        assertEquals(before, cond.source(), "source keeps heddle_note");
        final DataResult<Condition> badThroughReader = reader.condition(
                TestQualia.json("{\"type\":\"qualia:quale_is\",\"quale\":\"p:purity\",\"at_least\":101,\"heddle_note\":\"x\"}"));
        assertTrue(badThroughReader.error().orElseThrow().message().contains("at_least"), "at_least is the one test read");

        // Direct parse without Heddle's Reader: QualeIs itself skips Heddle's reserved keys and refuses Qualia's non-tests.
        assertFalse(QualeIs.type(c).parse(ok, null).error().isPresent());
        assertFalse(QualeIs.type(c).parse(TestQualia.json("{\"type\":\"qualia:quale_is\",\"quale\":\"p:purity\",\"at_least\":50,\"subject\":\"a\"}"), null).error().isPresent());
        assertTrue(QualeIs.type(c).parse(TestQualia.json("{\"type\":\"qualia:quale_is\",\"quale\":\"p:purity\",\"at_least\":101,\"heddle_note\":\"x\"}"), null)
                .error().orElseThrow().message().contains("at_least"));
        assertTrue(QualeIs.type(c).parse(TestQualia.json("{\"type\":\"qualia:quale_is\",\"quale\":\"p:purity\",\"stored\":true}"), null)
                .error().orElseThrow().message().contains("is not a test"));
        assertTrue(QualeIs.type(c).parse(TestQualia.json("{\"type\":\"qualia:quale_is\",\"quale\":\"p:purity\",\"at_least\":50,\"value\":50}"), null)
                .error().orElseThrow().message().contains("is not a test"));
    }

    /**
     * Proves {@code qualia:quale} and {@code qualia:quale_is} declare that they answer on a client (both directly on
     * their rule types and when bound through Heddle's {@link Reader}), while Qualia's three outcomes keep the default
     * server-only declaration (B-114, H8).
     */
    @Test
    void qualiasReadTypesAnswerOnAClientAndOutcomesDoNot() {
        final QualiaCore c = core();
        final JsonObject empty = new JsonObject();
        assertTrue(QualeQuantity.type(c).answersOnClient(empty));
        assertTrue(QualeIs.type(c).answersOnClient(empty));
        assertFalse(SetQuale.toValue(c).answersOnClient(empty));
        assertFalse(SetQuale.fromScore(c).answersOnClient(empty));
        assertFalse(SetQuale.fromNumber(c).answersOnClient(empty));

        final TypeLookup lookup = new TypeLookup();
        lookup.registerJava(RuleKind.QUANTITY, QualeQuantity.ID, QualeQuantity.type(c));
        lookup.registerJava(RuleKind.CONDITION, QualeIs.ID, QualeIs.type(c));
        lookup.registerJava(RuleKind.OUTCOME, SetQuale.TO_VALUE, SetQuale.toValue(c));
        lookup.registerJava(RuleKind.OUTCOME, SetQuale.FROM_SCORE, SetQuale.fromScore(c));
        lookup.registerJava(RuleKind.OUTCOME, SetQuale.FROM_NUMBER, SetQuale.fromNumber(c));
        lookup.fixJava();
        final Reader reader = new Reader(lookup, null);

        final Quantity qty = reader.quantity(TestQualia.json("{\"type\":\"qualia:quale\",\"quale\":\"mypack:purity\"}")).getOrThrow();
        final Condition cond = reader.condition(TestQualia.json("{\"type\":\"qualia:quale_is\",\"quale\":\"mypack:purity\",\"at_least\":50}")).getOrThrow();
        final Outcome toValue = reader.outcome(TestQualia.json("{\"type\":\"qualia:set_quale\",\"quale\":\"mypack:purity\",\"value\":50}")).getOrThrow();
        final Outcome fromScore = reader.outcome(TestQualia.json("{\"type\":\"qualia:set_quale_from_score\",\"quale\":\"mypack:purity\"}")).getOrThrow();
        final Outcome fromNumber = reader.outcome(TestQualia.json("{\"type\":\"qualia:set_quale_from_number\",\"quale\":\"mypack:purity\",\"number\":50}")).getOrThrow();

        assertTrue(qty.answersOnClient());
        assertTrue(cond.answersOnClient());
        assertFalse(toValue.answersOnClient());
        assertFalse(fromScore.answersOnClient());
        assertFalse(fromNumber.answersOnClient());
    }
}
