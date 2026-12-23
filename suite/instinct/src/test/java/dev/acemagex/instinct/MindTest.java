package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.core.Checker;
import dev.acemagex.instinct.core.Mind;
import dev.acemagex.instinct.core.Tree;
import dev.acemagex.instinct.tool.Stories;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The mind's own rules (the trial's test.js, "the engine's own rules"), and its seams to a host. */
class MindTest {
    static Map<String, Object> f(final Object... kv) {
        final Map<String, Object> m = new java.util.LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return m;
    }

    static final Mind.Tells NONE = Mind.Tells.NONE;

    static Mind.Log lines(final List<String> into) {
        return into::add;
    }

    @Test
    void whatCommitsIsNotBrokenOffFromAroundItWhoseTasksWaitAndGoOn() {
        final Tree t = Creatures.small("{'format': 1, 'start': 'out', 'facts': {" + Creatures.FACTS + "}, 'states': {"
                + "'out': {'says': 'o', 'start': 'out.a', 'do': [{'type': 'wander'}], 'stays': true, 'go': [{'to': 'away', 'when': 'n > 5'}]},"
                + "'out.a': {'says': 'a', 'go': [{'to': 'out.move', 'when': 'yes'}]},"
                + "'out.move': {'says': 'm', 'commits': true, 'most': 10, 'otherwise': 'out.a', 'while': {'glow': 1}},"
                + "'away': {'says': 'w', 'stays': true, 'go': [{'to': 'out', 'when': 'n < 1'}]}}}");
        final List<Object> paused = new ArrayList<>();
        final List<String> started = new ArrayList<>();
        final Mind e = new Mind(t, 1, new Mind.Host() {
            @Override
            public void start(final Mind.Task task) {
                started.add(task.type());
            }

            @Override
            public void pause(final Mind.Task task) {
                paused.add(task.paused());
            }
        }, null);
        e.tick(f("n", 2, "yes", false), NONE);
        e.tick(f("yes", true), NONE);
        assertEquals("out.move", e.at());
        for (int i = 0; i < 9; i++) {
            e.tick(f("n", 9, "yes", false), NONE);
            assertEquals("out.move", e.at());
        }
        e.tick(f(), NONE);
        assertEquals("out.a", e.at());
        e.tick(f(), NONE);
        assertEquals("away", e.at());
        assertEquals(List.of(true, false), paused);
        assertEquals(List.of("wander"), started);
    }

    @Test
    void whatEndsIsStoppedBeforeWhatFollowsBegins() {
        final Tree t = Creatures.small("'states': {'a': {'says': 'a', 'stays': true, 'do': [{'type': 'wander'}], 'while': {'glow': 1}, 'go': [{'to': 'b', 'when': 'yes'}]},"
                + "'b': {'says': 'b', 'stays': true, 'do': [{'type': 'wander'}], 'while': {'glow': 2}, 'go': [{'to': 'a', 'when': 'not yes'}]}}");
        final List<String> did = new ArrayList<>();
        final Mind e = new Mind(t, 1, new Mind.Host() {
            @Override
            public void start(final Mind.Task task) {
                did.add("start " + task.state);
            }

            @Override
            public void stop(final Mind.Task task) {
                did.add("stop " + task.state);
            }
        }, null);
        e.tick(f("n", 1, "yes", false), NONE);
        e.tick(f("yes", true), NONE);
        assertEquals(List.of("start a", "stop a", "start b"), did);
        assertEquals(2.0, e.holds().get("glow"));
    }

    @Test
    void refusedALimitThatLeadsBackInsideTheStateThatRanOut() {
        final Checker.Result r = Checker.check("x", ("{'format': 1, 'start': 'a', 'facts': {'yes': {'type': 'rule', 'condition': {'type': 'chance'}}}, 'states': {'a': {'says': 'a', 'stays': true, 'go': [{'to': 'x', 'when': 'yes'}]},"
                + "'x': {'says': 'x', 'start': 'x.a', 'most': 10, 'otherwise': 'x.b'}, 'x.a': {'says': 'xa', 'go': [{'to': 'a', 'when': 'yes'}]}, 'x.b': {'says': 'xb', 'go': [{'to': 'a', 'when': 'yes'}]}}}").replace('\'', '"'), Creatures.vocabulary(), n -> null);
        assertTrue(r.errors().stream().anyMatch(e -> e.startsWith("x.b: its ways out go round in a circle")), r.errors().toString());
    }

