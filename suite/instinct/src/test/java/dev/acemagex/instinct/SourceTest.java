package dev.acemagex.instinct;

import static dev.acemagex.instinct.MindTest.NONE;
import static dev.acemagex.instinct.MindTest.f;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.core.Mind;
import dev.acemagex.instinct.core.Tree;
import dev.acemagex.instinct.tool.Stories;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** What a game does and a story does not: facts read as they are asked for, ticks left out, and a log begun mid-life. */
class SourceTest {
    /** a waits for "yes", and only then asks for n. */
    static final String LAZY = "'memory': {'m': {'is': 'number', 'says': 'm'}}, 'states': {'a': {'says': 'a', 'stays': true, 'go': [{'to': 'b', 'when': 'yes and n > 2'}]},"
            + "'b': {'says': 'b', 'stays': true, 'rest': 50, 'set': {'m': 'm + n'}, 'go': [{'to': 'a', 'when': 'time_here >= 20'}]}}";

    static final class World implements Mind.Source {
        final Map<String, Object> is = new HashMap<>(Map.of("n", 3.004, "yes", false));
        final List<String> reads = new ArrayList<>();

        @Override
        public Object read(final String fact) {
            reads.add(fact);
            return is.get(fact);
        }
    }

    @Test
    void aFactIsReadOnlyWhenADoorAsksAndOnceATick() {
        final World w = new World();
        final Mind e = new Mind(Creatures.small(LAZY), 1, null, null);
        e.readFrom(w);
        e.tick(f(), NONE);
        assertEquals(List.of(), w.reads); // its first tick asks nothing
        e.tick(f(), NONE);
        assertEquals(List.of("yes"), w.reads);
        assertEquals(Map.of("yes", false), e.read());
        w.reads.clear();
        w.is.put("yes", true);
        e.tick(f(), NONE);
        assertEquals("b", e.at());
        assertEquals(List.of("yes", "n"), w.reads); // the door, its words for the log and "set" ask, and it is read once
        assertEquals(3.0, e.get("m")); // rounded as a given one is
        assertEquals(Map.of("yes", true, "n", 3.0), e.read());
    }

    @Test
    void askSaysWhichFactsWereNeverRead(@TempDir final Path tmp) throws Exception {
        Files.writeString(tmp.resolve("x.tree.json"), "{\"format\": 1, \"start\": \"a\", \"facts\": {" + Creatures.FACTS.replace('\'', '"') + "}, " + LAZY.replace('\'', '"') + "}");
        final Tree tree = Creatures.small(LAZY);
        final Mind.Saved from = new Mind(tree, 1, null, null).save();
        final Stories.Recorder rec = new Stories.Recorder(tree, "x.tree.json", from);
        final Mind e = Mind.load(tree, from, null, rec.lines::add);
        final World w = new World();
        e.readFrom(w);
        for (int i = 0; i < 6; i++) {
            if (i == 3) w.is.put("yes", true);
            if (i == 3) w.is.put("n", 1.0);
            e.tick(f(), NONE);
            rec.tick(e.t(), e.read(), Map.of());
        }
        rec.lines.add("t=6 end");
        Files.write(tmp.resolve("log.txt"), rec.lines);
        assertTrue(Stories.why(tmp.resolve("log.txt"), "b", 3, List.of()).contains("not in the log by then, so shown as with nobody about: n"));
        assertFalse(Stories.why(tmp.resolve("log.txt"), "b", 5, List.of()).contains("not in the log"));
    }

    @Test
    void ticksLeftOutStillCount() {
        final World w = new World();
        final Mind e = new Mind(Creatures.small(LAZY), 1, null, null);
        e.readFrom(w);
        w.is.put("yes", true);
        e.tick(f(), NONE);
        e.tick(f(), NONE);
        assertEquals("b", e.at());
        e.tick(10, f(), NONE);
        assertEquals("b", e.at());
        e.tick(10, f(), NONE);
        assertEquals("a", e.at());
        assertEquals(22, e.t());
        assertEquals(50, e.save().rests().get("b"));
    }

    @Test
    void aReloadReadsAnew() {
        final World w = new World();
        final Mind e = new Mind(Creatures.small(LAZY), 1, null, null);
        e.readFrom(w);
        e.tick(f(), NONE);
        e.tick(f(), NONE);
        w.reads.clear();
        e.reload(Creatures.small(LAZY.replace("'stays': true, 'go': [{'to': 'b'", "'stays': true, 'set': {'m': 'n'}, 'go': [{'to': 'b'")), "the files were loaded again");
        assertEquals(List.of("n"), w.reads);
        assertEquals(3.0, e.get("m"));
    }

    @Test
    void aLogBegunInTheMiddleOfALifePlaysAgain(@TempDir final Path tmp) throws Exception {
        final String text = "{\"format\": 1, \"start\": \"a\", \"facts\": {" + Creatures.FACTS.replace('\'', '"') + "}, " + LAZY.replace('\'', '"') + "}";
        Files.writeString(tmp.resolve("x.tree.json"), text);
        final Tree tree = Creatures.small(LAZY);
        final World w = new World();
        final Mind before = new Mind(tree, 77, null, null);
        before.readFrom(w);
        w.is.put("yes", true);
        for (int i = 0; i < 30; i++) before.tick(f(), NONE);
        before.draw();
        final Mind.Saved from = before.save();
        assertEquals("a", from.at());
        assertNotEquals(Map.of(), from.rests());

        final Stories.Recorder rec = new Stories.Recorder(tree, "x.tree.json", from);
        final Mind e = Mind.load(tree, from, null, rec.lines::add);
        e.readFrom(w);
        for (int i = 0; i < 90; i++) {
            w.is.put("n", 3 + i % 7 * 0.5);
            final List<String> said = new ArrayList<>(rec.lines);
            e.tick(f(), NONE);
            // facts are known once they were asked for: they go before what the tick said
            final List<String> now = new ArrayList<>(rec.lines.subList(said.size(), rec.lines.size()));
            rec.lines.subList(said.size(), rec.lines.size()).clear();
            rec.tick(e.t(), e.read(), Map.of());
            rec.lines.addAll(now);
        }
        rec.lines.add("t=90 end");
        Files.write(tmp.resolve("log.txt"), rec.lines);
        final Stories.Again a = Stories.again(tmp.resolve("log.txt"), Integer.MAX_VALUE, List.of());
        assertEquals(a.told(), a.got());
        assertEquals(e.save(), a.mind().save());
        // the control: without what was kept, it plays otherwise
        rec.lines.remove(1);
        Files.write(tmp.resolve("log.txt"), rec.lines);
        final Stories.Again b = Stories.again(tmp.resolve("log.txt"), Integer.MAX_VALUE, List.of());
        assertNotEquals(b.told(), b.got());
    }
}
