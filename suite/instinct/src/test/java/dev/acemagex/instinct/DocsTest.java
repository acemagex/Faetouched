package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.core.Checker;
import dev.acemagex.instinct.core.Vocabulary;
import dev.acemagex.instinct.tool.Load;
import dev.acemagex.instinct.tool.Stories;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The examples in docs/ are run (the brief: "docs with examples run by the tests"): the guide's fox passes the checker
 * with nothing to look at and its story plays as told; the declarations example is taken and its names can be used; the
 * body example is read without a fault. Each example is found by the schema marker above it, as tools/suite-schemas.js
 * finds it.
 */
class DocsTest {
    @TempDir
    Path tmp;

    static Path docs() {
        return Path.of(System.getProperty("instinct.docs"));
    }

    /** The json blocks of a page marked for a kind, in order. */
    static List<String> blocks(final String page, final String kind) {
        final List<String> out = new ArrayList<>();
        final Matcher m = Pattern.compile("<!-- schema: " + kind + " -->\\r?\\n```json\\r?\\n(.*?)\\r?\\n```", Pattern.DOTALL).matcher(Load.text(docs().resolve(page)));
        while (m.find()) out.add(m.group(1));
        return out;
    }

    @Test
    void theGuidesFoxIsGoodAndItsStoryPlaysAsTold() throws Exception {
        final List<String> trees = blocks("writing-a-creature.md", "instinct_tree");
        final List<String> bodies = blocks("writing-a-creature.md", "instinct_body");
        final List<String> stories = blocks("writing-a-creature.md", "instinct_story");
        assertEquals(1, trees.size());
        assertEquals(1, bodies.size());
        assertEquals(1, stories.size());
        Files.writeString(tmp.resolve("fox.tree.json"), trees.get(0));
        Files.writeString(tmp.resolve("fox.body.json"), bodies.get(0));
        Files.writeString(tmp.resolve("fox-flees.json"), stories.get(0));
        final Checker.Result r = Load.check(tmp.resolve("fox.tree.json"), List.of());
        assertEquals(List.of(), r.errors());
        assertEquals(List.of(), r.warnings());
        final Stories.Played p = Stories.play(tmp.resolve("fox-flees.json"), null, List.of());
        assertEquals(List.of(), p.wrong(), String.join("\n", p.lines()));
    }

    @Test
    void theDeclarationsExampleIsTakenAndItsNamesCanBeUsed() {
        final List<String> d = blocks("data-formats.md", "instinct_declarations");
        assertEquals(1, d.size());
        final Vocabulary v = Vocabulary.shelf().withHeddleRules(DocsTest.class.getClassLoader()).with("example.declares.json", d.get(0));
        final Checker.Result r = Checker.check("x", ("{'format': 1, 'start': 'a', 'facts': {'moon': {'type': 'moon_light'}, 'broken': {'type': 'rule', 'condition': {'type': 'examplemod:is_broken'}}},"
                + "'states': {'a': {'says': 'a', 'stays': true, 'go': [{'to': 'b', 'when': 'moon > 8 and not broken'}]}, 'b': {'says': 'b', 'do': [{'type': 'howl', 'loud': 2}], 'then': 'a'}}}").replace('\'', '"'), v, n -> null);
        assertEquals(List.of(), r.errors());
        assertEquals(List.of(), r.warnings());
    }

    @Test
    void theBodyExampleIsReadWithoutAFault() {
        final List<String> b = blocks("data-formats.md", "instinct_body");
        assertEquals(1, b.size());
        final Checker.Result r = Checker.check("x", ("{'format': 1, 'start': 'b', 'body': 'b.json', 'facts': {}, 'states': {'a': {'says': 'a', 'while': {'pace': 'sprint', 'box': 'all_fours'}, 'do': [{'type': 'play', 'clip': 'gore'}], 'then': 'b'},"
                + "'b': {'says': 'b', 'stays': true, 'while': {'pace': 'still', 'box': 'upright'}, 'go': [{'to': 'a', 'when': 'time_here > 100'}]}}}").replace('\'', '"'), Creatures.vocabulary(), n -> b.get(0));
        assertEquals(List.of(), r.errors());
    }

    @Test
    void theLogExampleIsTheTrialsOwnLines() {
        final String page = Load.text(docs().resolve("data-formats.md"));
        for (final String l : List.of("t=40 hunt.sprint -> gore because gap (4.6) <= gore_range (5) and rise (0) < 1.5 and off (2) < 25 [hunt.sprint.go[1]]", "t=70 hunt.sprint refused gore: gore rests 34 more", "t=75 world {\"fail\":{\"reach_for\":\"nobody in reach\"}}")) {
            assertTrue(page.contains(l), l);
            final boolean somewhere = Creatures.stories().stream().anyMatch(s -> Load.text(Creatures.file("trial/" + s + ".log")).contains(l));
            assertTrue(somewhere, "not in any trial log: " + l);
        }
    }
}