    @Test
    void anAnytimePickLeavesAloneTheStateThatIsActiveAndWhatItIgnores() {
        final Tree t = Creatures.small("'states': {'a': {'says': 'a', 'stays': true, 'ignores': ['c'], 'go': []}, 'b': {'says': 'b', 'stays': true, 'ignores': ['c'], 'go': [{'to': 'a', 'when': 'n > 9 and not yes'}]},"
                + "'c': {'says': 'c', 'stays': true, 'go': [{'to': 'a', 'when': 'n > 9 and not yes'}]}}, 'anytime': [{'pick': 'best', 'when': 'yes', 'of': [{'to': 'c', 'score': 9}, {'to': 'b', 'score': 1}]}]");
        final List<String> log = new ArrayList<>();
        final Mind e = new Mind(t, 1, null, lines(log));
        e.tick(f("n", 1, "yes", false), NONE);
        for (int i = 0; i < 6; i++) e.tick(f("yes", true), NONE);
        assertEquals(2, log.size(), String.join("\n", log));
        assertTrue(log.get(1).contains("a -> b"), log.get(1));
    }

    @Test
    void oddsThatAllComeToNothingStillLeadOnWhereSomethingMust() {
        final Tree t = Creatures.small("'states': {'a': {'says': 'a', 'start': [{'pick': 'odds', 'of': [{'to': 'a.x', 'odds': 'n'}, {'to': 'a.y', 'odds': 'n'}]}], 'stays': true, 'go': [{'to': 'b', 'when': 'yes'}]},"
                + "'a.x': {'says': 'x'}, 'a.y': {'says': 'y'}, 'b': {'says': 'b', 'stays': true, 'go': [{'to': 'a', 'when': 'not yes'}]}}");
        final Mind e = new Mind(t, 1, null, null);
        e.tick(f("n", 0, "yes", false), NONE);
        assertEquals("a.y", e.at());
    }

    @Test
    void aFailureAroundItComesBeforeThenWithinInTheSameTick() {
        final Tree t = Creatures.small("'states': {'a': {'says': 'a', 'stays': true, 'go': [{'to': 'o', 'when': 'yes'}]}, 'o': {'says': 'o', 'start': 'o.i', 'do': [{'type': 'cross'}], 'then': 'a', 'otherwise': 'bad'},"
                + "'o.i': {'says': 'i', 'do': [{'type': 'give', 'outcome': {'type': 'chance'}}], 'then': 'a'}, 'bad': {'says': 'bad', 'stays': true, 'go': [{'to': 'a', 'when': 'n > 9'}]}}");
        final Mind e = new Mind(t, 1, null, null);
        e.tick(f("n", 1, "yes", true), NONE);
        e.tick(f(), NONE);
        assertEquals("o.i", e.at());
        e.tick(f(), new Mind.Tells(Map.of("cross", "x"), List.of("give"), Map.of(), null));
        assertEquals("bad", e.at());
    }

    @Test
    void setIsDoneBeforeStartIsAsked() {
        final Tree t = Creatures.small("'memory': {'m': {'is': 'number', 'says': 'm'}}, 'states': {'a': {'says': 'a', 'stays': true, 'go': [{'to': 'o', 'when': 'yes'}]},"
                + "'o': {'says': 'o', 'stays': true, 'set': {'m': '7'}, 'start': [{'to': 'o.x', 'when': 'm == 7'}, {'to': 'o.y'}], 'go': [{'to': 'a', 'when': 'n > 9'}]}, 'o.x': {'says': 'x'}, 'o.y': {'says': 'y'}}");
        final Mind e = new Mind(t, 1, null, null);
        e.tick(f("n", 1, "yes", true), NONE);
        e.tick(f(), NONE);
        assertEquals("o.x", e.at());
    }

    @Test
    void oneChangeATickAtMostSoTwoDoorsAlwaysOpenCannotHangIt() {
        final Tree t = Creatures.small("'states': {'a': {'says': 'a', 'stays': true, 'go': [{'to': 'b', 'when': 'n >= 0'}]}, 'b': {'says': 'b', 'stays': true, 'go': [{'to': 'a', 'when': 'n >= 0'}]}}");
        final List<String> log = new ArrayList<>();
        final Mind e = new Mind(t, 1, null, lines(log));
        for (int i = 0; i < 10; i++) e.tick(f("n", 1, "yes", false), NONE);
        assertEquals(10, log.size());
    }

