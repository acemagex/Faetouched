package dev.acemagex.heddle.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Both spellings of a data key (0.21.0, issue 40): either is read, both together are refused, a pack's own names are left alone. */
class SpellingTest {

    private static final Set<String> KEYS = Set.of("when", "colour", "light_colour", "behaviour", "defence_multiplier");

    private static JsonObject json(final String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    @Test
    void aWordInsideAKeyHasItsOtherSpellingEachWay() {
        assertEquals(Optional.of("light_color"), Spelling.other("light_colour"));
        assertEquals(Optional.of("light_colour"), Spelling.other("light_color"));
        assertEquals(Optional.of("colorize"), Spelling.other("colourise"));
        assertEquals(Optional.empty(), Spelling.other("colourful"));
        assertEquals(Optional.empty(), Spelling.other("width"));
    }

    @Test
    void theOtherSpellingIsRenamedInItsPlace() {
        final JsonObject american = json("{\"when\":1,\"color\":\"#ff0000\",\"light_color\":2,\"behavior\":\"a:b\",\"defense_multiplier\":3}");
        assertEquals("{\"when\":1,\"colour\":\"#ff0000\",\"light_colour\":2,\"behaviour\":\"a:b\",\"defence_multiplier\":3}",
                Spelling.settle(american, KEYS).getOrThrow().toString());
        assertTrue(american.has("color"), "the file's own object is not changed");
    }

    @Test
    void anObjectWithNothingToRenameIsHandedBack() {
        final JsonObject british = json("{\"colour\":1,\"width\":2}");
        assertSame(british, Spelling.settle(british, KEYS).getOrThrow());
    }

    @Test
    void bothSpellingsOfOneKeyAreRefusedNamingBoth() {
        final String error = Spelling.settle(json("{\"colour\":1,\"color\":1}"), KEYS).error().orElseThrow().message();
        assertTrue(error.contains("\"colour\"") && error.contains("\"color\""), error);
    }

    @Test
    void aKeyTheReaderDoesNotNameIsLeftForItToRefuse() {
        assertEquals("{\"armor\":1}", Spelling.settle(json("{\"armor\":1}"), KEYS).getOrThrow().toString());
        // a reader that names both spellings as two settings of its own keeps them apart
        assertEquals("{\"color\":1}", Spelling.settle(json("{\"color\":1}"), Set.of("colour", "color")).getOrThrow().toString());
    }

    @Test
    void onlyThisObjectIsSettled() {
        assertEquals("{\"colour\":{\"color\":1}}", Spelling.settle(json("{\"color\":{\"color\":1}}"), KEYS).getOrThrow().toString());
    }

    @Test
    void aWordComesBackInTheReadersSpelling() {
        final List<String> modes = List.of("multiply", "colourise");
        assertEquals("colourise", Spelling.word("colorize", modes));
        assertEquals("colourise", Spelling.word("colourise", modes));
        assertEquals("center", Spelling.word("center", modes));
    }
}
