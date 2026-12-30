package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.core.Mind;
import dev.acemagex.instinct.core.Tree;
import dev.acemagex.instinct.core.json.Json;
import dev.acemagex.instinct.core.tune.Changes;
import dev.acemagex.instinct.core.tune.Desk;
import dev.acemagex.instinct.core.tune.Dial;
import dev.acemagex.instinct.core.tune.Dials;
import dev.acemagex.instinct.tool.Load;
import dev.acemagex.instinct.tool.Stories;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Numbers turned while a creature lives (suite/instinct/docs/tuning.md): one number of a text and nothing else, a mind that goes on, a log that plays again, and a dial for every number there is. */
class TuneTest {
    /** Waits in a for so many ticks, and is in b from then on. */
    private static final String WAITS = "{\n  \"format\": 1, \"start\": \"a\",\r\n  \"numbers\": { \"wait\": { \"value\": 20, \"says\": \"ticks it waits\" } },\n  \"facts\": {},\n"
            + "  \"memory\": { \"m\": { \"is\": \"number\", \"says\": \"m\" } },\n  \"states\": {\n    \"a\": { \"says\": \"a\", \"stays\": true, \"set\": { \"m\": \"7\" }, \"go\": [ { \"to\": \"b\", \"when\": \"time_here >= wait\" } ] },\n"
            + "    \"b\": { \"says\": \"b\", \"stays\": true, \"go\": [ { \"to\": \"a\", \"when\": \"time_here > 500 and m > 100\" } ] }\n  }\n}\n";
    private static final List<String> WAIT = List.of("numbers", "wait", "value");

    /** The pack's own creatures, which somebody will tune. */
    private static Path pack() {
        return DocsTest.docs().resolve("../../../minecraft/kubejs/data/faetouched/instinct").normalize();
    }

    @Test
    void onlyTheNumberIsWritten() {
        final String text = "\uFEFF{\r\n  \"a\": { \"b\": [ 1, -2.50 ] },\t\"numbers\": {\"b\": 1},\r\n  \"b\": 1e3 }";
        assertEquals(text.replace("-2.50", "3.5"), Json.put(text, List.of("a", "b", "[2]"), 3.5));
        assertEquals(text.replace("1e3", "4"), Json.put(text, List.of("b"), 4));
        assertEquals(null, Json.number(text, List.of("a", "c")));
    }

    @Test
    void aMindGoesOnByTheNewNumber() {
        final Tree tree = tree(WAITS);
        final Mind m = new Mind(tree, 1, null, null);
        for (int t = 1; t <= 10; t++) m.tick(Map.of(), MindTest.NONE);
        m.tune(tree(Json.put(WAITS, WAIT, 12)));
        assertEquals("a", m.at());
        assertEquals(7.0, m.get("m"));
        int t = 10;
        while (m.at().equals("a") && t < 40) {
            m.tick(Map.of(), MindTest.NONE);
            t++;
        }
        assertEquals(13, t, "it counts on from where it was, and does not begin anew");
    }

    @Test
    void aLogWithATurnedNumberPlaysAgain(@TempDir final Path tmp) throws Exception {
        Files.writeString(tmp.resolve("x.tree.json"), WAITS);
        final Tree tree = Load.tree(tmp.resolve("x.tree.json"), List.of());
        final Stories.Recorder rec = new Stories.Recorder(tree, "x.tree.json", 1);
        final Mind m = new Mind(tree, 1, null, rec.lines::add);
        for (int t = 1; t <= 30; t++) {
            if (t == 5) {
                rec.lines.add("t=5 " + Stories.tuned("x.tree.json", WAIT, 20, 12, "Somebody"));
                rec.lines.add("t=5 " + Stories.tuned("instinct_test:instinct/its.group.json", List.of("between"), 1, 2, "Somebody"));
                m.tune(tree(Json.put(WAITS, WAIT, 12)));
            }
            m.tick(Map.of(), MindTest.NONE);
            rec.tick(t, Map.of(), Map.of());
        }
        rec.lines.add("t=30 end");
        final Path log = Files.writeString(tmp.resolve("log.txt"), String.join("\n", rec.lines));
        final Stories.Again again = Stories.again(log, Integer.MAX_VALUE, List.of());
        assertTrue(again.told().size() >= 2);
        assertEquals(again.told(), again.got());
        // without that line it would have gone later
        final Path without = Files.writeString(tmp.resolve("other.txt"), String.join("\n", rec.lines.stream().filter(l -> !l.contains(" tuned ")).toList()));
        assertFalse(Stories.again(without, Integer.MAX_VALUE, List.of()).same());
    }