    @Test
    void theDecisionIsMadeOnTheRoundedNumberTheOneTheLogShows() {
        final Tree t = Creatures.small("'states': {'a': {'says': 'a', 'stays': true, 'go': [{'to': 'b', 'when': 'n < 5'}]}, 'b': {'says': 'b', 'stays': true, 'go': [{'to': 'a', 'when': 'yes'}]}}");
        final Mind e = new Mind(t, 1, null, null);
        e.tick(f("n", 4.998, "yes", false), NONE);
        e.tick(f("n", 4.998, "yes", false), NONE);
        assertEquals("a", e.at()); // 4.998 is read as 5
        e.tick(f("n", 4.99, "yes", false), NONE);
        assertEquals("b", e.at());
    }

    @Test
    void aPickByScoreTakesTheBestThatWillHaveItAndTheLogHasEveryScore() {
        final Tree t = Creatures.small("'states': {'a': {'says': 'a', 'stays': true, 'go': [{'pick': 'best', 'when': 'yes', 'of': [{'to': 'b', 'score': '10 - n'}, {'to': 'c', 'score': 'n'}]}]},"
                + "'b': {'says': 'b', 'stays': true, 'go': [{'to': 'a', 'when': 'not yes'}]}, 'c': {'says': 'c', 'rest': 50, 'stays': true, 'go': [{'to': 'a', 'when': 'not yes'}]}}");
        final List<String> log = new ArrayList<>();
        final Mind e = new Mind(t, 1, null, lines(log));
        e.tick(f("n", 8, "yes", false), NONE);
        e.tick(f("yes", true), NONE);
        assertEquals("c", e.at());
        assertTrue(log.get(1).contains("best of b 2, c 8"), log.get(1));
        e.tick(f("yes", false), NONE);
        e.tick(f("yes", true), NONE);
        assertEquals("b", e.at()); // c rests
    }

    @Test
    void aRefusalIsLoggedOnceNotEveryTick() {
        final Stories.Played r = Stories.play(Creatures.file("stories/reload-mid-gore.json"), null, List.of());
        assertEquals(1, r.lines().stream().filter(l -> l.contains("hunt.sprint refused gore")).count());
    }

    @Test
    void ticksSinceAStateOfItsOwnAreKeptOverALoad() {
        final Tree t = Creatures.small("{'format': 1, 'start': 'a', 'facts': {'yes': {'type': 'rule', 'condition': {'type': 'chance'}}, 'since_b': {'type': 'since_state', 'state': 'b'}}, 'states': {"
                + "'a': {'says': 'a', 'stays': true, 'go': [{'to': 'b', 'when': 'yes and since_b > 5'}]}, 'b': {'says': 'b', 'stays': true, 'go': [{'to': 'a', 'when': 'not yes'}]}}}");
        final Mind e = new Mind(t, 1, null, null);
        e.tick(f("yes", false), NONE);
        assertEquals(999.0, e.get("since_b"));
        e.tick(f("yes", true), NONE);
        assertEquals("b", e.at());
        assertEquals(0.0, e.get("since_b"));
        e.tick(f("yes", false), NONE);
        assertEquals("a", e.at());
        for (int i = 0; i < 3; i++) {
            e.tick(f("yes", true), NONE);
            assertEquals("a", e.at());
        }
        final Mind l = Mind.load(t, e.save(), null, null);
        l.tick(f("yes", true), NONE);
        l.tick(f("yes", true), NONE);
        assertEquals("a", l.at()); // five ticks, over the load
        l.tick(f("yes", true), NONE);
        assertEquals("b", l.at());
    }

