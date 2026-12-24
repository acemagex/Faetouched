package dev.acemagex.cantrip.staff;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import dev.acemagex.cantrip.TestEnv;
import dev.acemagex.cantrip.staff.MakeSettings.Op;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** What the five outcomes that make magic things may be written with [contract 7.3]. */
class MakeSettingsTest {

    private static MakeSettings read(final Op op, final String json) {
        return MakeSettings.read(op, JsonParser.parseString(json).getAsJsonObject(), TestEnv.RULES).getOrThrow();
    }

    private static String refused(final Op op, final String json) {
        return MakeSettings.read(op, JsonParser.parseString(json).getAsJsonObject(), TestEnv.RULES).error().orElseThrow(() -> new AssertionError(json + " is read")).message();
    }

    /** The settings with their part, and more after it. */
    private static String with(final Op op, final String more) {
        return "{\"" + op.part + "\":\"x:a\"" + more + "}";
    }

    private static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath("x", path);
    }

    @Test
    void eachNeedsItsPart() {
        for (final Op op : Op.values()) {
            assertEquals(id("a"), read(op, with(op, ",\"type\":\"cantrip:" + op.path + "\"")).part());
            assertTrue(refused(op, "{}").startsWith("cantrip:" + op.path + ": \"" + op.part + "\""));
            for (final String bad : List.of("3", "\"a\"", "\"x:A b\"", "[\"x:a\"]", "null")) {
                assertTrue(refused(op, "{\"" + op.part + "\":" + bad + "}").contains("\"" + op.part + "\" is required"), bad);
            }
        }
    }

    @Test
    void eachReadsItsOwnKeysAndNoOther() {
        final List<String> all = List.of("wood", "log", "face", "from", "known");
        final List<String> values = List.of("\"x:w\"", "\"log\"", "1", "\"staff\"", "true");
        for (final Op op : Op.values()) {
            for (int i = 0; i < all.size(); i++) {
                final String json = with(op, ",\"" + all.get(i) + "\":" + values.get(i));
                if (op.more.contains(all.get(i))) read(op, json);
                else assertTrue(refused(op, json).contains("not \"" + all.get(i) + "\""), json);
            }
            assertTrue(refused(op, with(op, ",\"count\":2")).contains("not \"count\""));
        }
        assertEquals(List.of("wood", "log"), Op.MAKE_STAFF.more);
        assertEquals(List.of("face", "from"), Op.CARVE_GLYPH.more);
        assertEquals(List.of("from"), Op.ENCHANT_STAFF.more);
        assertEquals(List.of("from", "known"), Op.CUT_GEM.more);
        assertEquals(List.of(), Op.LEARN_SPELL.more);
    }

    @Test
    void theWoodIsNamedOrReadFromALog() {
        assertEquals(Optional.of(id("w")), read(Op.MAKE_STAFF, with(Op.MAKE_STAFF, ",\"wood\":\"x:w\"")).wood());
        assertEquals(Optional.of("log"), read(Op.MAKE_STAFF, with(Op.MAKE_STAFF, ",\"log\":\"log\"")).log());
        final MakeSettings plain = read(Op.MAKE_STAFF, with(Op.MAKE_STAFF, ""));
        assertTrue(plain.wood().isEmpty() && plain.log().isEmpty());
        assertTrue(refused(Op.MAKE_STAFF, with(Op.MAKE_STAFF, ",\"wood\":\"x:w\",\"log\":\"log\"")).contains("one of them"));
        assertTrue(refused(Op.MAKE_STAFF, with(Op.MAKE_STAFF, ",\"wood\":\"oak\"")).contains("\"wood\" is a wood's ID"));
        assertTrue(refused(Op.MAKE_STAFF, with(Op.MAKE_STAFF, ",\"log\":\"The Log\"")).contains("\"log\" is a subject's name"));
    }

    @Test
    void theWorkedStackIsASubjectsName() {
        for (final Op op : List.of(Op.CARVE_GLYPH, Op.ENCHANT_STAFF, Op.CUT_GEM)) {
            assertEquals(Optional.of("staff"), read(op, with(op, ",\"from\":\"staff\"")).from());
            assertEquals(Optional.empty(), read(op, with(op, "")).from());
            for (final String bad : List.of("1", "\"\"", "\"x:staff\"", "true")) {
                assertTrue(refused(op, with(op, ",\"from\":" + bad)).contains("\"from\" is a subject's name"), bad);
            }
        }
    }

    @Test
    void aFaceIsOneToFourOrAQuantity() {
        for (int i = 1; i <= 4; i++) assertTrue(read(Op.CARVE_GLYPH, with(Op.CARVE_GLYPH, ",\"face\":" + i)).face().isPresent());
        for (final String bad : List.of("0", "5", "-1", "1.5", "1e9", "\"two\"", "true", "null", "[1]")) {
            assertTrue(refused(Op.CARVE_GLYPH, with(Op.CARVE_GLYPH, ",\"face\":" + bad)).contains("\"face\""), bad);
        }
        assertTrue(read(Op.CARVE_GLYPH, with(Op.CARVE_GLYPH, ",\"face\":{\"type\":\"heddle:sum\",\"terms\":[1,1]}")).face().isPresent());
        assertTrue(refused(Op.CARVE_GLYPH, with(Op.CARVE_GLYPH, ",\"face\":{\"type\":\"heddle:sum\"}")).contains("\"face\""));
        assertTrue(read(Op.CARVE_GLYPH, with(Op.CARVE_GLYPH, "")).face().isEmpty());
    }

    @Test
    void aReaderCountsFacesFromOne() {
        for (int i = 1; i <= 4; i++) assertEquals(OptionalInt.of(i - 1), MakeSettings.slot(i));
        assertEquals(OptionalInt.of(2), MakeSettings.slot(3 - 1e-9));
        for (final double bad : new double[] {0, 5, 0.6, 4.4, -1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            assertEquals(OptionalInt.empty(), MakeSettings.slot(bad), "face " + bad);
        }
    }

    @Test
    void theFirstFaceWithNoGlyphIsFree() {
        final Optional<ResourceLocation> g = Optional.of(id("l"));
        final Optional<ResourceLocation> no = Optional.empty();
        assertEquals(OptionalInt.of(0), MakeSettings.free(List.of(no, no, no, no)));
        assertEquals(OptionalInt.of(1), MakeSettings.free(List.of(g, no, g, no)));
        assertEquals(OptionalInt.of(3), MakeSettings.free(List.of(g, g, g, no)));
        assertEquals(OptionalInt.empty(), MakeSettings.free(List.of(g, g, g, g)));
    }

    /** A pack must say so to have a cut made by one who does not know it. */
    @Test
    void aCutMustBeKnownUnlessTheFileSaysOtherwise() {
        assertTrue(read(Op.CUT_GEM, with(Op.CUT_GEM, "")).known());
        assertTrue(read(Op.CUT_GEM, with(Op.CUT_GEM, ",\"known\":true")).known());
        assertFalse(read(Op.CUT_GEM, with(Op.CUT_GEM, ",\"known\":false")).known());
        for (final String bad : List.of("\"false\"", "0", "null", "{}")) {
            assertTrue(refused(Op.CUT_GEM, with(Op.CUT_GEM, ",\"known\":" + bad)).contains("\"known\" is true or false"), bad);
        }
    }
}
