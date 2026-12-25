package net.faetouched.fixes.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FixesConfigTest {

    private static final List<Fix> FIXES = List.of(new Fix("a_fix", Fix.Side.BOTH, Map.of(), List.of(), ""));

    @Test
    void missingFileMeansEverythingOnAndNothingWritten(@TempDir Path dir) throws IOException {
        FixesConfig c = FixesConfig.load(dir, FIXES);
        assertTrue(c.isEnabled("a_fix"));
        assertTrue(c.warnings().isEmpty());
        try (var files = Files.list(dir)) {
            assertEquals(0, files.count(), "the config must never be written");
        }
    }

    @Test
    void falseTurnsAFixOff(@TempDir Path dir) throws IOException {
        Files.writeString(dir.resolve(FixesConfig.FILE_NAME), "# comment\na_fix = FALSE\n");
        assertFalse(FixesConfig.load(dir, FIXES).isEnabled("a_fix"));
    }

    /** Windows PowerShell 5.1 starts a UTF-8 file with a byte-order mark: the first line must still count. */
    @Test
    void aFileThatStartsWithAByteOrderMarkTurnsItsFirstFixOff(@TempDir Path dir) throws IOException {
        Files.writeString(dir.resolve(FixesConfig.FILE_NAME), (char) 0xFEFF + "a_fix=false\n");
        FixesConfig c = FixesConfig.load(dir, FIXES);
        assertFalse(c.isEnabled("a_fix"), c.warnings().toString());
        assertTrue(c.warnings().isEmpty(), c.warnings().toString());
    }

    @Test
    void aSystemPropertyOverridesTheFileEitherWay() {
        FixesConfig fileOff = FixesConfig.parse("a_fix=false\n", FIXES);
        assertEquals("turned off in config/" + FixesConfig.FILE_NAME, fileOff.offReason("a_fix"));

        FixesConfig forcedOn = fileOff.withSystemProperties(Map.of("faetouched.fixes.a_fix", "true")::get, FIXES);
        assertTrue(forcedOn.isEnabled("a_fix"));

        FixesConfig forcedOff = FixesConfig.defaults().withSystemProperties(Map.of("faetouched.fixes.a_fix", "FALSE")::get, FIXES);
        assertFalse(forcedOff.isEnabled("a_fix"));
        assertEquals("turned off by -Dfaetouched.fixes.a_fix=false", forcedOff.offReason("a_fix"));

        FixesConfig untouched = fileOff.withSystemProperties(Map.<String, String>of()::get, FIXES);
        assertFalse(untouched.isEnabled("a_fix"));
        assertTrue(untouched.warnings().isEmpty());
    }

    @Test
    void aBadSystemPropertyValueWarnsAndChangesNothing() {
        FixesConfig c = FixesConfig.defaults().withSystemProperties(Map.of("faetouched.fixes.a_fix", "maybe")::get, FIXES);
        assertTrue(c.isEnabled("a_fix"));
        assertEquals(1, c.warnings().size(), c.warnings().toString());
    }

    @Test
    void unknownKeysAndBadValuesWarnAndKeepTheFixOn() {
        FixesConfig c = FixesConfig.parse("a_fix=maybe\nnot_a_fix=false\n", FIXES);
        assertTrue(c.isEnabled("a_fix"));
        assertEquals(2, c.warnings().size(), c.warnings().toString());
    }
}