    @Test
    void oneThatComesBackFreshKeepsNoStateNoMemoryAndNoRest() {
        final Tree t = Creatures.small("'comes_back': 'fresh', 'memory': {'m': {'is': 'number', 'says': 'm'}}, 'states': {'a': {'says': 'a', 'stays': true, 'go': [{'to': 'b', 'when': 'yes'}]},"
                + "'b': {'says': 'b', 'rest': 50, 'set': {'m': '7'}, 'stays': true, 'go': [{'to': 'a', 'when': 'not yes'}]}}");
        final Mind e = new Mind(t, 1, null, null);
        e.tick(f("n", 1, "yes", true), NONE);
        e.tick(f(), NONE);
        assertEquals("b", e.at());
        e.tick(f("yes", false), NONE);
        e.tick(f("yes", true), NONE);
        assertEquals("a", e.at()); // it rests
        final Mind l = Mind.load(t, e.save(), null, null);
        l.tick(f("yes", true), NONE);
        assertEquals("a", l.at());
        assertEquals(0.0, l.memory().get("m"));
        l.tick(f("yes", true), NONE);
        assertEquals("b", l.at());
    }

    @Test
    void oddsComeOutAsWrittenAndTheSameSeedGivesTheSame() {
        final Tree t = Creatures.small("'states': {'a': {'says': 'a', 'stays': true, 'go': [{'pick': 'odds', 'when': 'yes', 'of': [{'to': 'b', 'odds': 1}, {'to': 'c', 'odds': 3}]}]},"
                + "'b': {'says': 'b', 'stays': true, 'go': [{'to': 'a', 'when': 'yes'}]}, 'c': {'says': 'c', 'stays': true, 'go': [{'to': 'a', 'when': 'yes'}]}}");
        final java.util.function.LongFunction<List<String>> go = seed -> {
            final Mind e = new Mind(t, seed, null, null);
            final List<String> got = new ArrayList<>();
            for (int i = 0; i < 8000; i++) {
                e.tick(f("n", 1, "yes", true), NONE);
                if (!e.at().equals("a")) got.add(e.at());
            }
            return got;
        };
        final List<String> one = go.apply(5);
        final double share = one.stream().filter(x -> x.equals("c")).count() / (double) one.size();
        assertTrue(Math.abs(share - 0.75) < 0.02, String.valueOf(share));
        assertEquals(one, go.apply(5));
        assertNotEquals(one, go.apply(6));
    }

    @Test
    void theDiceAreTheTrialsMulberry32() {
        // the first draws of seed 1, as engine.js gives them (node: new Engine(tree, {seed: 1}).draw())
        final Mind e = new Mind(Creatures.tree("wisp.tree.json"), 1, null, null);
        assertEquals(0.6270739405881613, e.draw(), 0);
        assertEquals(0.002735721180215478, e.draw(), 0);
        assertEquals(0.5274470399599522, e.draw(), 0);
        final Mind g = new Mind(Creatures.tree("wisp.tree.json"), -12345, null, null);
        assertEquals(0.6587948189117014, g.draw(), 0);
        assertEquals(0.023069061106070876, g.draw(), 0);
    }

    // ---- its seams to a host ----

    @Test
    void aReloadWithAnEditedFileKeepsTheRestsAndBeginsAnew() {
        final String one = "'states': {'a': {'says': 'a', 'stays': true, 'go': [{'to': 'b', 'when': 'yes'}]}, 'b': {'says': 'b', 'rest': 50, 'stays': true, 'do': [{'type': 'wander'}], 'go': [{'to': 'a', 'when': 'not yes'}]}}";
        final Tree t = Creatures.small(one);
        final Tree next = Creatures.small(one.replace("'says': 'a'", "'says': 'a, edited'"));
        final List<String> log = new ArrayList<>();
        final List<String> did = new ArrayList<>();
        final Mind e = new Mind(t, 1, new Mind.Host() {
            @Override
            public void start(final Mind.Task task) {
                did.add("start " + task.state);
            }

            @Override
            public void stop(final Mind.Task task) {
                did.add("stop " + task.state);
            }
        }, lines(log));
        e.tick(f("n", 1, "yes", true), NONE);
        e.tick(f(), NONE);
        assertEquals("b", e.at());
        e.tick(f("yes", false), NONE);
        assertEquals("a", e.at());
        e.reload(next, "the files were loaded again");
        assertEquals("a", e.at());
        assertTrue(log.get(log.size() - 1).contains("a -> a because the files were loaded again"), log.get(log.size() - 1));
        e.tick(f("yes", true), NONE);
        assertEquals("a", e.at()); // b still rests
        assertTrue(String.join("\n", log).contains("b rests"), String.join("\n", log));
        assertEquals(List.of("start b", "stop b"), did);
    }

