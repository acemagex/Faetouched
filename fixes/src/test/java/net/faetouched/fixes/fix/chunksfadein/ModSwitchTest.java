package net.faetouched.fixes.fix.chunksfadein;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModSwitchTest {

    @TempDir
    Path config;

    private boolean isOffWith(String text) throws IOException {
        Files.writeString(config.resolve("chunksfadein.properties"), text);
        return ModSwitch.isOff(config);
    }

    @Test
    void readsTheSwitchAsTheModWritesIt() throws IOException {
        assertTrue(isOffWith("# Default: true\nmod-enabled = false\nfade-time = 1.0\n"));
        assertFalse(isOffWith("mod-enabled = true\n"));
    }

    @Test
    void leavesTheModAloneWithoutAClearNo() throws IOException {
        assertFalse(ModSwitch.isOff(config));
        assertFalse(isOffWith("fade-time = 1.0\n"));
        assertFalse(isOffWith("mod-enabled = \n"));
    }
}
