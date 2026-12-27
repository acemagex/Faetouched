package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.core.Expr;
import dev.acemagex.instinct.core.Mind;
import dev.acemagex.instinct.core.Tree;
import dev.acemagex.instinct.core.json.Json;
import dev.acemagex.instinct.core.show.Choices;
import dev.acemagex.instinct.core.show.Reading;
import dev.acemagex.instinct.core.show.Sheet;
import dev.acemagex.instinct.core.show.Shot;
import dev.acemagex.instinct.core.show.Stack;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

/** The debug view's own half that needs no game: what is told of a mind is right, comes over whole, and is told without asking it anything. */
class ShowTest {
    private static final int TICKS = 6000;

    /** A world whose every answer hangs on how often it was asked before, as the game's senses remember what they read. */
    private static final class Moody implements Mind.Source {
        final Tree tree;
        final Random chance;
        int asked;

        Moody(final Tree tree, final long seed) {
            this.tree = tree;
            chance = new Random(seed);
        }

        @Override
        public Object read(final String fact) {
            asked++;
            final Expr.Kind kind = tree.names.get(fact);
            final boolean nobody = chance.nextInt(8) == 0;
            return switch (kind.is()) {
                case "number" -> {
                    final double[] r = kind.range() == null ? new double[] {0, 1} : kind.range();
                    yield r[0] + chance.nextDouble() * (r[1] - r[0]);
                }
                case "yesno" -> chance.nextInt(4) == 0;
                case "one_of" -> kind.values().get(chance.nextInt(kind.values().size()));
                case "place" -> nobody ? null : "1.5,64,-3.25";
                default -> nobody ? null : "00000000-0000-0001-0000-000000000002";
            };
        }
    }

    /** Runs a creature for a while, its tasks ending as they do by themselves, and gives its log; {@code after} is done after every tick. */
    private static List<String> run(final Tree tree, final long seed, final Consumer<Mind> after) {
        final List<String> log = new ArrayList<>();
        final Mind e = new Mind(tree, seed, null, log::add);
        final Moody world = new Moody(tree, seed);
        e.readFrom(world);
        for (int i = 0; i < TICKS; i++) {
            e.tick(Map.of(), Mind.Tells.NONE);
            after.accept(e);
        }
        log.add("asked " + world.asked + " times");
        return log;
    }

    /** All that a look tells of a mind, as one who watches gets it every few ticks. */
    private static final class Watcher implements Consumer<Mind> {
        final Sheet sheet;
        Shot before = Shot.NONE;
        Shot there = Shot.NONE;
        int looks;

        Watcher(final Tree tree) {
            sheet = Sheet.of(tree);
        }

        @Override
        public void accept(final Mind e) {
            e.watched(true);
            if (e.t() % 4 != 0) return;
            final Shot now = look(e, sheet, before);
            final byte[] news = now.since(before);
            if (news == null) assertEquals(before, now);
            else {
                try {
                    there = there.then(news);
                } catch (final IOException ex) {
                    throw new AssertionError(ex);
                }
            }
            assertEquals(now, there, "what came over is not what was sent");
            before = now;
            looks++;
        }
    }

    private static Shot look(final Mind e, final Sheet sheet, final Shot before) {
        return before.with(Shot.Part.NOW, Reading.now(e, e.t() + 1000L, null, before.now())).with(Shot.Part.VALUES, Reading.values(e, sheet, 7))
                .with(Shot.Part.CLOCKS, Reading.clocks(e, sheet)).with(Shot.Part.CHANGES, Reading.changes(e));
    }

    @Test
    void aCreatureThatIsWatchedDoesWhatItDoesUnwatched() {
        for (final String name : List.of("leshy.tree.json", "wisp.tree.json")) {
            final Tree tree = Creatures.tree(name);
            for (long seed = 1; seed <= 3; seed++) {
                final List<String> alone = run(tree, seed, e -> { });
                final Watcher w = new Watcher(tree);
                assertEquals(alone, run(tree, seed, w), name);
                assertTrue(alone.size() > 50 && w.looks > 1000, name + " did too little to tell: " + alone.size());
                // the control: one fact asked for as a door does it, once, and all that follows is another life
                final String fact = w.sheet.names().get(0);
                assertNotEquals(alone, run(tree, seed, e -> {
                    if (e.t() == 100) for (final String n : w.sheet.names()) e.get(n);
                }), name + ": a read of " + fact + " and the others changed nothing, so this test can't tell");
            }
        }
    }

