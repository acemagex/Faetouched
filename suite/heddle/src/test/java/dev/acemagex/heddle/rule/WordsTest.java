package dev.acemagex.heddle.rule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.TestContexts;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.ConditionType;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.Verdict;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Heddle 0.36.0: rules say themselves in plain words, and a machine recipe asks one. No language file is loaded in a plain
 * test, so what is read here are the fallbacks; {@link #said} also holds each against the shipped language file. The names
 * of items and fluids need the game: the test world's H27.
 */
class WordsTest {

    private TypeLookup lookup;
    private Reader reader;
    private JsonObject lang;

    @BeforeEach
    void setUp() throws IOException {
        lookup = new TypeLookup();
        Builtins.register(lookup);
        reader = new Reader(lookup, null);
        try (InputStream in = WordsTest.class.getClassLoader().getResourceAsStream("assets/heddle/lang/en_us.json")) {
            lang = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private Condition condition(final String json) {
        return reader.condition(JsonParser.parseString(json.replace('\'', '"'))).getOrThrow();
    }

    private String said(final String json) {
        final Component c = condition(json).says();
        inLanguageFile(c);
        return c.getString();
    }

    /** Every key of Heddle's in these words is in the language file, with the same text. */
    private void inLanguageFile(final Component c) {
        if (c.getContents() instanceof TranslatableContents t) {
            if (t.getKey().startsWith("heddle.")) assertEquals(t.getFallback(), lang.has(t.getKey()) ? lang.get(t.getKey()).getAsString() : null, t.getKey());
            for (final Object a : t.getArgs()) if (a instanceof Component inner) inLanguageFile(inner);
        }
        for (final Component s : c.getSiblings()) inLanguageFile(s);
    }

    private static String compare(final String left, final String op, final String right) {
        return "{'type':'compare','left':" + left + ",'op':'" + op + "','right':" + right + "}";
    }

    private static final String LIGHT = "{'type':'light'}";

    @Test
    void aComparisonIsSaidInThePlayersUnits() {
        assertEquals("the light is at least 8", said(compare(LIGHT, ">=", "8")));
        assertEquals("the light from the sky is below 4.5", said(compare("{'type':'light','kind':'sky'}", "<", "4.5")));
        assertEquals("the time of day is not 6:05", said(compare("{'type':'time_of_day'}", "!=", "83")));
        assertEquals("the moon is full", said(compare("{'type':'moon_phase'}", "=", "0")));
        assertEquals("health is at most 50%", said(compare("{'type':'health'}", "<=", "0.5")));
        assertEquals("(the light + health) is above (2 x the score)", said(compare("{'type':'sum','terms':[" + LIGHT + ",{'type':'health','of':'points'}]}", ">", "{'type':'product','factors':[2,{'type':'score'}]}")));
    }

    /** The day and the moon run round: "at least 19:00" would leave out the hours after midnight. */
    @Test
    void aClockAndTheMoonAreComparedAlongTheirRound() {
        final String time = "{'type':'time_of_day'}";
        assertEquals("the time of day is from 19:00 to 6:00", said(compare(time, ">=", "13000")));
        assertEquals("the time of day is from 6:00 to 5:00", said(compare("23000", ">", time)));
        assertEquals("(the time of day, rounded) is from 6:00 to 0:00", said(compare("{'type':'round','step':1000,'value':" + time + "}", "<", "18000")));
        assertEquals("the time of day is at least 24000", said(compare(time, ">=", "24000")));
        assertEquals("the time of day is below 5", said(compare(time, "<", "5")), "not from 6:00 to 6:00");
        final String moon = "{'type':'moon_phase'}";
        assertEquals("the moon is anywhere from new to waxing gibbous", said(compare(moon, ">=", "4")));
        assertEquals("the moon is anywhere from a waxing crescent to waxing gibbous", said(compare(moon, ">", "4")));
        assertEquals("the moon is anywhere from full to a waning half", said(compare(moon, "<=", "2")));
        assertEquals("the moon is full", said(compare(moon, "<", "1")));
        assertEquals("the moon is above 7", said(compare(moon, ">", "7")));
    }

    @Test
    void aNumberIsNeverSaidAsAnother() {
        assertEquals("the light is at least 0.001", said(compare(LIGHT, ">=", "0.001")));
        assertEquals("the light is at least 0.125", said(compare(LIGHT, ">=", "0.125")));
        assertEquals("the light is 0", said(compare(LIGHT, "=", "0")));
        assertEquals("a 0.004% chance", said("{'type':'chance','probability':0.00004}"));
        assertEquals("a chance of the score", said("{'type':'chance','probability':{'type':'score'}}"));
        assertEquals("(the score, never below 20% or above 80%) is at least 50%", said(compare("{'type':'clamp','value':{'type':'score'},'min':0.2,'max':0.8}", ">=", "0.5")));
        assertEquals("(the score, never above 80%) is at least (the light, rounded down)", said(compare("{'type':'clamp','value':{'type':'score'},'max':0.8}", ">=", "{'type':'round','mode':'down','value':" + LIGHT + "}")));
    }

    @Test
    void joinedConditionsKeepTheirOrderAndTheirBrackets() {
        final String dark = compare(LIGHT, "<", "8");
        final String chance = "{'type':'chance','probability':0.1}";
        final String lucky = compare("{'type':'score'}", ">=", "0.8");
        assertEquals("(the light is below 8 or a 10% chance) and the score is at least 80%",
                said("{'type':'all','conditions':[{'type':'any','conditions':[" + dark + "," + chance + "]}," + lucky + "]}"));
        assertEquals("it is not true that (the light is below 8 and a 10% chance)", said("{'type':'not','condition':{'type':'all','conditions':[" + dark + "," + chance + "]}}"));
        assertEquals("the light is below 8", said("{'type':'all','conditions':[" + dark + "]}"));
        assertEquals("(it is not true that a 10% chance) and the light is below 8", said("{'type':'all','conditions':[{'type':'not','condition':" + chance + "}," + dark + "]}"));
        assertEquals("(the light is below 8 or a 10% chance) and the score is at least 80%",
                said("{'type':'all','conditions':[{'type':'all','conditions':[{'type':'any','conditions':[" + dark + "," + chance + "]}]}," + lucky + "]}"), "through a list of one");
        assertEquals("(the light is below 8 and a 10% chance) (altar)", said("{'type':'all','subject':'altar','conditions':[" + dark + "," + chance + "]}"));
    }

    /** Written as translation keys, shown as they are: a text component needs the game (the test world's H27). */
    @Test
    void aRulesOwnWordsWinAndNeverReachItsType() {
        final AtomicInteger keys = new AtomicInteger();
        lookup.registerJava(RuleKind.CONDITION, ResourceLocation.fromNamespaceAndPath("mypack", "counts"), (ConditionType) (s, r) -> {
            keys.set(s.size());
            return DataResult.success(new Builtins.Rule.Cond(s, ctx -> Verdict.yes()));
        });
        assertEquals("at night", said("{'type':'mypack:counts','heddle_says':'at night','subject':'tool'}"));
        assertEquals(1, keys.get(), "the type sees its own key, type, alone");
        assertEquals("(at night or the light is below 8) and it is so", said("{'type':'all','conditions':[{'type':'any','conditions':[{'type':'chance','probability':1,'heddle_says':'at night'},"
                + compare(LIGHT, "<", "8") + "]},{'type':'any','conditions':[" + compare("1", "<", "2") + "," + compare("1", "<", "2") + "],'heddle_says':'it is so'}]}"));
    }

    @Test
    void aTypeWithNoWordsIsNamedAndOneThatFailsNeverBreaksATooltip() {
        assertEquals("near fire", said("{'type':'mypack:rites/near_fire'}"), "a type nobody registered");
        assertEquals("mypack.condition.rites.near_fire.says", ((TranslatableContents) condition("{'type':'mypack:rites/near_fire'}").says().getContents()).getKey());
        assertEquals("near fire (altar stone)", said("{'type':'mypack:near_fire','subject':'altar_stone'}"));
        lookup.registerJava(RuleKind.CONDITION, ResourceLocation.fromNamespaceAndPath("mypack", "breaks"), (ConditionType) (s, r) -> DataResult.success(
                new Builtins.Rule.Cond(s, ctx -> Verdict.yes()).says(() -> {
                    throw new IllegalStateException("planned");
                })));
        assertEquals("breaks", said("{'type':'mypack:breaks'}"));
    }

    @Test
    void aMachinesRuleIsAskedAtItsPlaceAndReadOnceForEachSide() {
        final BlockPos home = new BlockPos(3, 70, -5);
        lookup.registerJava(RuleKind.CONDITION, ResourceLocation.fromNamespaceAndPath("mypack", "home"), (ConditionType) (s, r) ->
                DataResult.success(new Builtins.Rule.Cond(s, (final RuleContext ctx) -> Verdict.of(ctx.position().filter(home::equals).isPresent(), Component.literal("away")))));
        final AtomicInteger reads = new AtomicInteger();
        final HolderLookup.Provider server = HolderLookup.Provider.create(Stream.empty());
        final MachineRule rule = new MachineRule("{\"type\":\"mypack:home\"}", p -> {
            reads.incrementAndGet();
            return reader;
        });
        for (int i = 0; i < 20; i++) {
            assertTrue(rule.allows(server, TestContexts.level(), home, null, false));
            assertFalse(rule.allows(server, TestContexts.level(), home, null, true));
            assertFalse(rule.allows(server, TestContexts.level(), home.above(), null, false));
            assertTrue(rule.allows(server, TestContexts.level(), home.above(), null, true));
            // LDLib2 gives a client a new object at every call, so the words are kept whatever it gives
            assertEquals("Needs: home", rule.words(() -> HolderLookup.Provider.create(Stream.empty()), false).getString());
            assertEquals("Must not be: home", rule.words(() -> HolderLookup.Provider.create(Stream.empty()), true).getString());
            assertSame(rule.words(() -> server, false), rule.words(() -> server, false), "a waiting machine is asked at every tick");
        }
        assertEquals(2, reads.get(), "once to be tested, once for its words");
    }

    /** A client gets no structures, so a predicate that asks for one is sound on the server and refused here. */
    @Test
    void aClientNamesWhatOnlyTheServerCanRead() {
        lookup.registerJava(RuleKind.CONDITION, Reader.PREDICATE, (ConditionType) (s, r) -> DataResult.error(() -> "Can't access registry"));
        lookup.registerJava(RuleKind.CONDITION, ResourceLocation.fromNamespaceAndPath("mypack", "near_a_village"), (ConditionType) (s, r) -> DataResult.error(() -> "Can't access registry"));
        final String place = "{'type':'predicate','predicate':{'condition':'minecraft:location_check','predicate':{'structures':'minecraft:village_plains'}}}";
        assertEquals("Needs: the game's test \"location check\" holds and (near a village or the light is at least 8)", needs("{'type':'all','conditions':[" + place
                + ",{'type':'any','conditions':[{'type':'mypack:near_a_village'}," + compare(LIGHT, ">=", "8") + "]}]}"));
        assertEquals("Needs: in a village", needs("{'type':'all','heddle_says':'in a village','conditions':[" + place + "]}"));
        final MachineRule there = new MachineRule(place.replace('\'', '"'), p -> reader);
        assertFalse(there.allows(HolderLookup.Provider.create(Stream.empty()), TestContexts.level(), BlockPos.ZERO, null, true), "but it is never tested so");
    }

    private String needs(final String rule) {
        final Component c = new MachineRule(rule.replace('\'', '"'), p -> reader).words(() -> HolderLookup.Provider.create(Stream.empty()), false);
        inLanguageFile(c);
        return c.getString();
    }

    @Test
    void aMachinesRuleThatDoesNotReadNeverHolds() {
        final HolderLookup.Provider server = HolderLookup.Provider.create(Stream.empty());
        for (final String bad : new String[] { "", "{\"type\":\"all\"}", "{not json" }) {
            final MachineRule rule = new MachineRule(bad, p -> reader);
            assertFalse(rule.allows(server, TestContexts.level(), BlockPos.ZERO, null, false), bad);
            assertFalse(rule.allows(server, TestContexts.level(), BlockPos.ZERO, null, true), bad);
            assertEquals("This rule cannot be read (see the log)", rule.words(() -> server, false).getString());
        }
    }
}
