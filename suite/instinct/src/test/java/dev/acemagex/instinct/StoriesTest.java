package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.core.json.Json;
import dev.acemagex.instinct.tool.Load;
import dev.acemagex.instinct.tool.Main;
import dev.acemagex.instinct.tool.Stories;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

/** The stories, each played again from its log alone, with their controls, and asking a log why. */
class StoriesTest {
    @TempDir
    Path tmp;

    /** A log of one life only: a load begins another, and no world line records it. */
    static boolean loads(final Json.Obj story) {
        return Json.write(story).contains("save_and_load");
    }

    @TestFactory
    List<DynamicTest> everyStoryAsToldAndAgainFromItsLog() {
        final List<DynamicTest> out = new ArrayList<>();
        for (final Path file : Creatures.allStories()) {
            final String n = file.getFileName().toString().replaceFirst("\\.json$", "");
            out.add(DynamicTest.dynamicTest(n, () -> {
                final Path log = tmp.resolve(n + ".log");
                final Stories.Played r = Stories.play(file, log, List.of());
                assertEquals(List.of(), r.wrong());
                if (loads(r.story())) return;
                final Stories.Again back = Stories.again(log, Integer.MAX_VALUE, List.of());
                assertTrue(back.told().size() > 2);
                assertEquals(back.told(), back.got());
            }));
        }
        return out;
    }

    Path logOf(final String n) {
        final Path log = tmp.resolve(n + ".log");
        Stories.play(Creatures.file("stories/" + n + ".json"), log, List.of());
        return log;
    }

    @Test
    void controlALogWithOneFactChangedDoesNotComeOutTheSame() throws Exception {
        final String text = Load.text(logOf("hunt-gore-throw"));
        assertEquals(2, text.split("gap=4\\.6", -1).length);
        final Path other = tmp.resolve("other.log");
        Files.writeString(other, text.replace("gap=4.6", "gap=6.6"));
        final Stories.Again back = Stories.again(other, Integer.MAX_VALUE, List.of());
        assertNotEquals(back.told(), back.got());
    }

    @Test
    void controlAStoryThatExpectsTheWrongThingFails() throws Exception {
        final Json.Obj s = (Json.Obj) Json.parse(Creatures.text("stories/on-a-pillar.json"));
        ((Json.Obj) ((List<?>) s.get("steps")).get(1)).put("expect", "calm.stand");
        s.put("tree", Creatures.file("leshy.tree.json").toString().replace('\\', '/'));
        final Path f = tmp.resolve("s.json");
        Files.writeString(f, Json.write(s));
        // the copy lies outside the creatures' folder, so their declarations are named
        final Stories.Played r = Stories.play(f, null, List.of(Creatures.file("test.declares.json")));
        assertTrue(String.join(",", r.wrong()).contains("expected calm.stand, and it is in hunt.baffled"), r.wrong().toString());
    }

    @Test
    void aQuestionAskedOfALogAfterwards() {
        final Path log = logOf("hunt-gore-throw");
        assertTrue(Stories.why(log, "gore", 35, List.of()).contains("hunt.sprint.go[1] was shut: not gap (25) <= gore_range (5)"));
        assertTrue(Stories.why(log, "gore", 40, List.of()).contains("hunt.sprint.go[1] was taken"));
        assertTrue(Stories.why(log, "gore", 5, List.of()).contains("no door there leads to gore"));
    }

    @Test
    void aPlayerNamedNoneStaysANameInAReplay() throws Exception {
        final Json.Obj s = (Json.Obj) Json.parse(Creatures.text("stories/hunt-gore-throw.json"));
        for (final Object step : (List<?>) s.get("steps")) {
            final Json.Obj st = (Json.Obj) step;
            if (st.get("facts") instanceof Json.Obj f && "player".equals(f.get("prey"))) f.put("prey", "none");
            if (st.get("facts") instanceof Json.Obj f && "player".equals(f.get("held"))) f.put("held", "12345");
        }
        final Path f = Creatures.dir().resolve("stories").resolve("named-none.tmp.json");
        try {
            Files.writeString(f, Json.write(s));
            final Path log = tmp.resolve("named.log");
            final Stories.Played r = Stories.play(f, log, List.of());
            assertEquals(List.of(), r.wrong());
            final Stories.Again back = Stories.again(log, Integer.MAX_VALUE, List.of());
            assertEquals(back.told(), back.got());
        } finally {
            Files.deleteIfExists(f);
        }
    }

    @Test
    void theCommandLinePlaysEveryStoryInAFolder() {
        final ByteArrayOutputStream buf = new ByteArrayOutputStream();
        final int code = Main.run(new String[] {"stories", Creatures.dir().resolve("stories").toString()}, new PrintStream(buf, true, StandardCharsets.UTF_8));
        final String said = buf.toString(StandardCharsets.UTF_8);
        assertEquals(0, code, said);
        assertTrue(said.contains("25 of 25 as told"), said);
    }

    @Test
    void theCommandLineReplaysAndSaysWhatDiffers() throws Exception {
        final Path log = logOf("gored-far");
        final ByteArrayOutputStream buf = new ByteArrayOutputStream();
        assertEquals(0, Main.run(new String[] {"replay", log.toString()}, new PrintStream(buf, true, StandardCharsets.UTF_8)));
        assertTrue(buf.toString(StandardCharsets.UTF_8).startsWith("the same "), buf.toString(StandardCharsets.UTF_8));
        Files.writeString(log, Load.text(log).replace("gap=15", "gap=4"));
        final ByteArrayOutputStream two = new ByteArrayOutputStream();
        assertEquals(1, Main.run(new String[] {"replay", log.toString()}, new PrintStream(two, true, StandardCharsets.UTF_8)));
        assertTrue(two.toString(StandardCharsets.UTF_8).startsWith("DIFFERENT:"), two.toString(StandardCharsets.UTF_8));
    }
}
