package dev.acemagex.heddle.tool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.TestContexts;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.heddle.rule.Builtins;
import dev.acemagex.heddle.rule.Reader;
import dev.acemagex.heddle.rule.RuleKind;
import dev.acemagex.heddle.rule.TypeLookup;
import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.neoforged.neoforge.common.ItemAbility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * {@code heddle:tool_can} and {@link ToolRulesImpl} without the game (suite/heddle/docs/actions-and-guards.md): the settings it
 * refuses, the answer with no stack, an ability looked up at test time (made late), and that it answers on a client.
 * A real stack needs the game's registries, so a pickaxe's yes is a test-world row (module H).
 */
class ToolRulesTest {

    private Reader reader;
    private final ToolRulesImpl tools = new ToolRulesImpl();

    @BeforeEach
    void setUp() {
        final TypeLookup lookup = new TypeLookup();
        Builtins.register(lookup);
        lookup.registerJava(RuleKind.CONDITION, Builtins.id("tool_can"), tools.toolCan());
        reader = new Reader(lookup, null);
    }

    private DataResult<Condition> read(final String json) {
        return reader.condition(JsonParser.parseString(json));
    }

    @Test
    void settingsAreChecked() {
        assertTrue(read("{\"type\":\"tool_can\"}").error().isPresent());
        assertTrue(read("{\"type\":\"tool_can\",\"ability\":3}").error().isPresent());
        assertTrue(read("{\"type\":\"tool_can\",\"ability\":\" \"}").error().isPresent());
        assertTrue(read("{\"type\":\"heddle:tool_can\",\"ability\":\"pickaxe_dig\"}").result().isPresent());
    }

    @Test
    void noStackAnswersNo() {
        final Verdict v = read("{\"type\":\"tool_can\",\"ability\":\"pickaxe_dig\"}").getOrThrow().test(TestContexts.empty());
        assertFalse(v.passed());
        assertEquals("heddle.condition.tool_can.none", key(v));
    }

    @Test
    void anAbilityIsLookedUpWhenAsked() {
        final String late = "heddle_test_made_late";
        assertTrue(tools.ability(late).isEmpty(), "not made yet");
        final Condition rule = read("{\"type\":\"tool_can\",\"ability\":\"" + late + "\"}").getOrThrow();
        ItemAbility.get(late);                       // a mod makes it after the rule was read
        assertTrue(tools.ability(late).isPresent());
        assertEquals(late, tools.ability(late).get().name());
        assertTrue(rule.answersOnClient(), "it reads only the stack");
    }

    /**
     * NeoForge makes its own abilities when {@code ItemAbilities} is first used, which on a quiet server is after the first
     * question. Asked of classes loaded afresh, since another test here may have used it already.
     */
    @Test
    void neoForgesOwnAbilitiesAreKnownFromTheFirstQuestion() throws Exception {
        final List<URL> all = new ArrayList<>();
        for (final String p : System.getProperty("java.class.path").split(File.pathSeparator)) all.add(new File(p).toURI().toURL());
        try (URLClassLoader fresh = new URLClassLoader(all.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            final Class<?> rules = fresh.loadClass(ToolRulesImpl.class.getName());
            assertFalse(rules == ToolRulesImpl.class, "loaded afresh");
            final Object asked = rules.getMethod("ability", String.class).invoke(rules.getConstructor().newInstance(), "pickaxe_dig");
            assertTrue(((Optional<?>) asked).isPresent(), "a pickaxe digs, whoever asks first");
        }
    }

    @Test
    void noStackCanDoNothing() {
        assertFalse(tools.can(null, ItemAbility.get("pickaxe_dig")));
    }

    private static String key(final Verdict v) {
        return ((net.minecraft.network.chat.contents.TranslatableContents) v.reason().orElseThrow().getContents()).getKey();
    }
}
