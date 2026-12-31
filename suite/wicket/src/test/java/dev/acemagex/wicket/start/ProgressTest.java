package dev.acemagex.wicket.start;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProgressTest {

    @TempDir
    Path castle;

    @Test
    void aStepFillsUpByTheLastStartsTimeAndWaitsAtItsEnd() throws Exception {
        Files.writeString(castle.resolve("took.txt"), "10 20 50 100");
        final Progress p = new Progress(castle);
        p.begin(1000);
        assertEquals(0, p.at(1000));
        assertEquals(0.05, p.at(1005), 1e-9);
        assertEquals(0.1, p.at(9000), 1e-9, "slower than the last time: it stands still");
        Progress.reach(castle, Progress.Step.MODS);
        p.look(9000);
        assertEquals(Progress.Step.MODS, p.step());
        assertEquals(0.1, p.at(9000), 1e-9);
        assertEquals(0.15, p.at(9005), 1e-9);
        // quicker than the last time, and one step was never seen
        Progress.reach(castle, Progress.Step.ROOM);
        p.look(9006);
        assertEquals(Progress.Step.ROOM, p.step());
        assertEquals(0.5, p.at(9006), 1e-9);
        assertTrue(p.at(99_000) < 1, "it doesn't stand yet");
    }

    @Test
    void theNextStartKnowsWhatThisOneTook() throws Exception {
        final Progress p = new Progress(castle);
        p.begin(0);
        assertEquals(0.5, p.at(22_500), 0.2, "without a last start it goes by a usual one");
        Progress.reach(castle, Progress.Step.MODS);
        p.look(1000);
        p.stands(4000);
        assertEquals(1, p.at(4000));
        assertEquals("1000 4000 4000 4000", Files.readString(castle.resolve("took.txt")));
        final Progress next = new Progress(castle);
        next.begin(0);
        assertEquals(0.125, next.at(500), 1e-9);
        assertEquals(Progress.Step.SERVER, next.step(), "the last server's step doesn't count");
    }

    @Test
    void aSpoiledFileCountsAsNone() throws Exception {
        for (final String s : new String[] {"", "x", "1 2 3", "5 4 3 2", "0 0 0 0", "-1 2 3 4"}) {
            Files.writeString(castle.resolve("took.txt"), s);
            final Progress p = new Progress(castle);
            p.begin(0);
            assertEquals(9_000 / 45_000.0, p.at(9_000), 1e-9, s);
        }
    }
}
