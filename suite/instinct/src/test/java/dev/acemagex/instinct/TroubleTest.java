package dev.acemagex.instinct;

import static dev.acemagex.instinct.MindTest.NONE;
import static dev.acemagex.instinct.MindTest.f;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.core.Checker;
import dev.acemagex.instinct.core.Mind;
import dev.acemagex.instinct.core.Tree;
import dev.acemagex.instinct.core.Vocabulary;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** A host that throws, or that calls the mind from inside its own calls; and files that change under a creature. */
class TroubleTest {
    /** a wanders and glows; "yes" leads to b, which wanders and faces, and n over 5 back. */
    static final String PAIR = "'states': {'a': {'says': 'a', 'stays': true, 'do': [{'type': 'wander'}], 'while': {'glow': 3}, 'go': [{'to': 'b', 'when': 'yes'}]},"
            + "'b': {'says': 'b', 'stays': true, 'do': [{'type': 'stroll'}, {'type': 'wander'}], 'go': [{'to': 'a', 'when': 'n > 5'}]}}";

    /** Keeps which tasks run, and does what a test asks at a call such as "start stroll". */
    static final class Hands implements Mind.Host {
        final List<String> calls = new ArrayList<>();
        final List<Mind.Task> running = new ArrayList<>();
        final Map<String, Runnable> at = new java.util.HashMap<>();

        @Override
        public void start(final Mind.Task task) {
            running.add(task);
            hear("start " + task.type());
        }

        @Override
        public void stop(final Mind.Task task) {
            assertTrue(running.remove(task), task + " was stopped, and was not running");
            hear("stop " + task.type());
        }

        private void hear(final String call) {
            calls.add(call);
            final Runnable r = at.get(call);
            if (r != null) r.run();
        }
    }

    static Mind pair(final Hands hands) {
        final Mind e = new Mind(Creatures.small(PAIR), 1, hands, null);
        e.tick(f("n", 1, "yes", false), NONE);
        assertEquals("a", e.at());
        return e;
    }

    static Runnable bad(final String why) {
        return () -> {
            throw new IllegalStateException(why);
        };
    }

    @Test
    void whatCannotFailAndFailsAllTheSameBeginsItsStateAnew() {
        final Hands hands = new Hands();
        final Mind e = pair(hands);
        e.tick(f(), new Mind.Tells(Map.of("wander", "the host threw"), List.of(), Map.of(), null));
        assertEquals("a", e.at());
        assertEquals(List.of("start wander", "stop wander", "start wander"), hands.calls);
        e.tick(f(), new Mind.Tells(Map.of(), List.of(), Map.of("glow", "no light"), null));
        assertEquals("a", e.at());
        assertTrue(e.recent().get(2).contains("glow failed: no light"), e.recent().toString());
    }

    @Test
    void anEndAskedForAsATaskBeginsLeavesNothingRunning() {
        final Hands hands = new Hands();
        final Mind e = pair(hands);
        hands.at.put("start stroll", () -> e.end("it died"));
        assertNull(e.tick(f("yes", true), NONE));
        assertEquals(List.of(), hands.running);
        assertEquals(List.of("start wander", "stop wander", "start stroll", "stop stroll"), hands.calls); // b's second task never began
        assertEquals(List.of(), e.tasks());
        assertNull(e.tick(f(), NONE));
    }

    @Test
    void anEndAskedForAsATaskStopsLeavesNothingRunning() {
        final Hands hands = new Hands();
        final Mind e = pair(hands);
        hands.at.put("stop wander", () -> e.end("it died"));
        assertNull(e.tick(f("yes", true), NONE));
        assertEquals(List.of(), hands.running);
        assertEquals(Map.of(), e.holds());
        assertNull(e.at());
    }

    @Test
    void aReloadOrASettleAskedForInAChangeIsDoneAfterIt() {
        final Hands hands = new Hands();
        final Mind e = pair(hands);
        hands.at.put("start stroll", () -> {
            hands.at.clear();
            e.settle("it was hurt");
            e.reload(Creatures.small(PAIR.replace("'says': 'b'", "'says': 'b, edited'")), "the files were loaded again");
        });
        assertEquals("b", e.tick(f("yes", true), NONE));
        assertEquals("b, edited", e.tree().states.get("b").says);
        assertEquals(e.tasks(), hands.running);
        assertEquals(2, hands.running.size());
    }

    @Test
    void aHostThatAlwaysAsksForMoreIsStopped() {
        final Hands hands = new Hands();
        final Mind e = pair(hands);
        hands.at.put("start stroll", () -> e.settle("again"));
        assertThrows(IllegalStateException.class, () -> e.tick(f("yes", true), NONE));
        assertEquals("b", e.at());
        assertEquals(e.tasks(), hands.running);
    }

