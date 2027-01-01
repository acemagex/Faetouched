package net.faetouched.fixes.fix.patchouli;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

/** The title file: where it must lie, and what Patchouli needs in it. */
class GuideBookTest {

    /** {@code GuideBook.TITLE_FILE}: a constant, so the class with Patchouli's types isn't loaded here. */
    private static final String TITLE_FILE = GuideBook.TITLE_FILE;

    @Test
    void theTitleLetsThePagesComeFromResourcePacksAndItsWordsFromThePack() throws Exception {
        try (var in = getClass().getResourceAsStream(TITLE_FILE)) {
            assertNotNull(in, "no title file in the jar");
            final JsonObject title = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            assertTrue(title.get("use_resource_pack").getAsBoolean(), "Patchouli refuses a mod's book without it");
            assertTrue(title.get("i18n").getAsBoolean());
            for (String key : new String[] {"name", "subtitle", "landing_text"}) {
                assertTrue(title.get(key).getAsString().startsWith("book.faetouched.guide."), key);
            }
            assertFalse(title.has("extend"), "Patchouli refuses it");
        }
    }

    @Test
    void patchouliDoesNotFindItByItself() {
        assertNull(getClass().getResource("/data/faetouched_fixes/patchouli_books"), "the switch would not hold such a book back");
    }
}
