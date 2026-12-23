package dev.acemagex.heddle.rule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.TestContexts;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.ConditionType;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.heddle.tool.ToolRulesImpl;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Which rules read the item stack and nothing else, folded over nested rules (0.21.0), and what {@code item_is} refuses when read. */
class StackAloneTest {

    private static final String TOOL = "{\"type\":\"tool_can\",\"ability\":\"pickaxe_dig\"}";
    private static final String ITEM = "{\"type\":\"item_is\",\"item\":\"#c:tools\"}";
    private static final ResourceLocation LATE = ResourceLocation.fromNamespaceAndPath("pack", "late");

    private TypeLookup lookup;
    private Reader reader;

    @BeforeEach
    void setUp() {
        lookup = new TypeLookup();
        Builtins.register(lookup);
        lookup.registerJava(RuleKind.CONDITION, Builtins.id("tool_can"), new ToolRulesImpl().toolCan());
        reader = new Reader(lookup, null);
    }

    private Condition read(final String json) {
        return reader.condition(JsonParser.parseString(json)).getOrThrow();
    }

    private String error(final String json) {
        return reader.condition(JsonParser.parseString(json)).error().orElseThrow().message();
    }

    @Test
    void stackRulesAndWhatIsBuiltOfThemReadTheStackAlone() {
        for (final String rule : new String[] {TOOL, ITEM, "{\"type\":\"all\",\"conditions\":[" + TOOL + "," + ITEM + "]}",
                "{\"type\":\"not\",\"condition\":" + ITEM + "}",
                "{\"type\":\"compare\",\"left\":{\"type\":\"if\",\"condition\":" + ITEM + ",\"then\":1,\"else\":0},\"op\":\">\",\"right\":0.5}"}) {
            assertTrue(read(rule).readsStackAlone(), rule);
            assertTrue(read(rule).answersOnClient(), rule);
        }
    }

    @Test
    void oneRuleThatReadsMoreSpoilsTheWhole() {
        final String day = "{\"type\":\"compare\",\"left\":{\"type\":\"time_of_day\"},\"op\":\"<\",\"right\":100}";
        assertTrue(read(day).answersOnClient(), "it answers on a client, which is why the flag is a second one");
        assertFalse(read(day).readsStackAlone());
        assertFalse(read("{\"type\":\"all\",\"conditions\":[" + ITEM + "," + day + "]}").readsStackAlone());
        assertFalse(read("{\"type\":\"fluid_is\",\"fluid\":\"#c:water\"}").readsStackAlone());
        assertFalse(read("{\"type\":\"chance\",\"probability\":1}").readsStackAlone());
        assertFalse(reader.quantity(JsonParser.parseString("{\"type\":\"score\"}")).getOrThrow().readsStackAlone());
    }

    @Test
    void anotherSubjectIsNotTheStack() {
        assertFalse(read("{\"type\":\"item_is\",\"item\":\"#c:tools\",\"subject\":\"bath\"}").readsStackAlone());
        assertFalse(read("{\"type\":\"not\",\"condition\":{\"type\":\"item_is\",\"item\":\"#c:tools\",\"subject\":\"bath\"}}").readsStackAlone());
    }

    @Test
    void aTypeSaysNoUnlessItSaysYesAndItIsAskedAgainWhenTypesChange() {
        final Condition rule = read("{\"type\":\"pack:late\"}");
        assertFalse(rule.readsStackAlone(), "nobody registered it");
        lookup.registerJava(RuleKind.CONDITION, LATE, Builtins.stackCondition((s, r) -> DataResult.success(new Builtins.Rule.Cond(s, ctx -> Verdict.yes()))));
        lookup.registerJava(RuleKind.CONDITION, ResourceLocation.fromNamespaceAndPath("pack", "quiet"),
                (ConditionType) (s, r) -> DataResult.success(new Builtins.Rule.Cond(s, ctx -> Verdict.yes())));
        lookup.fixJava();
        assertTrue(rule.readsStackAlone());
        assertFalse(read("{\"type\":\"pack:quiet\"}").readsStackAlone());
    }

    @Test
    void itemIsRefusesWhatIsNoItemAndSaysNoWithNone() {
        assertTrue(error("{\"type\":\"item_is\"}").contains("item: missing (an item's ID, or #a tag)"));
        assertTrue(error("{\"type\":\"item_is\",\"item\":3}").contains("item: an item's ID or #a tag"));
        assertTrue(error("{\"type\":\"item_is\",\"item\":\"Not Valid\"}").contains("is not a valid item ID"));
        assertTrue(error("{\"type\":\"item_is\",\"item\":\"#Not Valid\"}").contains("is not a valid tag"));
        assertTrue(error("{\"type\":\"item_is\",\"item\":\"minecraft:air\"}").contains("minecraft:air is no item"));
        final Verdict none = read(ITEM).test(TestContexts.empty());
        assertFalse(none.passed());
        assertEquals("heddle.condition.item_is.none", ((TranslatableContents) none.reason().orElseThrow().getContents()).getKey());
    }
}