    @Test
    void whatIsSwitchedOffIsNotEntered(@TempDir final Path tmp) throws Exception {
        Files.writeString(tmp.resolve("x.tree.json"), WAITS);
        final Tree tree = Load.tree(tmp.resolve("x.tree.json"), List.of());
        final Stories.Recorder rec = new Stories.Recorder(tree, "x.tree.json", 1);
        final Mind m = new Mind(tree, 1, null, rec.lines::add);
        for (int t = 1; t <= 60; t++) {
            if (t == 5) {
                rec.lines.add("t=5 " + Stories.switched(List.of("b"), "Somebody"));
                m.tune(tree.without(Set.of("b")));
            }
            if (t == 40) {
                rec.lines.add("t=40 " + Stories.sent("b", "Somebody"));
                m.send("b");
            }
            m.tick(Map.of(), MindTest.NONE);
            assertEquals(t < 40 ? "a" : "b", m.at(), "at " + t);
            rec.tick(t, Map.of(), Map.of());
        }
        rec.lines.add("t=60 end");
        final Stories.Again again = Stories.again(Files.writeString(tmp.resolve("log.txt"), String.join("\n", rec.lines)), Integer.MAX_VALUE, List.of());
        assertEquals(3, again.told().size(), "it begins, is refused once, and is sent");
        assertEquals(again.told(), again.got());
    }

    /** A state that ends must lead somewhere: what alone it can lead to is entered although it is switched off, and the desk says so. */
    @Test
    void whatHasNowhereElseToGoGoesThereAllTheSame() throws Exception {
        final Path p = pack().resolve("leshy.tree.json");
        final Tree tree = Load.tree(p, List.of());
        final Desk desk = Desk.of("x", tree, List.of());
        final Desk.Does start = desk.does().stream().filter(d -> d.id().equals(tree.start)).findFirst().orElseThrow();
        assertTrue(start.still().contains("its start"));
        final Mind m = new Mind(tree.without(tree.switches()), 1, null, null);
        for (int t = 1; t <= 50; t++) m.tick(Map.of(), MindTest.NONE);
        assertTrue(Tree.line(m.at()).contains(tree.start), "it is in " + m.at());
        assertEquals(tree.switches().size(), desk.does().size(), "each state, door and choice can be switched");
        assertEquals(desk, Desk.read(desk.write()));
    }

    /** Of several that a state may end in, one that is switched off is entered once the other rests, and the desk says that it may be. */
    @Test
    void aStateThatEndsInOneOfSeveralNeverStandsStill() {
        final String back = "{ 'says': 'x', 'stays': true, REST 'go': [ { 'to': 'z', 'when': 'time_here >= 2' } ] }";
        final Tree tree = Creatures.small("{ 'format': 1, 'start': 'z', 'numbers': {}, 'facts': {}, 'memory': {}, 'states': { 'z': { 'says': 'x', 'stays': true, 'go': [ { 'to': 'a', 'when': 'time_here >= 2' } ] },"
                + " 'a': { 'says': 'x', 'start': [ { 'pick': 'best', 'of': [ { 'to': 'a.b', 'score': 2 }, { 'to': 'a.c', 'score': 1 } ] } ] }, 'a.b': " + back.replace("REST", "") + ", 'a.c': " + back.replace("REST", "'rest': 1000,") + " } }");
        final Desk desk = Desk.of("x", tree, List.of());
        for (final String n : List.of("a.b", "a.c")) assertEquals(List.of("a"), desk.does().stream().filter(d -> d.id().equals(n)).findFirst().orElseThrow().still());
        final Mind m = new Mind(tree.without(java.util.Set.of("a.b")), 1, null, null);
        final List<String> in = new ArrayList<>();
        for (int t = 0; t < 20; t++) {
            m.tick(Map.of(), MindTest.NONE);
            if (in.isEmpty() || !in.get(in.size() - 1).equals(m.at())) in.add(m.at());
        }
        assertEquals(List.of("z", "a.c", "z", "a.b"), in.subList(0, 4), "the first time the other is free, then it rests, and it must be somewhere");
    }

    private static Tree tree(final String text) {
        return Creatures.check("x.tree.json", text).tree();
    }