    @Test
    void deathEndsEveryTaskAndEverythingThatHolds() {
        final Tree t = Creatures.small("'states': {'a': {'says': 'a', 'stays': true, 'do': [{'type': 'wander'}], 'while': {'glow': 3}, 'go': [{'to': 'a', 'when': 'yes'}]}}".replace("'to': 'a'", "'to': 'b'")
                .replace("}}", "}, 'b': {'says': 'b', 'stays': true, 'go': [{'to': 'a', 'when': 'not yes'}]}}"));
        final List<String> stopped = new ArrayList<>();
        final Mind e = new Mind(t, 1, new Mind.Host() {
            @Override
            public void stop(final Mind.Task task) {
                stopped.add(task.type());
            }
        }, null);
        e.tick(f("n", 1, "yes", false), NONE);
        assertEquals(3.0, e.holds().get("glow"));
        e.end("it died");
        assertNull(e.at());
        assertEquals(List.of("wander"), stopped);
        assertEquals(Map.of(), e.holds());
        assertTrue(e.recent().get(e.recent().size() - 1).endsWith("a -> - because it died"), e.recent().toString());
    }

    @Test
    void recentKeepsTheLastTwentyChanges() {
        final Tree t = Creatures.small("'states': {'a': {'says': 'a', 'stays': true, 'go': [{'to': 'b', 'when': 'n >= 0'}]}, 'b': {'says': 'b', 'stays': true, 'go': [{'to': 'a', 'when': 'n >= 0'}]}}");
        final Mind e = new Mind(t, 1, null, null);
        for (int i = 0; i < 30; i++) e.tick(f("n", 1, "yes", false), NONE);
        assertEquals(20, e.recent().size());
        assertTrue(e.recent().get(19).startsWith("t=30 "), e.recent().get(19));
    }

    @Test
    void savedBeforeItsFirstTickOrAfterDeathItKeepsNoState() {
        final Tree t = Creatures.tree("wisp.tree.json");
        final Mind e = new Mind(t, 1, null, null);
        assertNull(e.save().at()); // before its first tick
        final Mind l = Mind.load(t, e.save(), null, null);
        l.tick(f(), NONE);
        assertEquals("asleep", l.at());
        l.end("it died");
        assertNull(l.save().at());
    }

    // ---- before the first tick, and after the last ----

    static final String TWO = "'memory': {'m': {'is': 'number', 'says': 'm'}}, 'states': {'a': {'says': 'a', 'stays': true, 'go': [{'to': 'b', 'when': 'yes'}]}, 'b': {'says': 'b', 'stays': true, 'set': {'m': '7'}, 'go': [{'to': 'a', 'when': 'n > 5'}]}}";

    /** A creature left in b with m at 7, as it was saved. */
    static Mind.Saved savedInB() {
        final Mind e = new Mind(Creatures.small(TWO), 1, null, null);
        e.tick(f("n", 1, "yes", true), NONE);
        e.tick(f(), NONE);
        assertEquals("b", e.at());
        return e.save();
    }

    @Test
    void aReloadBeforeTheFirstTickOfALoadedOneWhoseStateIsGoneBeginsAtTheStart() {
        final Mind l = Mind.load(Creatures.small(TWO), savedInB(), null, null);
        l.reload(Creatures.small(TWO.replace("'b'", "'c'")), "the files were loaded again");
        l.tick(f("n", 1, "yes", false), NONE);
        assertEquals("a", l.at());
    }

    @Test
    void aReloadBeforeTheFirstTickKeepsAStateThatStillStays() {
        final Mind l = Mind.load(Creatures.small(TWO), savedInB(), null, null);
        l.reload(Creatures.small(TWO.replace("'says': 'a'", "'says': 'a, edited'")), "the files were loaded again");
        l.tick(f("n", 1, "yes", false), NONE);
        assertEquals("b", l.at());
        assertEquals(7.0, l.memory().get("m"));
    }

    @Test
    void aReloadBeforeTheFirstTickGivesTheNewTreesMemoryAndFacts() {
        final Mind e = new Mind(Creatures.small(TWO), 1, null, null);
        e.reload(Creatures.tree("wisp.tree.json"), "the files were loaded again");
        assertEquals(Creatures.tree("wisp.tree.json").memoryStart, e.memory());
        assertEquals(999.0, e.get("gap"));
        e.tick(f(), NONE);
        assertEquals("asleep", e.at());
    }

