package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.core.Checker;
import dev.acemagex.instinct.core.group.Group;
import dev.acemagex.instinct.tool.Load;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The files of the creatures that play the server rows (testing/rows.json): one that is refused leaves its creature without a mind there. */
class TestFilesTest {
    @Test
    void noneIsRefused() throws Exception {
        final Path dir = Path.of(TestFilesTest.class.getResource("/instinct_test/data/instinct_test/instinct").toURI());
        final List<String> faults = new ArrayList<>();
        int trees = 0;
        int groups = 0;
        int guardians = 0;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(dir, "*.json")) {
            for (final Path f : files) {
                final String name = f.getFileName().toString();
                if (name.endsWith(".tree.json")) {
                    trees++;
                    final Checker.Result r = Load.check(f, List.of());
                    r.errors().forEach(e -> faults.add(name + ": " + e));
                } else if (name.endsWith(".group.json")) {
                    groups++;
                    final Group.Result r = Load.group(f);
                    r.errors().forEach(e -> faults.add(name + ": " + e));
                } else if (name.endsWith(".guardian.json")) {
                    guardians++;
                    Load.guardian(f).errors().forEach(e -> faults.add(name + ": " + e));
                }
            }
        }
        assertEquals(List.of(), faults);
        assertTrue(trees > 5 && groups > 0 && guardians > 0, trees + " trees, " + groups + " groups and " + guardians + " guardians");
    }
}
