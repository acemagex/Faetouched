package dev.acemagex.stint.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.stint.TestEnv;
import java.util.List;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

/** What is asked of the hand again at every act (0.24.0). {@code compare} stands for a rule that reads the held stack alone. */
class HandRuleTest {

    private static final String TOOL = "{ \"type\": \"heddle:compare\", \"left\": 1, \"op\": \">=\", \"right\": 1 }";
    private static final String CHANCE = "{ \"type\": \"heddle:chance\", \"probability\": 0.5 }";

    private static List<String> sent(final String needs) {
        return HandRule.of(TestEnv.json(needs), TestEnv.RULES).sent();
    }

    private static String text(final String json) {
        return TestEnv.json(json).toString();
    }

    @Test
    void aConditionOfTheHandIsAskedAgainAndNoOther() {
        assertEquals(List.of(text(TOOL)), sent(TOOL));
        assertTrue(TestEnv.RULES.condition(TestEnv.json(CHANCE)).result().isPresent(), "it reads, so what follows is of what it asks");
        assertEquals(List.of(), sent(CHANCE), "a chance is drawn once, when the step begins");
        assertEquals(List.of(), sent("{ \"type\": \"heddle:compare\", \"left\": 1, \"op\": \">=\", \"right\": 1, \"subject\": \"grip\" }"), "of an input, not of the hand");
    }

    @Test
    void ofSeveralJoinedTheOnesOfTheHandAre() {
        assertEquals(List.of(text(TOOL), text(TOOL)), sent("{ \"type\": \"all\", \"conditions\": [" + CHANCE + ", " + TOOL + ", { \"type\": \"heddle:all\", \"conditions\": [" + TOOL + "] }] }"));
        assertEquals(List.of(), sent("{ \"type\": \"any\", \"conditions\": [" + TOOL + ", " + CHANCE + "] }"), "one of several is all or nothing");
        assertEquals(List.of(), sent("{ \"type\": \"all\", \"subject\": \"grip\", \"conditions\": [" + TOOL + "] }"), "all of them of an input");
    }

    @Test
    void theReasonGivenForThemTogetherIsReadOfEach() {
        final JsonObject one = TestEnv.json(TOOL);
        one.addProperty("reason", "mypack.saw");
        assertEquals(List.of(one.toString()), sent("{ \"type\": \"all\", \"reason\": \"mypack.saw\", \"conditions\": [" + TOOL + ", " + CHANCE + "] }"));
    }

    @Test
    void ofSeveralFilesOnlyWhatAllAsk() {
        assertEquals(List.of("a saw"), HandRule.agreed(List.of(List.of("a saw"), List.of("a saw"))));
        assertEquals(List.of(), HandRule.agreed(List.of(List.of("a knife"), List.of("a saw"))), "which one takes the piece is not known");
        assertEquals(List.of(), HandRule.agreed(List.of(List.of("a knife"), List.of())), "one of them asks for none");
        assertEquals(List.of(), HandRule.agreed(List.of()));
    }

    private record Fixed(Verdict verdict, boolean readsStackAlone) implements Condition {
        @Override
        public Verdict test(final RuleContext ctx) {
            return verdict;
        }

        @Override
        public JsonElement source() {
            return new JsonObject();
        }
    }

    @Test
    void theFirstRuleThatSaysNoGivesItsReason() {
        final Verdict no = Verdict.no(Component.literal("take a saw"));
        assertEquals(Optional.empty(), HandRule.NONE.lacks(null), "work that names no tool asks for none");
        assertEquals(Optional.empty(), new HandRule(List.of(new Fixed(Verdict.yes(), true), new Fixed(no, false))).lacks(null), "a rule of something else has been asked");
        assertEquals("take a saw", new HandRule(List.of(new Fixed(Verdict.yes(), true), new Fixed(no, true))).lacks(null).orElseThrow().getString());
    }

    @Test
    void aClientReadsWhatItWasSent() {
        final CompoundTag t = new CompoundTag();
        HandRule.put(t, sent(TOOL));
        assertEquals(sent(TOOL), HandRule.read(HandRule.get(t), TestEnv.RULES).sent());
        assertEquals(List.of(), HandRule.read(List.of("{", "{ \"type\": \"mypack:unheard_of\" }"), TestEnv.RULES).sent(), "what it cannot read it leaves to the server");
        assertEquals(List.of(), HandRule.get(new CompoundTag()));
    }

    @Test
    void aStepWaitingForItsToolIsNotTakenForBegun() {
        final CompoundTag waits = new CompoundTag();
        waits.putBoolean(HandRule.WAITS, true);
        assertFalse(HandRule.begun(Optional.of(waits)));
        assertFalse(HandRule.begun(Optional.empty()));
        assertTrue(HandRule.begun(Optional.of(new CompoundTag())));
    }
}