    /** Whoever adds a number to a file finds it in the game: but for a few that are not for turning, each is a dial, and of the tree's own each has a topic and ends that hold its value. */
    @Test
    void everyNumberOfThePacksCreaturesCanBeTurned() throws Exception {
        final List<String> without = new ArrayList<>();
        int trees = 0;
        try (DirectoryStream<Path> d = Files.newDirectoryStream(pack(), "*.json")) {
            for (final Path p : d) {
                final String name = p.getFileName().toString();
                final String text = Load.text(p);
                final String kind = name.replaceFirst("\\.json$", "").replaceFirst("^.*\\.", "");
                if (kind.equals("declares")) continue;
                final List<Dial> dials;
                if (kind.equals("tree")) {
                    trees++;
                    final Tree tree = Load.tree(p, List.of());
                    dials = Dials.tree(name, tree, text);
                    assertEquals(tree.numbers.size(), dials.stream().filter(x -> x.place().get(0).equals("numbers")).count());
                    final Desk desk = Desk.of("x", tree, dials);
                    assertEquals(dials.size(), desk.dials().size());
                    assertEquals(desk, Desk.read(desk.write()));
                    for (final Dial x : dials) assertTrue(!x.place().get(0).equals("numbers") || !x.uses().isEmpty(), () -> x.name() + " is used nowhere");
                } else {
                    dials = Dials.file(name, kind, text);
                    final List<List<String>> known = dials.stream().map(Dial::place).toList();
                    numbers(Json.parse(text), new ArrayList<>(), at -> {
                        final String s = String.join(".", at);
                        final boolean fixed = s.equals("format") || s.startsWith("boxes.") || s.startsWith("front.") || s.matches("clips\\.[^.]+\\.(ticks|marks\\..*)") || s.startsWith("paces.") && Json.number(text, at) == 0;
                        if (!fixed && !known.contains(at)) without.add(name + " " + s);
                    });
                }
                for (final Dial x : dials) {
                    assertEquals(x.value(), Json.number(text, x.place()), x.key().toString());
                    assertTrue(x.least() <= x.value() && x.value() <= x.most() && x.step() > 0, () -> x + " has ends that leave its own value out");
                    assertEquals(x.value(), x.at(x.share(x.value())), Math.max(x.step() / 2, 1e-9), x.key() + ": the slider can't stand near its value");
                }
            }
        }
        assertEquals(List.of(), without, "numbers that nobody could turn: give them an entry in dials.json");
        assertTrue(trees >= 2);
    }

    @Test
    void aNumberKnowsItsRingAndWhatItIsHeldAgainst() throws Exception {
        final Path p = pack().resolve("leshy.tree.json");
        final Map<String, Dial> by = new java.util.HashMap<>();
        for (final Dial d : Dials.tree("x", Load.tree(p, List.of()), Load.text(p))) by.put(d.name(), d);
        assertEquals(Dial.ROUND, by.get("sense_range").ring());
        assertEquals(Dial.BEHIND, by.get("sneak_behind").ring());
        assertEquals(Dial.HOME, by.get("area_radius").ring());
        assertEquals(Dial.ROUND, by.get("gore_range").ring());
        assertEquals("", by.get("wall_height").ring());
        assertEquals(List.of("gap"), by.get("gore_range").against(), "a speed in the same comparison is nothing to lay on its slider");
        assertEquals(List.of("home_gap"), by.get("area_radius").against());
    }

    private interface At {
        void take(List<String> place);
    }

    private static void numbers(final Object of, final List<String> place, final At to) {
        if (of instanceof Double) to.take(List.copyOf(place));
        final Map<String, Object> in = new java.util.LinkedHashMap<>();
        if (of instanceof Json.Obj o) in.putAll(o);
        if (of instanceof List<?> l) for (int i = 0; i < l.size(); i++) in.put("[" + (i + 1) + "]", l.get(i));
        in.forEach((k, v) -> {
            final List<String> next = new ArrayList<>(place);
            next.add(k);
            numbers(v, next, to);
        });
    }

    @Test
    void whatIsSetBackIsNoChange() {
        final Dial.Key k = new Dial.Key("x", WAIT);
        final Changes c = Changes.NONE.with(k, 20, 12, "one").with(k, 20, 15, "other");
        assertEquals(Map.of(k, new Changes.Change(20, 15, "other")), c.all());
        assertEquals(Json.put(WAITS, WAIT, 15), c.over("x", WAITS));
        assertEquals(WAITS, c.over("y", WAITS));
        assertEquals(Map.of(), c.with(k, 20, 20, "one").all());
    }

    /** An area's land is kept in memory, and one slip of a slider must not ask for all of it. */
    @Test
    void anAreaHasItsMost() throws Exception {
        final Path p = pack().resolve("hound.tree.json");
        final Tree tree = Load.tree(p, List.of());
        final var r = dev.acemagex.instinct.core.Checker.check("hound.tree.json", Json.put(Load.text(p), List.of("numbers", "area_radius", "value"), 5000), tree.vocabulary, n -> Files.isRegularFile(pack().resolve(n)) ? Load.text(pack().resolve(n)) : null);
        assertTrue(r.errors().stream().anyMatch(e -> e.contains("area.radius")), r.errors()::toString);
    }

    /** How long one turn takes the checker: it is done in a server tick. Told, not asserted: a computer may be busy. */
    @Test
    void whatATurnTakes() throws Exception {
        final Path p = pack().resolve("leshy.tree.json");
        final Tree tree = Load.tree(p, List.of());
        final String text = Load.text(p);
        final Dial first = Dials.tree("leshy.tree.json", tree, text).get(0);
        long best = Long.MAX_VALUE;
        for (int i = 0; i < 200; i++) {
            final long from = System.nanoTime();
            final var r = dev.acemagex.instinct.core.Checker.check("leshy.tree.json", Json.put(text, first.place(), first.value()), tree.vocabulary, n -> Files.isRegularFile(pack().resolve(n)) ? Load.text(pack().resolve(n)) : null);
            best = Math.min(best, System.nanoTime() - from);
            assertEquals(List.of(), r.errors());
        }
        System.out.println("one number of the Leshy's tree turned: " + best / 1000 + " us at best");
    }
}
