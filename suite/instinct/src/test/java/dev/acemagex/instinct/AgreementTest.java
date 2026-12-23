package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.core.json.Json;
import dev.acemagex.instinct.tool.Load;
import dev.acemagex.instinct.tool.Stories;
import dev.acemagex.instinct.tool.Wild;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

/**
 * The Java mind agrees with the trial's (docs/engine.md): every story's log, line for line, is the one
 * prototypes/state-tree/tree.js wrote, and the random run finds what the trial's found, draw for draw. The trial's are
 * kept in creatures/trial/ by tools/instinct-compare.js. A difference is a fault, or a decision written in docs/engine.md.
 */
class AgreementTest {
    @TempDir
    Path tmp;

    @TestFactory
    List<DynamicTest> everyStoryLogsAsTheTrialDid() {
        final List<DynamicTest> out = new ArrayList<>();
        for (final String n : Creatures.stories()) {
            out.add(DynamicTest.dynamicTest(n, () -> {
                final Path log = Creatures.dir().resolve("trial-java").resolve(n + ".log");
                final Stories.Played r = Stories.play(Creatures.file("stories/" + n + ".json"), tmp.resolve(n + ".log"), List.of());
                assertEquals(List.of(), r.wrong(), n);
                final List<String> trial = Load.text(Creatures.file("trial/" + n + ".log")).lines().toList();
                final List<String> mine = Load.text(tmp.resolve(n + ".log")).lines().toList();
                // the head names the tree from where each log lies; the rest must be the same, line for line
                for (int i = 1; i < Math.max(trial.size(), mine.size()); i++) {
                    final String a = i < trial.size() ? trial.get(i) : "(nothing)";
                    final String b = i < mine.size() ? mine.get(i) : "(nothing)";
                    assertEquals(a, b, n + ", line " + (i + 1) + " (trial, then Java)");
                }
                assertTrue(log != null);
            }));
        }
        return out;
    }

    @TestFactory
    List<DynamicTest> theRandomRunFindsWhatTheTrialFound() {
        final List<DynamicTest> out = new ArrayList<>();
        for (final String c : List.of("leshy", "wisp")) {
            out.add(DynamicTest.dynamicTest(c, () -> {
                final Json.Obj trial = (Json.Obj) Json.parse(Creatures.text("trial/" + c + ".wild.json"));
                final int runs = (int) (double) (Double) trial.get("runs");
                final int ticks = (int) (double) (Double) trial.get("ticks");
                final Wild.Found w = Wild.run(Creatures.tree(c + ".tree.json"), runs, ticks);
                assertEquals(((Double) trial.get("changes")).longValue(), w.changes(), c + ": changes");
                assertEquals(((Double) trial.get("flickers")).intValue(), w.flickers(), c + ": flickers");
                assertEquals(trial.get("unseen"), w.unseen(), c + ": unseen");
                assertEquals(trial.get("untaken"), w.untaken(), c + ": untaken");
                assertEquals(((Map<?, ?>) trial.get("trouble")).size(), w.trouble().size(), c + ": trouble " + w.trouble());
            }));
        }
        return out;
    }

    @Test
    void theTrialsFilesAreHere() {
        assertEquals(25, Creatures.stories().size());
        for (final String n : Creatures.stories()) assertTrue(Files.isRegularFile(Creatures.file("trial/" + n + ".log")), n);
    }
}
