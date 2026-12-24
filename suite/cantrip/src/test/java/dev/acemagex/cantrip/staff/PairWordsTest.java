package dev.acemagex.cantrip.staff;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.cantrip.TestEnv;
import dev.acemagex.cantrip.api.EffectPiece;
import dev.acemagex.cantrip.api.PieceKind;
import dev.acemagex.cantrip.api.PieceReadEnv;
import dev.acemagex.cantrip.api.PieceRun;
import dev.acemagex.cantrip.data.DataReader;
import dev.acemagex.cantrip.data.ReadEnv;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** What a pair's added pieces are called, for a pair no one has written a line for. */
class PairWordsTest {

    private static ResourceLocation id(final String s) {
        return ResourceLocation.parse(s);
    }

    /** The words for a pair that adds these pieces to what the first spell's bolt does on a hit. */
    private static PairWords.Pair adding(final ReadEnv env, final String pieces) {
        final var files = TestEnv.sliceFiles();
        TestEnv.put(files, "status", "cantrip:soaked", "{\"format\":1,\"duration\":100}");
        TestEnv.put(files, "glyph", "cantrip_test:l9", "{\"format\":1,\"paths\":\"cantrip_test:glyph_1\"}");
        TestEnv.put(files, "pair", "cantrip_test:l9_s1", "{\"format\":1,\"spell\":\"cantrip_test:s1\",\"glyph\":\"cantrip_test:l9\",\"add_children\":{\"on_hit\":[" + pieces + "]}}");
        final DataReader.Result r = DataReader.read(files, env);
        assertTrue(r.definitions().refused().isEmpty(), String.join("\n", r.definitions().refused()));
        return PairWords.of(r.definitions()).of(id("cantrip_test:s1"), id("cantrip_test:l9")).orElseThrow();
    }

    @Test
    void aStatusWrittenShortIsCantripsOwn() {
        assertEquals(List.of(id("cantrip:soaked")), adding(TestEnv.env(), "{\"piece\":\"cantrip:status\",\"status\":\"soaked\"}").statuses());
    }

    @Test
    void aPieceThatTakesAStatusOffDoesNotLeaveIt() {
        final PairWords.Pair p = adding(TestEnv.env(), "{\"piece\":\"cantrip:remove_status\",\"status\":\"cantrip_test:burning\"}");
        assertEquals(List.of(), p.statuses());
        assertEquals(List.of(id("cantrip:remove_status")), p.pieces());
    }

    /** Another mod's effect, which reads whatever it is given: its "status" is its own affair. */
    private static final EffectPiece<JsonObject> FOREIGN = new EffectPiece<>() {
        @Override public PieceKind kind() { return PieceKind.EFFECT; }
        @Override public DataResult<JsonObject> read(final JsonObject settings, final PieceReadEnv env) { return DataResult.success(settings); }
        @Override public void run(final JsonObject settings, final PieceRun run) { }
    };

    @Test
    void anotherModsPieceMayMeanSomethingElseByStatus() {
        final ReadEnv e = TestEnv.env();
        final Map<ResourceLocation, EffectPiece<?>> pieces = new HashMap<>(e.pieces());
        pieces.put(id("other:mark"), FOREIGN);
        final PairWords.Pair p = adding(new ReadEnv(e.rules(), pieces, e.itemExists(), e.blockExists(), e.entityExists(), e.mobEffectExists(), e.damageTypeExists(), 1),
                "{\"piece\":\"other:mark\",\"status\":{\"of\":\"the moon\"}}");
        assertEquals(List.of(id("other:mark")), p.pieces());
        assertEquals(List.of(), p.statuses());
    }
}
