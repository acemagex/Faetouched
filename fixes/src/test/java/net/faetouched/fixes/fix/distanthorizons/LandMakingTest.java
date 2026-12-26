package net.faetouched.fixes.fix.distanthorizons;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LandMakingTest {

    @TempDir
    Path folder;

    /** The file's own shape: indented tables, comments that name the setting, and its neighbours. */
    private boolean off(String line) throws IOException {
        Files.writeString(folder.resolve(LandMaking.FILE), String.join("\n",
                "_version = 6",
                "[common]",
                "\t[common.multiThreading]",
                "\t\tnumberOfThreads = 2",
                "\t[common.worldGenerator]",
                "\t\t# will be performed according to generatorPlan. ",
                "\t\tchunkGeneratorMode = \"FEATURES\"",
                "\t\t" + line,
                ""));
        return LandMaking.isOff(folder);
    }

    @Test
    void onlyAClearDisabledIsOff() throws IOException {
        assertTrue(off("generatorPlan = \"DISABLED\""));
        assertTrue(off("generatorPlan = \"disabled\""));
        assertFalse(off("generatorPlan = \"SURFACE_THEN_CHUNKS\""));
        assertFalse(off("generatorPlan = \"CHUNKS_ONLY\""));
        assertFalse(off("# generatorPlan = \"DISABLED\""));
        assertFalse(off("generatorPlan = false"));
    }

    @Test
    void theSameWordElsewhereDoesNotCount() throws IOException {
        assertFalse(off("generationPlan = \"DISABLED\""));
        assertFalse(off("generatorPlan = \"CHUNKS_ONLY\"\n[other]\ngeneratorPlan = \"DISABLED\""));
    }

    @Test
    void withoutAReadableFileItIsOn() throws IOException {
        assertFalse(LandMaking.isOff(folder));
        assertFalse(off("generatorPlan = \"DISABLED"));
    }
}