    @Test
    void aTaskThatWillNotStopHoldsNothingUp() {
        final Hands hands = new Hands();
        final Mind e = pair(hands);
        e.tick(f("yes", true), NONE);
        hands.at.put("stop wander", bad("it will not stop"));
        assertThrows(IllegalStateException.class, () -> e.tick(f("yes", false, "n", 9), NONE));
        assertEquals("a", e.at()); // the change is whole all the same
        assertEquals(e.tasks(), hands.running);
        final Tree next = Creatures.small(PAIR.replace("'says': 'a'", "'says': 'a, edited'"));
        assertThrows(IllegalStateException.class, () -> e.reload(next, "the files were loaded again"));
        assertEquals(next, e.tree());
        assertThrows(IllegalStateException.class, () -> e.end("it died"));
        assertEquals(List.of(), hands.running);
        assertNull(e.at());
        assertEquals(Map.of(), e.holds());
    }

    @Test
    void aTaskThatWillNotBeginLeavesTheChangeWhole() {
        final Hands hands = new Hands();
        final Mind e = pair(hands);
        hands.at.put("start stroll", bad("it will not begin"));
        assertThrows(IllegalStateException.class, () -> e.tick(f("yes", true), NONE));
        assertEquals("b", e.at());
        assertEquals(List.of("start wander", "stop wander", "start stroll", "start wander"), hands.calls);
        assertTrue(e.recent().get(1).contains("a -> b"));
    }

    @Test
    void aTaskMayNotTickItsMind() {
        final Hands hands = new Hands();
        final Mind e = pair(hands);
        hands.at.put("start stroll", () -> e.tick(f(), NONE));
        assertThrows(IllegalStateException.class, () -> e.tick(f("yes", true), NONE));
        assertEquals("b", e.at());
        assertEquals(2, e.t());
    }

    // ---- files that change ----

    @Test
    void aReloadAfterTheEndOfALoadedOneIsNothing() {
        final Mind e = Mind.load(Creatures.small(MindTest.TWO), MindTest.savedInB(), null, null);
        e.tick(f("n", 1, "yes", false), NONE);
        final Tree noB = Creatures.small(MindTest.TWO.replace("'b'", "'c'"));
        e.reload(noB, "the files were loaded again");
        e.end("it died");
        e.reload(noB, "the files were loaded again");
        assertNull(e.tick(f(), NONE));
        assertNull(e.save().at());
    }

    @Test
    void aFactGivenBeforeAnyTreeNamedItDoesNotStopAReload() {
        final Mind e = new Mind(Creatures.small(PAIR), 1, null, null);
        e.tick(f("n", 1, "yes", false, "bright", 3), NONE);
        final String more = ("{'format': 1, 'start': 'a', 'facts': {" + Creatures.FACTS + ", 'bright': {'type': 'light'}}, " + PAIR + "}").replace("'n > 5'", "'n > 5 and bright > 2'");
        e.reload(Creatures.small(more), "the files were loaded again");
        assertEquals("a", e.at());
        assertEquals(0.0, e.get("bright"));
    }

    @Test
    void aMemoryOfAnotherKindOfThingIsNotTakenUp() {
        final String who = "{'format': 1, 'start': 'a', 'facts': {'prey': {'type': 'player_near', 'stands': 9, 'crouches': 4, 'keeps_within': 12}, 'den': {'type': 'home'}, " + Creatures.FACTS + "}, 'memory': {'m': {'is': 'creature', 'says': 'm'}},"
                + "'states': {'a': {'says': 'a', 'stays': true, 'set': {'m': 'prey'}, 'go': [{'to': 'b', 'when': 'has(m) and yes'}]}, 'b': {'says': 'b', 'stays': true, 'go': [{'to': 'a', 'when': 'n > 5'}]}}}";
        final Mind e = new Mind(Creatures.small(who), 1, null, null);
        e.tick(f("prey", "someone", "yes", true), NONE);
        e.tick(f(), NONE);
        assertEquals("b", e.at());
        assertEquals("someone", e.get("m"));
        e.reload(Creatures.small(who.replace("'is': 'creature'", "'is': 'place'").replace("'m': 'prey'", "'m': 'den'")), "the files were loaded again");
        assertEquals("b", e.at());
        assertNull(e.get("m"));
    }

