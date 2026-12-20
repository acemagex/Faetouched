package net.faetouched.fixes.fix.emiaccelerator;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

class RegistryDigestTest {

    private static final byte[] MODS = "create\nemi".getBytes(StandardCharsets.UTF_8);

    private static byte[] digest(List<String> items, List<String> blocks) {
        return RegistryDigest.append(MODS, "items", items, "blocks", blocks);
    }

    @Test
    void keepsTheModListBytesFirst() {
        byte[] out = digest(List.of("a:x"), List.of("a:y"));
        assertArrayEquals(MODS, Arrays.copyOf(out, MODS.length));
    }

    @Test
    void registrationOrderDoesNotMatter() {
        assertArrayEquals(digest(List.of("a:x", "b:y"), List.of("c:z")), digest(List.of("b:y", "a:x"), List.of("c:z")));
    }

    @Test
    void aNewItemChangesTheKey() {
        assertFalse(Arrays.equals(digest(List.of("a:x"), List.of()), digest(List.of("a:x", "kubejs:new"), List.of())));
    }

    /** An id moving from one registry to the other is a change too. */
    @Test
    void sectionsAreKeptApart() {
        assertFalse(Arrays.equals(digest(List.of("a:x"), List.of()), digest(List.of(), List.of("a:x"))));
    }

    @Test
    void readableText() {
        String text = new String(digest(List.of("b:2", "a:1"), List.of("c:3")), StandardCharsets.UTF_8);
        assertEquals("create\nemi\n#faetouched_fixes:items\na:1\nb:2\n\n#faetouched_fixes:blocks\nc:3\n", text);
        assertTrue(text.startsWith("create\nemi"));
    }
}
