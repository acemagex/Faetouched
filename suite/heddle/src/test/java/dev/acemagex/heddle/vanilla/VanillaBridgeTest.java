package dev.acemagex.heddle.vanilla;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.TestContexts;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.Subject;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.heddle.rule.Builtins;
import dev.acemagex.heddle.rule.Reader;
import dev.acemagex.heddle.rule.TypeLookup;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Heddle 0.5.0's bridge to vanilla, the parts that need no game: the settings {@code predicate} and {@code loot_number}
 * refuse before vanilla's codecs are reached, a predicate by ID reads and binds late, a {@code subject} focus on a missing
 * subject answers as a stand-in, a predicate on a level that is not a server level answers no without throwing, and the
 * block subject's additions that read no level. Everything that tests a predicate, rolls a loot table or reads a block is
 * the test world's (H7, docs/testing.md): vanilla's codecs and validator need the bootstrapped registries.
 */
class VanillaBridgeTest {

    private Reader reader;

    @BeforeEach
    void setUp() {
        final TypeLookup lookup = new TypeLookup();
        Builtins.register(lookup);
        PredicateRules.register(lookup);
        reader = new Reader(lookup, null);
    }

    private static JsonElement json(final String text) {
        return JsonParser.parseString(text);
    }

    private static String key(final Verdict v) {
        return ((TranslatableContents) v.reason().orElseThrow().getContents()).getKey();
    }

    private String conditionError(final String text) {
        final DataResult<Condition> r = reader.condition(json(text));
        assertTrue(r.error().isPresent(), "expected a read error for " + text);
        return r.error().get().message();
    }

    @Test
    void predicateRefusesWhatIsNotAConditionOrAnId() {
        assertTrue(conditionError("{\"type\":\"predicate\"}").contains("predicate: missing"));
        assertTrue(conditionError("{\"type\":\"predicate\",\"predicate\":[]}").contains("predicate: an object"));
        assertTrue(conditionError("{\"type\":\"predicate\",\"predicate\":3}").contains("predicate: an object"));
        assertTrue(conditionError("{\"type\":\"predicate\",\"predicate\":\"Not Valid\"}").contains("not a valid predicate ID"));
    }

    @Test
    void predicateByIdReadsWithoutLookingItUpAndKeepsItsSource() {
        final String text = "{\"type\":\"predicate\",\"predicate\":\"mypack:night\"}";
        final Condition c = reader.condition(json(text)).getOrThrow();
        assertEquals(json(text), c.source());
    }

    @Test
    void predicateOnALevelThatIsNotAServerLevelAnswersNoWithoutThrowing() {
        final Condition c = reader.condition(json("{\"type\":\"predicate\",\"predicate\":\"mypack:night\"}")).getOrThrow();
        final Verdict v = c.test(TestContexts.empty());
        assertFalse(v.passed());
        assertEquals("heddle.condition.predicate.client", key(v));
    }

    @Test
    void predicateFocusedOnAMissingSubjectIsAStandIn() {
        final Condition c = reader.condition(json("{\"type\":\"predicate\",\"subject\":\"below\",\"predicate\":\"mypack:night\"}")).getOrThrow();
        assertEquals("heddle.rule.no_subject", key(c.test(TestContexts.empty())));
    }

    @Test
    void lootNumberRefusesAMissingOrListProvider() {
        final DataResult<?> missing = reader.quantity(json("{\"type\":\"loot_number\"}"));
        assertTrue(missing.error().orElseThrow().message().contains("provider: missing"));
        final DataResult<?> list = reader.quantity(json("{\"type\":\"loot_number\",\"provider\":[1]}"));
        assertTrue(list.error().orElseThrow().message().contains("provider: a number or an object"));
    }

    @Test
    void blockIsAKindAddedAfterTheOthers() {
        assertEquals(List.of(Subject.Kind.ITEM, Subject.Kind.FLUID, Subject.Kind.ENTITY, Subject.Kind.BLOCK), List.of(Subject.Kind.values()));
    }

    @Test
    void aContextBuiltAsIn040HasNoBlock() {
        assertTrue(TestContexts.empty().block().isEmpty());
    }

    @Test
    void blockSubjectRefusesABadName() {
        assertThrows(IllegalArgumentException.class, () -> TestContexts.builder().blockSubject("Below", BlockPos.ZERO));
    }

    @Test
    void ownBlockClearedByNullNeedsNoPosition() {
        assertTrue(TestContexts.builder().block(null).build().block().isEmpty());
    }

    @Test
    void theSubjectNamesAreVanillasParameterNames() {
        // a public promise (suite/heddle/docs/rules-vanilla-bridge.md): the names a loot context's things arrive under
        assertEquals(List.of("this_entity", "attacking_entity", "direct_attacking_entity", "last_damage_player", "tool", "block_state"),
                List.of(LootBridge.THIS_ENTITY, LootBridge.ATTACKING_ENTITY, LootBridge.DIRECT_ATTACKING_ENTITY, LootBridge.LAST_DAMAGE_PLAYER,
                        LootBridge.TOOL, LootBridge.BLOCK_STATE));
        for (final String n : List.of(LootBridge.THIS_ENTITY, LootBridge.BLOCK_STATE)) assertTrue(Subject.isValidName(n));
    }

    /**
     * The loop guard counts open crossings, not crossings ever made (B-114, S3: the analyst's mutant M6, a counter
     * that never went down, passed every plain test): a hundred balanced crossings leave room for more, and the
     * guard still stops the seventeenth nested one.
     */
    @Test
    void theLoopGuardCountsOnlyOpenCrossings() {
        for (int i = 0; i < 100; i++) {
            assertTrue(LootBridge.enter(), "crossing " + i + " after balanced ones");
            LootBridge.exit();
        }
        int opened = 0;
        while (opened < 40 && LootBridge.enter()) opened++;
        for (int i = 0; i < opened; i++) LootBridge.exit();
        assertEquals(LootBridge.MAX_DEPTH, opened, "nested crossings stop at the limit");
        assertTrue(LootBridge.enter(), "and every one closed again");
        LootBridge.exit();
    }
}
