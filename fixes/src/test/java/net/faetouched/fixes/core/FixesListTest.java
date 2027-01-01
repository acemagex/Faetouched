package net.faetouched.fixes.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

/** The list in {@link Fixes} matches the source tree: unique ids, every mixin class present, every fix in the table of docs/status.md. */
class FixesListTest {

    private static final Path MIXIN_SRC = Path.of("src/main/java/net/faetouched/fixes/mixin");

    @Test
    void idsAreUnique() {
        Set<String> ids = new HashSet<>();
        for (Fix fix : Fixes.ALL) {
            assertTrue(ids.add(fix.id()), "duplicate fix id " + fix.id());
        }
    }

    /** Two fixes may share a row. */
    @Test
    void everyFixHasARowInTheStatusTable() throws IOException {
        Set<String> named = new HashSet<>();
        for (String line : Files.readAllLines(Path.of("docs/status.md"))) {
            if (!line.startsWith("| `")) continue;
            for (String id : line.split("\\|")[1].split(",")) named.add(id.strip().replace("`", ""));
        }
        for (Fix fix : Fixes.ALL) assertTrue(named.contains(fix.id()), fix.id() + " has no row in fixes/docs/status.md");
    }

    @Test
    void everyMixinExistsAndSitsInAPackageNamedForItsTarget() {
        for (Fix fix : Fixes.ALL) {
            assertTrue(!fix.mixins().isEmpty() || Fixes.WITHOUT_MIXINS.contains(fix),
                    fix.id() + " lists no mixins and is not in Fixes.WITHOUT_MIXINS");
            for (String mixin : fix.mixins()) {
                Path file = MIXIN_SRC.resolve(mixin.replace('.', '/') + ".java");
                assertTrue(Files.isRegularFile(file), fix.id() + ": no source for mixin " + mixin + " at " + file);
                assertEquals(2, mixin.split("\\.").length, mixin + " should be <target-mod package>.<Class>");
            }
        }
    }
}
