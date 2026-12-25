package dev.acemagex.cantrip.staff;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import dev.acemagex.cantrip.TestEnv;
import dev.acemagex.cantrip.staff.MakeSettings.Op;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** What the two conditions that ask before the work may be written with. */
class AskSettingsTest {

    private static JsonObject json(final String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    private static DataResult<AskSettings> takes(final String text) {
        return AskSettings.takes(json(text), TestEnv.RULES);
    }

    private static DataResult<AskSettings> knows(final String text) {
        return AskSettings.knows(json(text), TestEnv.RULES);
    }

    private static String refused(final DataResult<AskSettings> read) {
        return read.error().orElseThrow(() -> new AssertionError("it is read")).message();
    }

    private static final ResourceLocation A = ResourceLocation.fromNamespaceAndPath("x", "a");

    @Test
    void thePartNamedSaysWhichWorkIsMeant() {
        for (final Op op : List.of(Op.MAKE_STAFF, Op.CARVE_GLYPH, Op.ENCHANT_STAFF)) {
            final AskSettings s = takes("{\"type\":\"cantrip:staff_takes\",\"" + op.part + "\":\"x:a\"}").getOrThrow();
            assertEquals(Optional.of(op), s.work());
            assertEquals(A, s.part());
            assertTrue(s.face().isEmpty());
        }
        for (final String none : List.of("{}", "{\"spell\":\"x:a\"}", "{\"frame\":\"x:a\",\"glyph\":\"x:a\"}", "{\"glyph\":\"x:a\",\"enchantment\":\"x:a\"}")) {
            assertTrue(refused(takes(none)).contains("one of \"frame\", \"glyph\" and \"enchantment\""), none);
        }
    }

    @Test
    void onlyAGlyphHasAFace() {
        assertTrue(takes("{\"glyph\":\"x:a\",\"face\":4}").getOrThrow().face().isPresent());
        assertTrue(refused(takes("{\"glyph\":\"x:a\",\"face\":5}")).startsWith("cantrip:staff_takes: \"face\""));
        assertTrue(refused(takes("{\"frame\":\"x:a\",\"face\":1}")).contains("\"face\" is none of its settings"));
        assertTrue(refused(takes("{\"enchantment\":\"x:a\",\"face\":1}")).contains("\"face\" is none of its settings"));
    }

    /** What only doing the work has is no setting of a question about it. */
    @Test
    void theWorksOtherKeysAreRefused() {
        for (final String more : List.of("\"from\":\"staff\"", "\"known\":true", "\"count\":2")) {
            assertTrue(refused(takes("{\"glyph\":\"x:a\"," + more + "}")).contains("is none of its settings"), more);
        }
        for (final String more : List.of("\"wood\":\"x:w\"", "\"log\":\"log\"")) {
            assertTrue(refused(takes("{\"frame\":\"x:a\"," + more + "}")).contains("is none of its settings"), more);
        }
        assertTrue(refused(knows("{\"spell\":\"x:a\",\"known\":true}")).contains("\"known\" is none of its settings"));
    }

    @Test
    void aPartIsAnIdAndTheConditionIsNamed() {
        assertTrue(refused(takes("{\"glyph\":\"a\"}")).startsWith("cantrip:staff_takes: \"glyph\" is required"));
        final AskSettings s = knows("{\"type\":\"cantrip:knows_spell\",\"spell\":\"x:a\"}").getOrThrow();
        assertEquals(A, s.part());
        assertTrue(s.work().isEmpty());
        assertTrue(refused(knows("{}")).startsWith("cantrip:knows_spell: \"spell\" is required"));
    }
}