    @Test
    void aFactWhoseDeclarationChangedReadsAsNobody() {
        final String text = "{\"format\": 1, \"start\": \"a\", \"facts\": {\"moon\": {\"type\": \"moon\"}}, \"states\": {\"a\": {\"says\": \"a\", \"stays\": true}}}";
        final Mind e = new Mind(declared(text, "\"number\", \"range\": [0, 20]"), 1, null, null);
        e.tick(f("moon", 12), NONE);
        e.reload(declared(text, "\"yesno\""), "the files were loaded again");
        assertEquals(false, e.get("moon"));
    }

    private static Tree declared(final String text, final String gives) {
        return Checker.check("x", text, Creatures.vocabulary().with("d", "{\"format\": 1, \"facts\": {\"moon\": {\"says\": \"m\", \"gives\": " + gives + ", \"settings\": {}}}}"), n -> null).tree();
    }

    @Test
    void oneWhoseFileNowComesBackFreshIsLoadedFresh() {
        final Mind.Saved was = MindTest.savedInB();
        final String fresh = "{'format': 1, 'start': 'a', 'comes_back': 'fresh', 'facts': {" + Creatures.FACTS + "}, " + MindTest.TWO + "}";
        final Mind e = Mind.load(Creatures.small(fresh), new Mind.Saved(was.at(), was.memory(), Map.of("b", 9), was.left(), was.seed(), 4), null, null);
        assertEquals(new Mind.Saved(null, Map.of(), Map.of(), Map.of(), was.seed(), 4), e.save());
        e.tick(f("n", 1, "yes", false), NONE);
        assertEquals("a", e.at());
        assertEquals(0.0, e.get("m"));
        e.tick(f("yes", true), NONE);
        assertEquals(7.0, e.get("m"));
        assertEquals(new Mind.Saved(null, Map.of(), Map.of(), Map.of(), was.seed(), 4), e.save()); // nor is it written down
    }

    @Test
    void theClockMayBeSetTwiceAndWhileItRuns() {
        final Tree t = Creatures.small("'states': {'a': {'says': 'a', 'stays': true, 'go': [{'to': 'b', 'when': 'time_here > 5'}]}, 'b': {'says': 'b', 'stays': true, 'go': [{'to': 'a', 'when': 'n > 5'}]}}");
        final Mind e = Mind.load(t, new Mind.Saved("a", Map.of(), Map.of("b", 10), Map.of(), 1, 0), null, null);
        e.resumeAt(1000);
        e.resumeAt(1000);
        assertEquals(10, e.save().rests().get("b"));
        e.tick(f(), NONE);
        e.resumeAt(5000);
        assertEquals(5000, e.entered("a"));
        assertEquals(9, e.save().rests().get("b"));
    }

    @Test
    void statesMayLieDeep() {
        final StringBuilder s = new StringBuilder("'states': {");
        String name = "a";
        for (int i = 0; i < 14; i++) {
            s.append(i == 0 ? "" : ", ").append("'").append(name).append("': {'says': 's'").append(i < 13 ? ", 'start': '" + name + ".x'}" : ", 'stays': true, 'go': [{'to': 'b', 'when': 'yes'}]}");
            name += ".x";
        }
        final Mind e = new Mind(Creatures.small(s + ", 'b': {'says': 'b', 'stays': true, 'go': [{'to': 'a', 'when': 'n > 5'}]}}"), 1, null, null);
        e.tick(f(), NONE);
        assertEquals("a" + ".x".repeat(13), e.at());
    }

    // ---- files that could only have thrown later ----

    @Test
    void emptyListsOfValuesAreRefused() {
        final Vocabulary v = Vocabulary.shelf();
        assertThrows(Vocabulary.Refused.class, () -> v.with("d", "{\"format\": 1, \"facts\": {\"mood\": {\"says\": \"m\", \"gives\": \"one_of\", \"values\": [], \"settings\": {}}}}"));
        assertThrows(Vocabulary.Refused.class, () -> v.with("d", "{\"format\": 1, \"aspects\": {\"roads\": {\"says\": \"r\", \"is\": \"ways\"}}}"));
    }

    @Test
    void aMemoryBeginsAsItsKind() {
        for (final String wrong : List.of("'is': 'number', 'start': 'lots'", "'is': 'yesno', 'start': 1", "'is': 'creature', 'start': 'me'")) {
            final String text = ("{'format': 1, 'start': 'a', 'facts': {}, 'memory': {'m': {" + wrong + ", 'says': 'm'}}, 'states': {'a': {'says': 'a', 'stays': true}}}").replace('\'', '"');
            final List<String> errors = Checker.check("x", text, Creatures.vocabulary(), n -> null).errors();
            assertTrue(errors.stream().anyMatch(e -> e.startsWith("memory.m") && e.contains("\"start\" must be")), errors.toString());
        }
    }
}
