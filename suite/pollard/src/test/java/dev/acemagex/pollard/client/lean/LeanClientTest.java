package dev.acemagex.pollard.client.lean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.InMemoryCommentedFormat;
import com.electronwill.nightconfig.toml.TomlFormat;
import com.electronwill.nightconfig.toml.TomlWriter;
import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.junit.jupiter.api.Test;

/**
 * The first start with no {@code config/pollard-client.toml} yet.
 * Every settings file of the suite has such a test: suite/AGENTS.md says why.
 */
class LeanClientTest {

    private static final ModConfigSpec SPEC = spec();

    private static ModConfigSpec spec() {
        try {
            final Field f = LeanClient.class.getDeclaredField("SPEC");
            f.setAccessible(true);
            return (ModConfigSpec) f.get(null);
        } catch (final ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void aFirstStartWritesAFileThatReadsBackCorrect() throws Exception {
        // as FML's ConfigTracker does it: an empty config is corrected, which asks every setting's check about null
        final CommentedConfig made = CommentedConfig.of(LinkedHashMap::new, InMemoryCommentedFormat.defaultInstance());
        SPEC.correct(made);
        final String text = new TomlWriter().writeToString(made);
        final CommentedConfig read = TomlFormat.instance().createParser().parse(text);
        assertTrue(SPEC.isCorrect(read), "a default that its own check refuses:\n" + text);
        assertEquals(true, read.get("leaning_trees"));
    }
}
