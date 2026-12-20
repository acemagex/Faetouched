package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.neoforged.neoforge.common.ModConfigSpec;
import org.junit.jupiter.api.Test;

/**
 * The client setting {@code cue_draw} (0.7.2): shared by default, own as the fallback, and how its word is read into
 * a draw path, with no game (the spec is built, never loaded from a file).
 */
class CueDrawSettingTest {

    private static ModConfigSpec.ValueSpec spec() {
        return ClientConfig.SPEC.getSpec().get("cue_draw");
    }

    @Test
    void theDefaultIsShared() {
        assertEquals("shared", spec().getDefault());
        assertEquals(CueService.DrawPath.SHARED, CueService.DrawPath.of(ClientConfig.CUE_DRAW_DEFAULT));
    }

    @Test
    void beforeTheFileIsReadTheSettingIsShared() {
        assertEquals(CueService.DrawPath.SHARED, ClientConfig.cueDraw());
    }

    @Test
    void theFileAcceptsOnlySharedAndOwn() {
        assertTrue(spec().test("shared"));
        assertTrue(spec().test("own"));
        assertFalse(spec().test("OWN"), "the words are lower case, as the comment gives them");
        assertFalse(spec().test("fabulous"));
        assertFalse(spec().test(""));
        // a missing key: NeoForge asks the validator about null, which must answer, not throw (List.of would)
        assertFalse(spec().test(null));
    }

    @Test
    void aWordTheFileRejectsIsCorrectedToShared() {
        assertEquals("shared", spec().correct("fabulous"));
        assertEquals("shared", spec().correct(null));
    }

    @Test
    void theWordsReadIntoTheirPaths() {
        assertEquals(CueService.DrawPath.OWN, CueService.DrawPath.of("own"));
        assertEquals(CueService.DrawPath.SHARED, CueService.DrawPath.of("shared"));
        // anything else (a hand-edited file NeoForge has not corrected yet) falls to the default
        assertEquals(CueService.DrawPath.SHARED, CueService.DrawPath.of("OWN"));
        assertEquals(CueService.DrawPath.SHARED, CueService.DrawPath.of(null));
    }

    @Test
    void eachPathsWordIsTheOneTheFileUses() {
        assertEquals("shared", CueService.DrawPath.SHARED.word);
        assertEquals("own", CueService.DrawPath.OWN.word);
    }
}