    @Test
    void theOutlineComesOverWhole() throws IOException {
        for (final String name : List.of("leshy.tree.json", "wisp.tree.json")) {
            final Sheet s = Sheet.of(Creatures.tree(name));
            assertEquals(s, Sheet.read(s.write()));
        }
        // a comparison of a comparison needs its brackets to be read again
        final Sheet s = Sheet.of(Creatures.small("'states': {'a': {'says': 'a', 'stays': true, 'go': [{'to': 'b', 'when': '(n < 3) == yes and yes != (n >= 4)'}]}, 'b': {'says': 'b', 'most': 5, 'otherwise': 'a'}}"));
        assertEquals(s, Sheet.read(s.write()));
    }

    private static final Choices.Words WORDS = new Choices.Words() {
        @Override
        public String say(final String key, final Object... with) {
            return key + List.of(with);
        }

        @Override
        public String who(final String id) {
            return "someone";
        }
    };

    /** The panel and the engine must agree: after a tick in which it stayed where it is, no door that opens by its condition alone stands open. */
    @Test
    void noDoorIsShownOpenThatTheMindFoundShut() {
        for (final String name : List.of("leshy.tree.json", "wisp.tree.json")) {
            final Tree tree = Creatures.tree(name);
            final Sheet sheet = Sheet.of(tree);
            final int[] seen = new int[3];
            final String[] was = new String[1];
            final List<String> wrong = new ArrayList<>();
            run(tree, 5, e -> {
                final List<String> recent = e.recent();
                final String last = recent.get(recent.size() - 1);
                final boolean stayed = last.equals(was[0]);
                was[0] = last;
                if (!stayed) return;
                final List<Choices.Line> lines = Choices.of(sheet, look(e, sheet, Shot.NONE), e.t(), WORDS);
                for (final Choices.Line l : lines) {
                    if (l.is() == Choices.Is.SHUT) seen[0]++;
                    if (l.is() == Choices.Is.BARRED) seen[1]++;
                    if (l.is() == Choices.Is.OPEN && wrong.size() < 5) wrong.add("t=" + e.t() + " in " + e.at() + ": " + l.text());
                }
                seen[2]++;
            });
            assertEquals(List.of(), wrong);
            assertTrue(seen[0] > 1000 && seen[2] > 500, name + ": too few doors were looked at");
        }
    }

    /** The control to that: the values of a tick later than those the mind saw do open doors. */
    @Test
    void aDoorWhoseConditionHoldsIsShownOpen() {
        final Tree tree = Creatures.small(SourceTest.LAZY);
        final Sheet sheet = Sheet.of(tree);
        final Mind e = new Mind(tree, 1, null, null);
        e.tick(Map.of("n", 1.0, "yes", true), Mind.Tells.NONE);
        e.tick(Map.of("n", 1.0, "yes", true), Mind.Tells.NONE);
        assertEquals("a", e.at());
        Shot s = look(e, sheet, Shot.NONE);
        assertEquals("→ b: yes (yes) and n (1?) > 2", door(sheet, s, e.t()).text().replace("yes (yes?)", "yes (yes)"));
        assertEquals(Choices.Is.SHUT, door(sheet, s, e.t()).is());
        s = s.with(Shot.Part.VALUES, new Shot.Values(7, List.of(3.0, true, 0.0), List.of(Shot.FRESH, 1, Shot.NEVER)));
        assertEquals("→ b: yes (~yes) and n (3) > 2", door(sheet, s, e.t()).text());
        assertEquals(Choices.Is.OPEN, door(sheet, s, e.t()).is());
        s = s.with(Shot.Part.CLOCKS, new Shot.Clocks(Map.of("a", 1), Map.of(), Map.of("b", e.t() + 30)));
        assertEquals(Choices.Is.BARRED, door(sheet, s, e.t()).is());
        assertTrue(door(sheet, s, e.t()).text().endsWith("; instinct.show.rests[b, 30]"), door(sheet, s, e.t()).text());
    }

    private static Choices.Line door(final Sheet sheet, final Shot s, final int t) {
        return Choices.of(sheet, s, t, WORDS).stream().filter(l -> l.to() != null).findFirst().orElseThrow();
    }

