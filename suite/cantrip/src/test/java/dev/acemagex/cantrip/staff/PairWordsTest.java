package dev.acemagex.cantrip.staff;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import dev.acemagex.cantrip.TestEnv;
import dev.acemagex.cantrip.data.DataReader;
import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.engine.Model;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** What a pair's added pieces are called, for a pair no one has written a line for. */
class PairWordsTest {

    private static ResourceLocation id(final String s) {
        return ResourceLocation.parse(s);
    }

    /** The words for a pair that adds these pieces to what the first spell's bolt does on a hit. */
    private static PairWords.Pair adding(final String pieces) {
        final var files = TestEnv.sliceFiles();
        TestEnv.put(files, "status", "cantrip:soaked", "{\"format\":1,\"duration\":100}");
        TestEnv.put(files, "glyph", "cantrip_test:l9", "{\"format\":1,\"paths\":\"cantrip_test:glyph_1\"}");
        TestEnv.put(files, "pair", "cantrip_test:l9_s1", "{\"format\":1,\"spell\":\"cantrip_test:s1\",\"glyph\":\"cantrip_test:l9\",\"add_children\":{\"on_hit\":[" + pieces + "]}}");
        final DataReader.Result r = DataReader.read(files, TestEnv.env());
        assertTrue(r.definitions().refused().isEmpty(), String.join("\n", r.definitions().refused()));
        return PairWords.of(r.definitions()).of(id("cantrip_test:s1"), id("cantrip_test:l9")).orElseThrow();
    }

    @Test
    void aStatusWrittenShortIsCantripsOwn() {
        assertEquals(List.of(id("cantrip:soaked")), adding("{\"piece\":\"cantrip:status\",\"status\":\"soaked\"}").statuses());
    }

    @Test
    void aPieceThatTakesAStatusOffDoesNotLeaveIt() {
        final PairWords.Pair p = adding("{\"piece\":\"cantrip:remove_status\",\"status\":\"cantrip_test:burning\"}");
        assertEquals(List.of(), p.statuses());
        assertEquals(List.of(id("cantrip:remove_status")), p.pieces());
    }

    /** A setting is shown as its file writes it. One that names a spell or a status would show the player its ID, so no pair may change one. */
    @Test
    void noSettingAPairMayChangeNamesAThing() {
        TestEnv.PIECES.forEach((id, piece) -> {
            final Set<String> named = new TreeSet<>(piece.openSettings());
            named.retainAll(Set.of("spell", "tag", "status", "element", "entity"));
            assertEquals(Set.of(), named, id + ": give PairWords.Setting a name for these first");
        });
    }

    /** Another mod's piece reads whatever it is given: its "status" is its own affair. */
    @Test
    void anotherModsPieceMayMeanSomethingElseByStatus() {
        final JsonObject settings = TestEnv.json("{\"status\":{\"of\":\"the moon\"}}");
        final PairWords.Pair p = PairWords.Pair.of(new Defs.Pair(id("t:p"), id("t:s"), id("t:g"), Map.of(), Map.of(),
                Map.of("cast|on_hit", List.of(new Model.PieceCall(id("other:mark"), settings, settings, Map.of(), "cast/on_hit/0"))), List.of(), List.of(), List.of()));
        assertEquals(List.of(id("other:mark")), p.pieces());
        assertEquals(List.of(), p.statuses());
    }
}
