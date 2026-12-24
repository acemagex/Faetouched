package dev.acemagex.anneal.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The rules know nothing of the game, a screen or a clock: a station of another kind could be built on them unchanged. */
class PureTest {

    @Test
    void theRulesImportOnlyJava() throws IOException {
        final Path rules = Path.of(System.getProperty("anneal.sources"), "dev/acemagex/anneal/rules");
        try (Stream<Path> files = Files.list(rules)) {
            final List<Path> all = files.toList();
            assertFalse(all.isEmpty());
            for (final Path f : all) {
                final String text = Files.readString(f);
                assertEquals(List.of(), text.lines().filter(l -> l.startsWith("import ") && !l.startsWith("import java.util.")).toList(), f.toString());
                assertFalse(text.contains("System.") || text.contains("Random"), f + " reads a clock or draws a number");
            }
        }
    }
}