    @Test
    void whatALookHoldsComesOverAndOnlyWhatChangedIsSent() throws IOException {
        final List<Shot.Point> way = new ArrayList<>();
        for (int i = 0; i < 64; i++) way.add(new Shot.Point(i * 3.3, 64, -i));
        final Shot a = Shot.NONE.with(Shot.Part.NOW, new Shot.Now("hunt.sprint", 40, 123456789012L, "gap (4) < 5", null))
                .with(Shot.Part.SIGHT, new Shot.Sight(List.of(new Shot.Eye(32, 12, 6, 48)), 17, new Shot.Point(1, 2, 3), new Shot.Land(new Shot.Point(1, 2, 3), 64, 8, Double.NaN)))
                .with(Shot.Part.PACK, List.of(new Shot.Mate(5, true, "none", null, Shot.STRIKES), new Shot.Mate(6, false, "flank", new Shot.Point(-30000000, 5, 9), Shot.NO_TURN)))
                .with(Shot.Part.ROUTE, List.of(new Shot.Track(Shot.BY_GAME, way, 3, new Shot.Point(9, 9, 9), false, "")));
        assertEquals(a, Shot.NONE.then(a.since(Shot.NONE)));
        assertNull(a.since(a));
        // a step along the way tells the step, not the way again
        final Shot b = a.with(Shot.Part.ROUTE, List.of(new Shot.Track(Shot.BY_GAME, way, 4, new Shot.Point(9, 9, 9), false, "")));
        assertTrue(b.since(a).length < 40, "" + b.since(a).length);
        assertEquals(b, a.then(b.since(a)));
        assertSame(a.sight(), a.then(b.since(a)).sight());
        final Shot c = b.with(Shot.Part.PACK, null);
        assertEquals(c, b.then(c.since(b)));
        // a part of a later version is passed over
        final byte[] news = c.since(b);
        final byte[] more = new byte[news.length + 5];
        more[0] = 99;
        more[2] = 2;
        System.arraycopy(news, 0, more, 5, news.length);
        assertEquals(c, b.then(more));
    }

    /** Each text the drawing asks for is in the language file, and the other way round. */
    @Test
    void everyLayerHasItsWords() {
        final Map<?, ?> lang = (Map<?, ?>) Json.parse(new String(bytes("/assets/instinct/lang/en_us.json"), java.nio.charset.StandardCharsets.UTF_8));
        for (final var l : dev.acemagex.instinct.core.show.Layer.values()) assertTrue(lang.containsKey("instinct.show.layer." + l.word()), l.word());
        final List<String> ends = new ArrayList<>(List.of("looking", "stopped", "broken"));
        for (final var w : dev.acemagex.instinct.way.Route.Why.values()) ends.add(w.name().toLowerCase(java.util.Locale.ROOT));
        for (final String w : ends) assertTrue(lang.containsKey("instinct.show.why." + w), w);
        for (final String w : List.of("searched", "places", "places.one", "ticks", "ticks.one", "told")) assertTrue(lang.containsKey("instinct.show." + w), w);
    }

