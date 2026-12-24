package dev.acemagex.handandhearth.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The rules know nothing of the game, a gas, a clock of their own or a decimal number, which would round. */
class PureTest {

    @Test
    void theRulesImportOnlyJava() throws IOException {
        final Path rules = Path.of(System.getProperty("handandhearth.sources"), "dev/acemagex/handandhearth/rules");
        try (Stream<Path> files = Files.list(rules)) {
            final List<Path> all = files.toList();
            assertFalse(all.isEmpty());
            for (final Path f : all) {
                final String text = Files.readString(f);
                assertEquals(List.of(), text.lines().filter(l -> l.startsWith("import ") && !l.startsWith("import java.util.")).toList(), f.toString());
                assertFalse(text.contains("System.") || text.contains("Random"), f + " reads a clock or draws a number");
                assertFalse(text.toLowerCase(java.util.Locale.ROOT).matches("(?s).*\\bgas(es)?\\b.*"), f + " names a gas");
                // only Amount turns a file's number into a count
                if (!f.endsWith("Amount.java")) assertFalse(text.contains("double ") || text.contains("float "), f + " counts in decimals");
            }
        }
    }
}
