package dev.acemagex.qualia.mixin;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** The hard switch's text read of {@code mixins = false} (suite/qualia/docs/look-overlays-and-items.md). */
class MixinSwitchTest {

    private static boolean on(final String... lines) {
        return MixinSwitch.read(Optional.of(List.of(lines))).enabled();
    }

    @Test
    void noFileLeavesThemOn() {
        assertTrue(MixinSwitch.read(Optional.empty()).enabled());
    }

    @Test
    void noFileInAFolderLeavesThemOn() throws Exception {
        final Path dir = Files.createTempDirectory("qualia-switch");
        assertTrue(MixinSwitch.read(dir).enabled());
    }

    @Test
    void noKeyLeavesThemOn() {
        assertTrue(on("look = true", "tint = \"model\""));
    }

    @Test
    void falseTurnsThemOff() {
        assertFalse(on("look = true", "mixins = false"));
    }

    @Test
    void oddSpacingStillReads() {
        assertFalse(on("mixins=false"));
        assertFalse(on("  mixins   =   false  "));
        assertFalse(on("\tmixins\t=\tfalse"));
    }

    @Test
    void aTrailingCommentIsAllowed() {
        assertFalse(on("mixins = false # crash in 0.6.0"));
    }

    @Test
    void trueLeavesThemOn() {
        assertTrue(on("mixins = true"));
    }

    @Test
    void aCommentedOutLineLeavesThemOn() {
        assertTrue(on("# mixins = false"));
        assertTrue(on("#mixins = false"));
    }

    @Test
    void aKeyInsideASectionIsNotTheSwitch() {
        assertTrue(on("[other]", "mixins = false"));
    }

    @Test
    void anUnreadableValueLeavesThemOn() {
        assertTrue(on("mixins = no"));
        assertTrue(on("mixins = \"false\""));
    }

    @Test
    void aFileInAFolderIsRead() throws Exception {
        final Path dir = Files.createTempDirectory("qualia-switch");
        Files.writeString(dir.resolve(MixinSwitch.FILE), "# Qualia's client settings\nlook = true\nmixins = false\n");
        assertFalse(MixinSwitch.read(dir).enabled());
    }
}