    /** As the server sends it: so many places more with each look, and once there are too many, every second of all. */
    @Test
    void aLongSearchComesOverPieceByPiece() throws IOException {
        final int[] all = new Random(3).ints(20000).toArray();
        Shot sent = Shot.NONE;
        Shot there = Shot.NONE;
        int bytes = 0;
        int most = 0;
        for (int looked = 700, step = 1, had = 0; had * step < 20000 && looked <= 20000 + 700 * 60; looked += 700) {
            final int seen = Math.min(20000, looked);
            while (Math.ceilDiv(seen, step) > 4096) {
                step *= 2;
                had = Math.ceilDiv(had, 2);
            }
            had = Math.min(Math.ceilDiv(seen, step), had + 512);
            final int[] at = new int[had];
            for (int i = 0; i < had; i++) at[i] = all[i * step];
            final Shot now = sent.with(Shot.Part.SEARCH, new Shot.Search(5, new Shot.Places(-3, 320, 9, true, step, at), seen, seen * 2, looked / 700, "looking", false));
            final byte[] news = now.since(sent);
            if (news == null) break;
            there = there.then(news);
            assertEquals(now, there);
            bytes += news.length;
            most = Math.max(most, news.length);
            sent = now;
        }
        assertEquals(20000 / 8, sent.search().at().at().length); // 4096 are not enough until every eighth is
        assertTrue(most <= 512 * 4 + 100, "one look sent " + most + " bytes");
        assertTrue(bytes < 36_000, "all of them took " + bytes + " bytes");
        // a turn that came upon nothing new leaves them the very same, so that nobody lays them out again
        final Shot waits = sent.with(Shot.Part.SEARCH, new Shot.Search(5, sent.search().at(), 20000, 9, 99, "looking", false));
        assertSame(there.search().at(), there.then(waits.since(sent)).search().at());
        // another search follows on none, though its first places are the same
        final Shot next = sent.with(Shot.Part.SEARCH, new Shot.Search(6, new Shot.Places(-3, 320, 9, true, 8, new int[] {all[0], all[8]}), 16, 1, 1, "none", true));
        assertEquals(next, there.then(next.since(sent)));
        // and where the same one came to say something else, that is what is told
        final Shot odd = next.with(Shot.Part.SEARCH, new Shot.Search(6, new Shot.Places(-3, 320, 9, true, 8, new int[] {all[0], all[9], all[8]}), 24, 1, 1, "none", true));
        assertEquals(odd, next.then(odd.since(next)));
        final Shot ground = next.with(Shot.Part.GROUND, new Shot.Ground(new Shot.Places(1, 2, 3, false, 1, new int[] {7, -8}), new Shot.Places(1, 2, 3, false, 1, new int[0])));
        assertEquals(ground, next.then(ground.since(next)));
        assertNull(ground.since(ground.with(Shot.Part.GROUND, new Shot.Ground(new Shot.Places(1, 2, 3, false, 1, new int[] {7, -8}), new Shot.Places(1, 2, 3, false, 1, new int[0])))));
    }

    private static byte[] bytes(final String name) {
        try (InputStream in = ShowTest.class.getResourceAsStream(name)) {
            return in.readAllBytes();
        } catch (final IOException ex) {
            throw new AssertionError(ex);
        }
    }

    /** Three over one another go up in turn, clear of all before them; one beside them stays; and none goes farther than it may. */
    @Test
    void labelsKeepClear() {
        final List<Stack.Box> out = new ArrayList<>();
        for (final Stack.Box b : List.of(new Stack.Box(0, 100, 50, 10), new Stack.Box(40, 95, 50, 10), new Stack.Box(45, 104, 50, 20), new Stack.Box(200, 100, 50, 10))) out.add(Stack.up(b, out, 36));
        assertEquals(List.of(100.0, 89.0, 68.0, 100.0), out.stream().map(Stack.Box::y).toList());
        assertEquals(List.of(0.0, 40.0, 45.0, 200.0), out.stream().map(Stack.Box::x).toList());
        assertNull(Stack.up(new Stack.Box(45, 104, 50, 20), out.subList(0, 2), 35));
    }

    /** One that would leave the screen, or lie under a minimap in its upper right corner or the panel in its upper left one, moves aside; one beneath them may come to the edge. */
    @Test
    void labelsKeepOffTheMinimapAndThePanel() {
        final Stack.Corners by = new Stack.Corners(400, 90, 50, 100, 120);
        assertEquals(new Stack.Box(240, 20, 60, 10), Stack.beside(new Stack.Box(270, 20, 60, 10), by));
        assertEquals(new Stack.Box(270, 130, 60, 10), Stack.beside(new Stack.Box(270, 130, 60, 10), by));
        assertEquals(new Stack.Box(340, 130, 60, 10), Stack.beside(new Stack.Box(380, 130, 60, 10), by));
        assertEquals(new Stack.Box(110, 20, 60, 10), Stack.beside(new Stack.Box(110, 20, 60, 10), by));
        assertEquals(new Stack.Box(90, 20, 60, 10), Stack.beside(new Stack.Box(70, 20, 60, 10), by));
        assertEquals(new Stack.Box(70, 60, 60, 10), Stack.beside(new Stack.Box(70, 60, 60, 10), by));
        assertEquals(new Stack.Box(0, 60, 60, 10), Stack.beside(new Stack.Box(-20, 60, 60, 10), by));
        assertEquals(new Stack.Box(90, 20, 250, 10), Stack.beside(new Stack.Box(70, 20, 250, 10), by)); // no room between them
    }
}