    @Test
    void aMemoryWhoseKindChangedBeginsAnewInAReloadAndInALoad() {
        final Tree next = Creatures.small(TWO.replace("'is': 'number'", "'is': 'yesno'").replace("'m': '7'", "'m': 'yes'"));
        final Mind e = new Mind(Creatures.small(TWO), 1, null, null);
        e.tick(f("n", 1, "yes", true), NONE);
        e.tick(f(), NONE);
        e.tick(f("n", 6, "yes", false), NONE);
        assertEquals("a", e.at()); // out of b, whose "set" would write it anew
        assertEquals(7.0, e.memory().get("m"));
        e.reload(next, "the files were loaded again");
        assertTrue(e.memory().get("m") instanceof Boolean, String.valueOf(e.memory().get("m")));
        assertEquals(false, Mind.load(next, savedInB(), null, null).memory().get("m"));
    }

    @Test
    void aFactWhoseMeaningChangedReadsAsNobodyAfterAReload() {
        final String one = "{'format': 1, 'start': 'a', 'facts': {'x': {'type': 'rule', 'condition': {'type': 'chance'}}}, 'states': {'a': {'says': 'a', 'stays': true, 'go': [{'to': 'b', 'when': 'x'}]}, 'b': {'says': 'b', 'stays': true, 'go': [{'to': 'a', 'when': 'time_here > 5'}]}}}";
        final Mind e = new Mind(Creatures.small(one), 1, null, null);
        e.tick(f("x", true), NONE);
        e.reload(Creatures.small(one.replace("'condition': {'type': 'chance'}", "'quantity': {'type': 'health'}, 'range': [2, 10]").replace("'when': 'x'", "'when': 'x > 4'")), "the files were loaded again");
        assertEquals(2.0, e.get("x")); // not the old yes, which no number can be compared with
        e.tick(f(), NONE);
        assertEquals("a", e.at());
    }

    @Test
    void savedAgainBeforeItsFirstTickALoadedOneKeepsItsState() {
        final Tree t = Creatures.small(TWO);
        final Mind l = Mind.load(t, savedInB(), null, null);
        assertEquals("b", l.save().at()); // its land loaded and unloaded, and it never ticked
    }

    @Test
    void oneThatEndedStaysEndedThroughATickAndAReload() {
        final Tree t = Creatures.small(TWO);
        final Mind e = new Mind(t, 1, null, null);
        e.tick(f("n", 1, "yes", false), NONE);
        e.end("it died");
        assertNull(e.tick(f("yes", true), NONE));
        e.reload(t, "the files were loaded again");
        assertNull(e.tick(f("yes", true), NONE));
        assertEquals(Map.of(), e.holds());
    }

    @Test
    void aStoryMayLoadAtItsFirstTick() throws Exception {
        final java.nio.file.Path f = Creatures.dir().resolve("stories").resolve("loads-at-once.tmp.json");
        try {
            java.nio.file.Files.writeString(f, "{\"tree\": \"../wisp.tree.json\", \"steps\": [{\"at\": 1, \"save_and_load\": true, \"expect\": \"asleep\"}]}");
            assertEquals(List.of(), Stories.play(f, null, List.of()).wrong());
        } finally {
            java.nio.file.Files.deleteIfExists(f);
        }
    }

    @Test
    void aNumberSettingIsWorkedOutForTheHost() {
        final Mind e = new Mind(Creatures.tree("wisp.tree.json"), 1, null, null);
        e.tick(f("gap", 8), NONE);
        assertEquals(10.0, e.number("8 + 4 * min(gap, 16) / 16"));
        assertEquals(16.0, e.number("see_range"));
    }

    @Test
    void aFactNeverGivenReadsAsNobodyAndAGivenOneIsKept() {
        final Mind e = new Mind(Creatures.tree("leshy.tree.json"), 1, null, null);
        assertEquals(999.0, e.get("gap"));
        assertNull(e.get("prey"));
        assertEquals("idle", e.get("going"));
        e.tick(f("gap", 7.004), NONE);
        e.tick(f(), NONE);
        assertEquals(7.0, e.get("gap"));
    }
}
