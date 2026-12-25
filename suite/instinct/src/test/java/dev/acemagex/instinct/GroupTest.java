package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.core.group.Group;
import dev.acemagex.instinct.core.group.Looks;
import dev.acemagex.instinct.core.group.Pack;
import dev.acemagex.instinct.core.group.Turns;
import dev.acemagex.instinct.core.json.Json;
import dev.acemagex.instinct.tool.Main;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

/** Creatures that hunt together, with no game: the file's faults, whose turn it is, the parts, and whole made-up fights. */
class GroupTest {
    private static final String WARDEN = "examplemod:warden";
    private static final String HOUND = "examplemod:hound";
    private static final String HOUNDS_BODY = "{\"clips\": {\"bite\": {\"ticks\": 20, \"marks\": {\"snap\": 12}}}}";
    private static final Pack.Land OPEN = land(at -> true);

    /** Land where one can stand on these spots, and get to each of them. */
    private static Pack.Land land(final Predicate<Pack.Spot> open) {
        return new Pack.Land() {
            @Override
            public boolean stands(final Pack.Spot at) {
                return open.test(at);
            }

            @Override
            public boolean stands(final UUID who, final Pack.Spot at) {
                return open.test(at);
            }

            @Override
            public boolean reaches(final UUID who, final Pack.Spot at) {
                return true;
            }
        };
    }

    /** The page's own example, so that what it shows is what is tested. */
    private static String text() {
        final List<String> b = DocsTest.blocks("data-formats.md", "instinct_group");
        assertEquals(1, b.size());
        return b.get(0);
    }

    private static String body(final String name) {
        return switch (name) {
            case "warden.body.json" -> DocsTest.blocks("data-formats.md", "instinct_body").get(0);
            case "hound.body.json" -> HOUNDS_BODY;
            case "bare.body.json" -> "{\"clips\": {}}";
            case "late.body.json" -> HOUNDS_BODY.replace("12", "21");
            default -> null;
        };
    }

    private static Group group() {
        final Group.Result r = Group.check(text(), GroupTest::body);
        assertEquals(List.of(), r.errors());
        return r.group();
    }

    private static Json.Obj in(final Json.Obj o, final String... path) {
        Json.Obj at = o;
        for (final String k : path) at = (Json.Obj) at.get(k);
        return at;
    }

    // ---- the file ----

    @TestFactory
    List<DynamicTest> eachFaultIsNamedWithItsPlace() {
        final Map<String, Consumer<Json.Obj>> spoil = new LinkedHashMap<>();
        spoil.put("the file: there is no \"weigth\" here", g -> g.put("weigth", 1.0));
        spoil.put("format: must be 1", g -> g.put("format", 2.0));
        spoil.put("says: is missing", g -> g.remove("says"));
        spoil.put("leads: \"examplemod:wardn\" is not among the members: did you mean \"examplemod:warden\"?", g -> g.put("leads", "examplemod:wardn"));
        spoil.put("members: needs one at least", g -> {
            g.put("members", new Json.Obj());
            g.remove("leads");
        });
        spoil.put("members." + HOUND + ".body: there is no dog.body.json beside it", g -> in(g, "members", HOUND).put("body", "dog.body.json"));
        spoil.put("members." + HOUND + ".attacks.bite.clip: the body has no clip \"bit\": did you mean \"bite\"?", g -> in(g, "members", HOUND, "attacks", "bite").put("clip", "bit"));
        spoil.put("members." + HOUND + ".attacks.bite.at: the clip \"bite\" has no mark \"snip\": did you mean \"snap\"?", g -> in(g, "members", HOUND, "attacks", "bite").put("at", "snip"));
        spoil.put("members." + HOUND + ".attacks.bite.weight: never fits: the room is 8", g -> in(g, "members", HOUND, "attacks", "bite").put("weight", 9.0));
        spoil.put("members." + HOUND + ".attacks.bite.sound: must be an ID", g -> in(g, "members", HOUND, "attacks", "bite").put("sound", "a growl"));
        spoil.put("room.angry: is less than \"calm\"", g -> in(g, "room").put("angry", 7.0));
        spoil.put("room: \"angry\" and \"angry_below\" go together", g -> in(g, "room").remove("angry_below"));
        spoil.put("between: must be a whole number", g -> g.put("between", 9.5));
        spoil.put("pause: must be [least, most]", g -> g.put("pause", List.of(60.0, 40.0)));
        spoil.put("pause: is shorter than \"between\"", g -> g.put("pause", List.of(5.0, 40.0)));
        spoil.put("openings: there is no \"asleep\" here", g -> in(g, "openings").put("asleep", 1.0));
        spoil.put("places.outer: must be further off than \"off\"", g -> in(g, "places").put("outer", 5.0));
        spoil.put("parts: there is no \"drives\" here: did you mean \"drive\"?", g -> in(g, "parts").put("drives", new Json.Obj()));
        spoil.put("parts.feint.off: must be nearer than the places", g -> in(g, "parts", "feint").put("off", 5.0));
        spoil.put("disorder: is missing", g -> g.remove("disorder"));
        spoil.put("calls.answer_after: must be [least, most]", g -> in(g, "calls").remove("answer_after"));
        spoil.put("pause: is shorter than \"between\": nobody", g -> g.put("pause", List.of(0.0, 0.0)));
        spoil.put("pause: must be [least, most], two whole numbers of ticks, 12000 at most", g -> g.put("pause", List.of(40.0, 20000.0)));
        spoil.put("room.calm: must be a number", g -> in(g, "room").put("calm", "large"));
        spoil.put("room.angry: must be a number", g -> in(g, "room").put("angry", "larger"));
        spoil.put("together: is missing", g -> g.remove("together"));
        spoil.put("calls.heard: must be a number", g -> in(g, "calls").put("heard", 0.0));
        spoil.put("places: is missing", g -> g.remove("places"));
        spoil.put("members." + HOUND + ": must be an object", g -> in(g, "members").put(HOUND, 4.0));
        spoil.put("members." + HOUND + ".body: is missing", g -> in(g, "members", HOUND).remove("body"));
        spoil.put("members." + HOUND + ".attacks.bite.clip: the body has no clip \"bite\"", g -> in(g, "members", HOUND).put("body", "bare.body.json"));
        spoil.put("members." + HOUND + ".attacks.bite.at: the mark \"snap\" of \"bite\" must be a whole tick within the clip", g -> in(g, "members", HOUND).put("body", "late.body.json"));
        spoil.put("parts.cut_off.ahead: must be a block at least", g -> in(g, "parts", "cut_off").put("ahead", 5.5));
        spoil.put("parts.cut_off.most: must be a number from 0 to 1", g -> in(g, "parts", "cut_off").put("most", 2.0));
        final List<DynamicTest> out = new ArrayList<>();
        spoil.forEach((want, how) -> out.add(DynamicTest.dynamicTest(want, () -> {
            final Json.Obj g = (Json.Obj) Json.parse(text());
            how.accept(g);
            final Group.Result r = Group.check(Json.write(g), GroupTest::body);
            assertNull(r.group());
            assertEquals(1, r.errors().size(), r.errors().toString());
            assertTrue(r.errors().get(0).startsWith(want), r.errors().get(0));
        })));
        return out;
    }

    @Test
    void aFileThatIsNoGroupIsRefusedInWords() {
        assertTrue(Group.check("{", GroupTest::body).errors().get(0).startsWith("the file: not JSON: line 1"));
        assertTrue(Group.check("[]", GroupTest::body).errors().get(0).startsWith("the file: must be an object"));
        assertTrue(Group.check(text().replace("\"between\"", "\"keep_part\": 5, \"between\""), GroupTest::body).errors().get(0).contains("\"keep_part\" is written twice"));
    }

    @Test
    void theCommandLineChecksIt(@TempDir final Path tmp) throws Exception {
        Files.writeString(tmp.resolve("warden.body.json"), body("warden.body.json"));
        Files.writeString(tmp.resolve("hunt.group.json"), text());
        assertTrue(said(1, tmp).contains("there is no hound.body.json beside it"));
        Files.writeString(tmp.resolve("hound.body.json"), HOUNDS_BODY);
        assertTrue(said(0, tmp).contains("good: 2 kinds of member"));
    }

    private static String said(final int exit, final Path folder) {
        final ByteArrayOutputStream to = new ByteArrayOutputStream();
        assertEquals(exit, Main.run(new String[] {"check", folder.resolve("hunt.group.json").toString()}, new PrintStream(to, true, StandardCharsets.UTF_8)));
        return to.toString(StandardCharsets.UTF_8);
    }

    // ---- whose turn it is ----

    private static UUID id(final int n) {
        return new UUID(0, n);
    }

    private static final Group.Attack BITE = new Group.Attack(4, 12, 0, null);
    private static final Group.Attack GORE = new Group.Attack(Group.ALL, 18, 0, null);

    private static void wish(final Turns t, final int who, final Group.Attack a, final double score, final double gap) {
        t.wish(new Turns.Wish(id(who), a, group(), 8, score, gap));
    }

    @Test
    void theBestOpeningGoesFirstAndThenTheNearer() {
        final Turns t = new Turns(() -> 0);
        wish(t, 1, BITE, 2, 3);
        wish(t, 2, BITE, 3, 9);
        wish(t, 3, BITE, 3, 5);
        t.tick(0);
        assertFalse(t.mine(id(1)));
        assertFalse(t.mine(id(2)));
        assertTrue(t.mine(id(3)));
    }

    @Test
    void aBetterOpeningTakesATurnThatWaitsAndNeverOneBegun() {
        final Turns t = new Turns(() -> 0);
        wish(t, 1, BITE, 2, 3);
        t.tick(0);
        wish(t, 2, BITE, 2, 1);
        t.tick(1);
        assertTrue(t.mine(id(1)), "an equal one takes nothing");
        wish(t, 2, BITE, 3, 9);
        t.tick(2);
        assertTrue(t.mine(id(2)));
        assertFalse(t.begin(id(1)), "it has lost its turn");
        assertTrue(t.begin(id(2)));
        for (int i = 3; i < 20; i++) {
            wish(t, 3, BITE, 100, 1);
            t.tick(i);
            assertTrue(t.striking(id(2)));
        }
        assertTrue(t.mine(id(3)), "but it may join the round");
    }

    @Test
    void aTurnNotBegunGoesBack() {
        final Turns t = new Turns(() -> 0);
        wish(t, 1, BITE, 5, 3);
        t.tick(0);
        t.tick(19);
        assertTrue(t.mine(id(1)));
        t.tick(20);
        assertFalse(t.mine(id(1)));
        assertFalse(t.begin(id(1)));
    }

    /** Every blow until a tick, with these who always want to strike and begin at once: the tick it fell, by whom. */
    private static List<int[]> blows(final Turns t, final int until, final Map<Integer, Group.Attack> who, final double room) {
        final List<int[]> out = new ArrayList<>();
        final Map<Integer, Integer> begun = new HashMap<>();
        for (int now = 0; now < until; now++) {
            for (final int w : who.keySet()) if (!begun.containsKey(w)) t.wish(new Turns.Wish(id(w), who.get(w), group(), room, who.get(w).weight() == Group.ALL ? 9 : 0, w));
            t.tick(now);
            for (final int w : who.keySet()) {
                if (t.begin(id(w))) begun.put(w, now);
                else if (begun.containsKey(w) && now == begun.get(w) + who.get(w).blowAt()) out.add(new int[] {now, w});
                else if (begun.containsKey(w) && now == begun.get(w) + who.get(w).blowAt() + 8) {
                    t.end(id(w));
                    begun.remove(w);
                }
            }
        }
        return out;
    }

    @Test
    void twoBitesTenTicksApartThenThePause() {
        final List<int[]> b = blows(new Turns(() -> 0), 200, Map.of(1, BITE, 2, BITE, 3, BITE), 8);
        assertEquals(List.of(12, 22, 62, 72, 112, 122, 162, 172), b.stream().map(x -> x[0]).toList());
        final List<int[]> long1 = blows(new Turns(() -> 0.999), 100, Map.of(1, BITE, 2, BITE, 3, BITE), 8);
        assertEquals(List.of(12, 22, 82, 92), long1.stream().map(x -> x[0]).toList());
    }

    @Test
    void anAngryGroupHasRoomForThree() {
        assertEquals(List.of(12, 22, 32, 72), blows(new Turns(() -> 0), 80, Map.of(1, BITE, 2, BITE, 3, BITE, 4, BITE), 12).stream().map(x -> x[0]).toList());
    }

    @Test
    void anAttackThatFillsTheRoomIsAlone() {
        final Turns t = new Turns(() -> 0);
        wish(t, 1, GORE, 5, 9);
        t.tick(0);
        assertTrue(t.begin(id(1)));
        assertEquals(id(1), t.alone());
        for (int now = 1; now < 46; now++) {
            wish(t, 2, BITE, 9, 1);
            t.tick(now);
            assertFalse(t.mine(id(2)), "at " + now); // the gore hits at 18; the pause ends at 58, and a bite takes 12
            if (now == 36) t.end(id(1));
        }
        wish(t, 2, BITE, 9, 1);
        t.tick(46);
        assertTrue(t.begin(id(2)));
        for (int now = 47; now < 55; now++) t.tick(now);
        wish(t, 1, GORE, 9, 9); // its blow would come 15 ticks after the bite's
        t.tick(55);
        assertFalse(t.mine(id(1)), "it needs the room empty");
    }

    /** One that holds someone goes on long after its blow: nobody strikes them meanwhile, nor in the pause after it. */
    @Test
    void anAttackThatGoesOnKeepsItsRound() {
        final Turns t = new Turns(() -> 0);
        wish(t, 1, GORE, 5, 9);
        t.tick(0);
        assertTrue(t.begin(id(1)));
        final List<Integer> given = new ArrayList<>();
        for (int now = 1; now < 400 && given.isEmpty(); now++) {
            wish(t, 2, BITE, 9, 1);
            t.tick(now);
            if (t.mine(id(2))) given.add(now);
            if (now < 200) assertEquals(id(1), t.alone(), "at " + now);
            if (now == 200) t.end(id(1));
        }
        assertEquals(List.of(229), given, "it is over at 200, the round at 201, the pause at 241, and a bite takes 12");
    }

    /** However long it holds someone, and whatever the pause is: whoever is free again has a moment before the next blow. */
    @Test
    void whoeverIsLetGoHasAMoment() {
        for (int held = 1; held < 100; held++) {
            for (final double chance : new double[] {0, 0.5, 0.999}) {
                final Turns t = new Turns(() -> chance);
                wish(t, 1, GORE, 5, 9);
                t.tick(0);
                assertTrue(t.begin(id(1)));
                int given = -1;
                for (int now = 1; now < 400 && given < 0; now++) {
                    wish(t, 2, BITE, 9, 1);
                    t.tick(now);
                    if (t.mine(id(2))) given = now;
                    if (now == 18 + held) t.end(id(1));
                }
                final String at = "held for " + held + " with " + chance + ": ";
                final int falls = given + 12;
                assertTrue(falls - 18 >= 40, at + "it falls " + (falls - 18) + " ticks after the blow");
                assertTrue(falls - (18 + held) >= 10, at + "it falls " + (falls - 18 - held) + " ticks after they are free");
                if (held > 30) assertTrue(falls - (18 + held) >= 40, at + "it falls " + (falls - 18 - held) + " ticks after they are free");
                if (held < 28 && chance == 0) assertEquals(40, falls - 18, at + "a short one lengthens no pause");
            }
        }
    }

    @Test
    void anAttackBrokenOffEarnsThePause() {
        final Turns t = new Turns(() -> 0);
        wish(t, 1, BITE, 5, 3);
        t.tick(0);
        t.begin(id(1));
        t.tick(5);
        t.end(id(1));
        final List<Integer> given = new ArrayList<>();
        for (int now = 6; now < 60 && given.isEmpty(); now++) {
            wish(t, 2, BITE, 5, 3);
            t.tick(now);
            if (t.mine(id(2))) given.add(now);
        }
        assertEquals(List.of(33), given); // broken at 5, quiet until 45
    }

    @Test
    void whoeverFillsTheRoomAndTheRestTakeRoundsInTurn() {
        final Group.Attack quick = new Group.Attack(Group.ALL, 9, 0, null); // it warns for less than a bite, so it may begin later
        final List<int[]> b = blows(new Turns(() -> 0), 200, Map.of(1, quick, 2, BITE, 3, BITE, 4, BITE), 8);
        assertEquals(List.of(9, 49, 59, 99, 139, 149, 189), b.stream().map(x -> x[0]).toList());
        assertEquals(List.of(0, 3, 6), java.util.stream.IntStream.range(0, 7).filter(i -> b.get(i)[1] == 1).boxed().toList());
        assertEquals(List.of(9, 49, 89), blows(new Turns(() -> 0), 100, Map.of(1, quick), 8).stream().map(x -> x[0]).toList(), "with nobody else it goes again");
    }

    @Test
    void whoeverLetsATurnLapseGoesAfterTheRest() {
        final Turns t = new Turns(() -> 0);
        for (int now = 0; now <= 20; now++) {
            wish(t, 1, BITE, 3, 3);
            wish(t, 2, BITE, 2, 3);
            t.tick(now);
            assertTrue(t.mine(id(now < 20 ? 1 : 2)), "at " + now);
        }
    }

    @Test
    void aTurnThatWaitsIsJudgedByWhatItSeesNow() {
        final Turns t = new Turns(() -> 0);
        wish(t, 1, BITE, 5, 3);
        t.tick(0);
        wish(t, 1, BITE, 0, 3);
        t.tick(1);
        wish(t, 1, BITE, 0, 3);
        wish(t, 2, BITE, 3, 3);
        t.tick(2);
        assertTrue(t.mine(id(2)));
    }

    @Test
    void ofTwoAttacksTheBetterCountsAndNoOtherMayBegin() {
        final Turns t = new Turns(() -> 0);
        final Json.Obj g = (Json.Obj) Json.parse(text());
        final Json.Obj bite = in(g, "members", HOUND, "attacks", "bite");
        final Json.Obj nip = new Json.Obj();
        nip.putAll(bite);
        nip.put("weight", 1.0);
        nip.put("points", 2.0);
        in(g, "members", HOUND, "attacks").put("nip", nip);
        final Pack p = new Pack(Group.check(Json.write(g), GroupTest::body).group(), t, () -> 0, 0);
        p.join(id(1), HOUND, new Pack.Spot(3, 0));
        p.wish(id(1), "nip", List.of(), 3);
        p.wish(id(1), "bite", List.of(), 3);
        t.tick(0);
        assertEquals(1, t.given(id(1)).weight());
        assertFalse(p.begin(id(1), "bite"), "the turn is for the other");
        assertTrue(p.begin(id(1), "nip"));
        assertEquals(List.of(new Pack.Call(id(1), "nip", "minecraft:entity.wolf.growl")), p.calls());
    }

    @Test
    void anAttacksPointsAreAddedToItsOpenings() {
        final Turns t = new Turns(() -> 0);
        final Pack p = pack(1, t);
        p.wish(id(1), "bite", List.of("turned_away"), 1);
        p.wish(id(100), "gore", List.of(), 9); // 4 of its own against 3
        t.tick(0);
        assertTrue(t.mine(id(100)));
    }

    @Test
    void aTurnThatWaitsGoesBackWhenAnAttackIsBrokenOff() {
        final Turns t = new Turns(() -> 0);
        wish(t, 1, BITE, 5, 3);
        t.tick(0);
        t.begin(id(1));
        wish(t, 2, BITE, 5, 3);
        t.tick(10);
        assertTrue(t.mine(id(2)));
        t.end(id(1));
        assertFalse(t.begin(id(2)));
    }

    @Test
    void twoGroupsShareTheRoomRoundOnePrey() {
        final Turns t = new Turns(() -> 0);
        final Random r = new Random(1);
        final Pack a = new Pack(group(), t, r::nextDouble, 0);
        final Pack b = new Pack(group(), t, r::nextDouble, 0);
        for (int i = 1; i <= 3; i++) {
            a.join(id(i), HOUND, new Pack.Spot(i, 0));
            b.join(id(10 + i), HOUND, new Pack.Spot(-i, 0));
        }
        int begun = 0;
        for (int now = 0; now < 40; now++) {
            for (int i = 1; i <= 3; i++) {
                a.wish(id(i), "bite", List.of(), 3);
                b.wish(id(10 + i), "bite", List.of("healing"), 3);
            }
            t.tick(now);
            for (int i = 1; i <= 3; i++) if (a.begin(id(i), "bite") || b.begin(id(10 + i), "bite")) begun++;
        }
        assertEquals(2, begun);
    }

    @Test
    void aPackThatTurnsToAnotherPreyWaitsForThatOnesTurns() {
        final Turns first = new Turns(() -> 0);
        final Turns second = new Turns(() -> 0);
        final Pack p = pack(2, first);
        p.hunt(id(100));
        p.wish(id(1), "bite", List.of(), 3);
        first.tick(0);
        assertTrue(p.may(id(1), "bite"));
        assertFalse(p.may(id(2), "bite"));
        assertFalse(p.may(id(1), "gore"), "no attack of its own");
        p.look(prey(0, 0), OPEN);
        assertNotNull(p.part(id(2)));
        p.against(second);
        assertFalse(first.mine(id(1)), "the turn that waited goes back");
        assertNull(p.part(id(2)));
        assertEquals(List.of(), p.calls(), "the answers still to come are not heard any more");
        p.hunt(id(100));
        assertEquals("hunt", p.calls().get(0).name(), "the next hunt is called anew");
        p.wish(id(1), "bite", List.of(), 3);
        second.tick(1);
        assertTrue(p.begin(id(1), "bite"));
        assertTrue(second.striking(id(1)));
        p.against(second);
        assertTrue(second.striking(id(1)), "the same prey is no other");
    }

    @Test
    void oneThatHuntsAnotherPreyWaitsForThatOnesTurns() {
        final Turns ours = new Turns(() -> 0);
        final Turns its = new Turns(() -> 0);
        final Pack p = pack(2, ours);
        p.wish(id(1), "bite", List.of(), 1);
        ours.tick(0);
        p.on(id(1), its);
        assertFalse(ours.mine(id(1)), "the turn that waited goes back");
        p.wish(id(1), "bite", List.of(), 1);
        p.wish(id(2), "bite", List.of(), 1);
        ours.tick(1);
        its.tick(1);
        assertTrue(p.begin(id(1), "bite") && p.begin(id(2), "bite"), "two preys, two turns");
        assertTrue(its.striking(id(1)) && ours.striking(id(2)));
        p.look(prey(0, 0), OPEN);
        assertNull(p.part(id(1)), "one that strikes has no part, whomever it strikes");
        p.leave(id(1), false);
        assertFalse(its.striking(id(1)));
        p.on(id(2), its);
        p.on(id(2), null);
        assertTrue(ours.striking(id(2)), "an attack under way is left to its end");
    }

    @Test
    void theFileSaysHowFarOneBelongsAndIsHeard() {
        assertEquals(24, group().together());
        assertEquals(48, group().heard());
        assertEquals(16, Group.check(text().replace(", \"heard\": 48", ""), GroupTest::body).group().heard());
    }

    // ---- the parts ----

    /** A prey at 0, 0 that looks along +x, a warden 10 blocks off at +z, and hounds all round it. */
    private static Pack pack(final int hounds, final Turns t) {
        return pack(group(), hounds, t);
    }

    private static Pack pack(final Group group, final int hounds, final Turns t) {
        final Pack p = new Pack(group, t, () -> 0, 0);
        assertTrue(p.join(id(1), HOUND, new Pack.Spot(3, 3)));
        assertTrue(p.join(id(100), WARDEN, new Pack.Spot(0, 10)));
        for (int i = 2; i <= hounds; i++) assertTrue(p.join(id(i), HOUND, new Pack.Spot(6 * Math.cos(i), 6 * Math.sin(i))));
        return p;
    }

    private static Pack.Prey prey(final double goesX, final double goesZ) {
        return new Pack.Prey(new Pack.Spot(0, 0), 1, 0, goesX, goesZ);
    }

    private static Map<String, Integer> count(final Pack p, final int hounds) {
        final Map<String, Integer> out = new HashMap<>();
        for (int i = 1; i <= hounds; i++) if (p.part(id(i)) != null) out.merge(p.part(id(i)).name(), 1, Integer::sum);
        return out;
    }

    private static Pack.Part one(final Pack p, final int hounds, final String name) {
        for (int i = 1; i <= hounds; i++) if (p.part(id(i)) != null && p.part(id(i)).name().equals(name)) return p.part(id(i));
        return null;
    }

    @Test
    void theNamedKindLeadsAndAStrangerMayNotJoin() {
        final Pack p = pack(3, new Turns(() -> 0));
        assertEquals(id(100), p.leader());
        assertFalse(p.join(id(50), "examplemod:cat", new Pack.Spot(0, 0)));
        assertEquals(4, p.size());
    }

    @Test
    void eachHasAPartAndTheWayToTheLeaderStaysOpen() {
        final Pack p = pack(6, new Turns(() -> 0));
        p.tick(0);
        p.look(prey(0, 0), OPEN);
        assertEquals(Map.of("drive", 1, "behind", 2, "feint", 1, "circle", 2), count(p, 6));
        assertNull(p.part(id(100)), "the leader does as its tree says");
        final Pack.Spot drive = one(p, 6, "drive").at();
        assertEquals(-5, drive.z(), 0.01); // the warden is at +z
        assertEquals(0, drive.x(), 0.01);
        assertTrue(one(p, 6, "behind").at().x() < -3); // it looks along +x
        assertEquals(3, Math.hypot(one(p, 6, "feint").at().x(), one(p, 6, "feint").at().z()), 0.01);
        for (int i = 1; i <= 6; i++) assertFalse(p.part(id(i)).at().z() > 0.1, p.part(id(i)) + " stands on the leader's side");
    }

    @Test
    void oneRunsAheadOfAPreyThatRuns() {
        final Pack p = pack(6, new Turns(() -> 0));
        p.tick(0);
        p.look(prey(0.1, 0), OPEN);
        assertNull(one(p, 6, "cut_off"), "a walk is no flight");
        p.tick(40);
        p.look(prey(-0.28, 0), OPEN);
        assertEquals(1, count(p, 6).get("cut_off"));
        assertEquals(-6, one(p, 6, "cut_off").at().x(), 0.01);
        assertEquals(List.of("cut_off"), p.calls().stream().map(Pack.Call::name).toList(), "the way out is closed");
        p.call(id(1), "feint");
        p.call(id(99), "feint");
        assertEquals(List.of(id(1)), p.calls().stream().map(Pack.Call::who).toList(), "whoever says so is heard, if it is one of them");
        assertEquals(List.of(), p.calls());
    }

    @Test
    void theOneThatCutsOffIsTheNearestAndCallsOnce() {
        final Pack p = pack(6, new Turns(() -> 0));
        p.at(id(4), new Pack.Spot(-6.2, 0));
        int calls = 0;
        for (int now = 0; now <= 100; now += 10) {
            p.tick(now);
            p.look(prey(-0.28, 0), OPEN);
            assertEquals("cut_off", p.part(id(4)).name());
            calls += (int) p.calls().stream().filter(c -> c.name().equals("cut_off")).count();
        }
        assertEquals(1, calls);
        p.tick(110);
        p.look(new Pack.Prey(new Pack.Spot(-3, 0), 1, 0, -0.28, 0), OPEN);
        assertEquals(-9, p.part(id(4)).at().x(), 0.01, "it goes with the prey");
        p.tick(120);
        p.look(prey(0, 0), OPEN);
        assertNull(one(p, 6, "cut_off"), "a prey that stands is not cut off");
    }

    @Test
    void thePreyMayRunToTheLeader() {
        final Pack p = pack(6, new Turns(() -> 0));
        p.tick(0);
        p.look(prey(0.1, 0.26), OPEN);
        assertNull(one(p, 6, "cut_off"));
    }

    @Test
    void behindIsWhereItDoesNotLook() {
        final Pack p = pack(6, new Turns(() -> 0));
        p.tick(0);
        p.look(new Pack.Prey(new Pack.Spot(0, 0), -1, 0, 0, 0), OPEN);
        for (int i = 1; i <= 6; i++) if (p.part(id(i)).name().equals("behind")) assertTrue(p.part(id(i)).at().x() > 3, p.part(id(i)).toString());
        final Pack q = pack(6, new Turns(() -> 0));
        q.tick(0);
        q.look(new Pack.Prey(new Pack.Spot(0, 0), 0, -1, 0, 0), OPEN); // its back is to the warden
        assertNull(one(q, 6, "behind"), "that side stays open, and nowhere else is behind it");
    }

    @Test
    void theOneBehindIsRightBehind() {
        final Pack p = pack(2, new Turns(() -> 0));
        p.tick(0);
        p.look(new Pack.Prey(new Pack.Spot(0, 0), Math.sqrt(0.5), Math.sqrt(0.5), 0, 0), OPEN);
        assertEquals(0, one(p, 2, "behind").at().to(new Pack.Spot(-5 * Math.sqrt(0.5), -5 * Math.sqrt(0.5))), 0.01);
    }

    @Test
    void goingRoundItTurnsBackBeforeTheLeadersSide() {
        final Json.Obj g = (Json.Obj) Json.parse(text());
        g.put("parts", new Json.Obj());
        final Pack p = new Pack(Group.check(Json.write(g), GroupTest::body).group(), new Turns(() -> 0), () -> 0, 0);
        p.join(id(1), HOUND, new Pack.Spot(6, 0));
        p.join(id(100), WARDEN, new Pack.Spot(0, 10));
        final List<Long> x = new ArrayList<>();
        for (int now = 0; now <= 240; now += 30) {
            p.tick(now);
            p.look(prey(0, 0), OPEN);
            assertEquals("circle", p.part(id(1)).name());
            p.at(id(1), p.part(id(1)).at());
            x.add(Math.round(p.part(id(1)).at().x()));
        }
        assertEquals(List.of(5L, 4L, 0L, -4L, -5L, -4L, 0L, 4L, 5L), x);
    }

    @Test
    void goingRoundIsAPlaceAtATimeAndNeverThroughThePrey() {
        final Pack p = pack(7, new Turns(() -> 0));
        final Map<UUID, Pack.Part> was = new HashMap<>();
        int moves = 0;
        for (int now = 0; now < 900; now += 10) {
            p.tick(now);
            p.look(prey(0, 0), OPEN);
            for (int i = 1; i <= 7; i++) {
                final Pack.Part part = p.part(id(i));
                final Pack.Part before = was.put(id(i), part);
                p.at(id(i), part.at());
                if (before == null || !before.name().equals("circle") || !part.name().equals("circle") || before.at().to(part.at()) < 0.1) continue;
                if (part.at().to(new Pack.Spot(0, 0)) > 7) continue;
                moves++;
                if (before.at().to(new Pack.Spot(0, 0)) < 7) assertEquals(3.83, before.at().to(part.at()), 0.01);
            }
        }
        assertTrue(moves > 0, "nobody went round");
    }

    @Test
    void thoseFurtherOffComeInWhenThereIsRoom() {
        final Json.Obj g = (Json.Obj) Json.parse(text());
        in(g, "parts").remove("feint"); // whoever feints and whoever goes round change places, which hides who came in
        final Pack p = pack(Group.check(Json.write(g), GroupTest::body).group(), 7, new Turns(() -> 0));
        p.tick(0);
        p.look(prey(0, 0), OPEN);
        final List<Integer> outer = new ArrayList<>();
        for (int i = 1; i <= 7; i++) if (p.part(id(i)).at().to(new Pack.Spot(0, 0)) > 7) outer.add(i);
        assertEquals(2, outer.size());
        int gone = 0;
        for (int i = 1; i <= 7; i++) if (!outer.contains(i) && p.part(id(i)).name().equals("circle")) gone = i;
        p.leave(id(gone), true);
        for (int i = 1; i <= 7; i++) if (i != gone) p.at(id(i), p.part(id(i)).at());
        p.tick(30);
        p.look(prey(0, 0), OPEN);
        assertEquals(1, outer.stream().filter(i -> p.part(id(i)).at().to(new Pack.Spot(0, 0)) > 7).count(), "one comes in to the place that is free");
        for (int i = 1; i <= 7; i++) if (i != gone && !outer.contains(i)) p.leave(id(i), true);
        p.tick(60);
        p.look(prey(0, 0), OPEN);
        for (final int i : outer) assertTrue(p.part(id(i)).at().to(new Pack.Spot(0, 0)) < 7);
    }

    @Test
    void nobodySpringsWhereItCannotStandNorKeepsAPlaceThatIsShut() {
        final Pack p = pack(6, new Turns(() -> 0));
        final Pack.Spot prey = new Pack.Spot(0, 0);
        p.tick(0);
        p.look(prey(0, 0), land(at -> at.to(prey) > 4));
        assertNull(one(p, 6, "feint"));
        final Pack.Spot drive = one(p, 6, "drive").at();
        p.tick(10);
        p.look(prey(0, 0), land(at -> at.to(drive) > 1));
        for (int i = 1; i <= 6; i++) assertTrue(p.part(id(i)) == null || p.part(id(i)).at().to(drive) > 1);
    }

    @Test
    void whetherOneGetsThereIsAskedOnlyOfWhomItWouldSend() {
        final int[] asked = new int[2];
        final Pack.Land counted = new Pack.Land() {
            @Override
            public boolean stands(final Pack.Spot at) {
                asked[0]++;
                return true;
            }

            @Override
            public boolean stands(final UUID who, final Pack.Spot at) {
                return stands(at);
            }

            @Override
            public boolean reaches(final UUID who, final Pack.Spot at) {
                asked[1]++;
                return true;
            }
        };
        final Pack p = pack(6, new Turns(() -> 0));
        for (int now = 0; now < 600; now += 10) {
            p.tick(now);
            asked[0] = 0;
            asked[1] = 0;
            p.look(prey(now % 200 < 100 ? 0 : -0.28, 0), counted);
            assertTrue(asked[0] <= 16 && asked[1] <= 14, asked[0] + " and " + asked[1]);
        }
    }

    /** One of the pack that is calm, too far off, or after somebody else keeps no place from those who hunt. */
    @Test
    void onlyThoseWhoHuntItsPreyHaveAPart() {
        final Pack p = pack(6, new Turns(() -> 0));
        for (final int i : new int[] {1, 2, 3, 4}) p.hunts(id(i), false);
        p.look(prey(0, 0), OPEN);
        assertEquals(Map.of("drive", 1, "behind", 1), count(p, 6));
        assertNotNull(p.part(id(5)));
        assertNotNull(p.part(id(6)));
        p.hunts(id(5), false);
        p.hunts(id(1), true);
        p.tick(10);
        p.look(prey(0, 0), OPEN);
        assertNull(p.part(id(5)), "it hunts no more");
        assertNotNull(p.part(id(1)));
        for (int i = 1; i <= 6; i++) p.hunts(id(i), false);
        p.leave(id(100), true);
        p.look(prey(0, 0), OPEN);
        assertEquals(Map.of("scatter", 6), count(p, 6), "whoever hunts, its leader's death is for all of them");
    }

    @Test
    void oneAloneHasNoPart() {
        final Pack p = pack(1, new Turns(() -> 0));
        final int[] asked = new int[1];
        final Pack.Land counted = land(at -> ++asked[0] > 0);
        p.look(prey(0, 0), counted);
        assertNotNull(p.part(id(1)));
        assertFalse(p.idle());
        p.leave(id(100), false);
        assertEquals(id(1), p.leader());
        assertNull(p.part(id(1)), "what it did beside its leader is over");
        assertTrue(p.idle());
        asked[0] = 0;
        p.tick(10);
        p.look(prey(0, 0), counted);
        assertNull(p.part(id(1)));
        assertEquals(0, asked[0], "nothing is asked of the land for it");
        assertTrue(p.join(id(2), HOUND, new Pack.Spot(4, 0)));
        p.look(prey(0, 0), counted);
        assertEquals(Map.of("behind", 2), count(p, 2));
        p.leave(id(2), false);
        assertNull(p.part(id(1)), "and beside another that only left");
    }

    /** Whoever runs off or steps aside does so from where it stands, however high the prey is. */
    @Test
    void offAndAsideAreAboutAsHighAsItselfIs() {
        final Pack.Land hill = new Pack.Land() {
            @Override
            public boolean stands(final Pack.Spot at) {
                return false; // nothing about as high as the prey
            }

            @Override
            public boolean stands(final UUID who, final Pack.Spot at) {
                return true;
            }

            @Override
            public boolean reaches(final UUID who, final Pack.Spot at) {
                return true;
            }
        };
        final Turns t = new Turns(() -> 0);
        final Pack p = goring(t, new Pack.Spot(0, 5));
        p.look(prey(0, 0), hill);
        assertEquals("aside", p.part(id(1)).name());
        p.leave(id(100), true);
        p.look(prey(0, 0), hill);
        assertEquals("scatter", p.part(id(1)).name());
    }

    @Test
    void oncePastItsScatteringADeadLeadersPackAsksForNoLook() {
        final Pack p = pack(2, new Turns(() -> 0));
        p.leave(id(100), true);
        p.look(prey(0, 0), OPEN);
        p.tick(99);
        assertFalse(p.idle());
        p.tick(100);
        assertFalse(p.idle(), "their parts are still to be taken");
        p.look(prey(0, 0), OPEN);
        assertTrue(p.idle());
    }

    /** Forty groups that begin to hunt in one tick, and look again every ten: one looks in a tick, none is passed over, and a hurried one waits for no other. */
    @Test
    void howeverManyHuntOnlySoManyLook() {
        final int[] last = new int[40];
        Arrays.fill(last, -10);
        int worst = 0;
        for (int now = 0; now < 400; now++) {
            final List<Looks.Due<Integer>> due = new ArrayList<>();
            final int rushed = now % 50 == 49 ? (now + 20) % 40 : -1; // one that is not next
            for (int i = 0; i < 40; i++) if (i == rushed || now - last[i] >= 10) due.add(new Looks.Due<>(i, i == rushed, last[i]));
            final List<Integer> next = Looks.next(due, 1);
            assertEquals(1, next.size());
            if (rushed >= 0) assertEquals(List.of(rushed), next);
            worst = Math.max(worst, now - last[next.get(0)]);
            last[next.get(0)] = now;
        }
        assertTrue(worst <= 51, "one waited " + worst + " ticks");
        assertEquals(List.of(), Looks.next(List.<Looks.Due<Integer>>of(), 1));
    }

    @Test
    void aPartIsKeptForAWhileAndAFeintGoesRound() {
        final Pack p = pack(6, new Turns(() -> 0));
        final Set<UUID> feinted = new HashSet<>();
        final Map<UUID, Pack.Part> was = new HashMap<>();
        for (int now = 0; now < 600; now += 10) {
            p.tick(now);
            p.look(prey(0, 0), OPEN);
            for (int i = 1; i <= 6; i++) {
                final Pack.Part part = p.part(id(i));
                final Pack.Part before = was.put(id(i), part);
                if (part.name().equals("feint")) feinted.add(id(i));
                if (before != null && !before.name().equals(part.name())) assertTrue(now - before.since() >= 30, before + " -> " + part);
                p.at(id(i), part.at());
            }
        }
        assertTrue(feinted.size() >= 3, "only " + feinted.size() + " ever feinted");
    }

    @Test
    void nobodyIsSentWhereItCannotStand() {
        final Pack p = pack(6, new Turns(() -> 0));
        p.tick(0);
        p.look(prey(0, 0), land(at -> at.x() > -1));
        for (int i = 1; i <= 6; i++) assertTrue(p.part(id(i)) == null || p.part(id(i)).at().x() > -1, String.valueOf(p.part(id(i))));
        p.tick(40);
        p.look(prey(0, 0), land(at -> false));
        assertEquals(Map.of(), count(p, 6));
    }

    @Test
    void morePlacesFurtherOffForALargePack() {
        final Pack p = pack(9, new Turns(() -> 0));
        p.tick(0);
        p.look(prey(0, 0), OPEN);
        final Set<String> places = new HashSet<>();
        int outer = 0;
        for (int i = 1; i <= 9; i++) if (p.part(id(i)).at().to(new Pack.Spot(0, 0)) > 7.9) outer++;
        for (int i = 1; i <= 9; i++) assertTrue(places.add(Math.round(p.part(id(i)).at().x() * 10) + " " + Math.round(p.part(id(i)).at().z() * 10)), "two in one place");
        assertEquals(4, outer, "five places of eight are free round it");
    }

    @Test
    void theWayOfAnAttackThatFillsTheRoomIsCleared() {
        final Turns t = new Turns(() -> 0);
        final Pack p = pack(4, t);
        p.at(id(1), new Pack.Spot(1, 5)); // between the warden and the prey
        p.at(id(2), new Pack.Spot(9, 5)); // well beside
        p.tick(0);
        p.wish(id(100), "gore", List.of(), 10);
        t.tick(0);
        assertTrue(p.begin(id(100), "gore"));
        p.look(prey(0, 0), OPEN);
        assertNull(p.part(id(100)));
        assertEquals("aside", p.part(id(1)).name());
        assertEquals(4, p.part(id(1)).at().x(), 0.01); // the side it is on already
        assertFalse(p.part(id(2)).name().equals("aside"));
    }

    /** A warden that has just been given its gore, with hounds where they are put. */
    private static Pack goring(final Turns t, final Pack.Spot... at) {
        final Pack p = pack(at.length, t);
        for (int i = 0; i < at.length; i++) p.at(id(i + 1), at[i]);
        p.look(prey(0, 0), OPEN);
        assertFalse(p.urgent());
        p.wish(id(100), "gore", List.of(), 10);
        t.tick(0);
        assertTrue(p.urgent(), "the way is cleared as soon as the turn is given");
        return p;
    }

    @Test
    void theWayEndsBeyondThePreyAndBeginsAtTheLeader() {
        final Pack p = goring(new Turns(() -> 0), new Pack.Spot(1, 12), new Pack.Spot(1, -5), new Pack.Spot(1, -7), new Pack.Spot(-1, 5));
        p.look(prey(0, 0), land(at -> at.x() > -3));
        assertFalse(p.urgent());
        assertFalse(p.part(id(1)).name().equals("aside"), "behind the leader");
        assertEquals("aside", p.part(id(2)).name());
        assertFalse(p.part(id(3)).name().equals("aside"), "beyond its end");
        assertEquals(4, p.part(id(4)).at().x(), 0.01, "its own side is shut, so it takes the other");
        p.look(prey(0, 0), land(at -> false));
        assertNull(p.part(id(2)), "nowhere to step to");
    }

    @Test
    void nobodyIsSentIntoTheWay() {
        final Turns t = new Turns(() -> 0);
        final Pack p = goring(t, new Pack.Spot(-4, -3), new Pack.Spot(5, 0), new Pack.Spot(0, -5), new Pack.Spot(-5, 0), new Pack.Spot(6, -6), new Pack.Spot(-6, -6));
        for (int now = 0; now < 90; now += 10) { // long enough that every part is given anew
            p.tick(now);
            t.tick(now);
            if (now == 10) assertTrue(p.begin(id(100), "gore"));
            p.look(prey(0, -0.28), OPEN); // it runs straight on
            for (int i = 1; i <= 6; i++) if (p.part(id(i)) != null) assertTrue(Math.abs(p.part(id(i)).at().x()) >= 3, p.part(id(i)).toString());
        }
    }

    @Test
    void whoeverStrikesHasNoPart() {
        final Turns t = new Turns(() -> 0);
        final Pack p = pack(2, t);
        p.look(prey(0, 0), OPEN);
        p.wish(id(1), "bite", List.of(), 3);
        t.tick(0);
        assertNotNull(p.part(id(1)));
        assertTrue(p.begin(id(1), "bite"));
        assertNull(p.part(id(1)));
        p.look(prey(0, 0), OPEN);
        assertNull(p.part(id(1)));
        p.leave(id(100), true);
        p.look(prey(0, 0), OPEN);
        assertNull(p.part(id(1)), "nor does it scatter before its attack is over");
        assertEquals("scatter", p.part(id(2)).name());
    }

    // ---- calls and disorder ----

    @Test
    void aPackMadeLateBeginsThen() {
        final Pack p = new Pack(group(), new Turns(() -> 0), () -> 0, 1000000);
        for (int i = 1; i <= 3; i++) p.join(id(i), HOUND, new Pack.Spot(i, 0));
        p.hunt(id(2));
        p.hunt(id(2));
        assertEquals(List.of(new Pack.Call(id(2), "hunt", "minecraft:entity.wolf.howl")), p.calls(), "whoever sensed it, as none leads by kind");
        p.leave(id(1), true);
        assertEquals(0, p.lost());
        p.look(prey(0, 0), OPEN);
        assertEquals("scatter", p.part(id(2)).name());
    }

    /** A leader that howls before its hunt begins is heard then, and not once more as the group sees whom it hunts; the others answer. */
    @Test
    void aLeaderThatCallsTheHuntItselfIsHeardOnce() {
        final Turns t = new Turns(() -> 0);
        final Pack p = new Pack(group(), t, () -> 0, 100);
        p.join(id(1), WARDEN, new Pack.Spot(0, 0));
        p.join(id(2), HOUND, new Pack.Spot(1, 0));
        p.call(id(1), "hunt");
        p.against(new Turns(() -> 0)); // as whom it hunts is first seen, before the call was heard
        p.hunt(id(1));
        assertEquals(List.of("hunt"), p.calls().stream().map(Pack.Call::name).toList());
        p.tick(140);
        assertEquals(List.of(id(2)), p.calls().stream().map(Pack.Call::who).toList(), "the other answers");
        p.over();
        p.hunt(id(1));
        assertEquals(List.of("hunt"), p.calls().stream().map(Pack.Call::name).toList(), "a hunt after that is called as ever");
        p.over();
        p.tick(200);
        p.call(id(2), "hunt");
        p.hunt(id(1));
        assertEquals(List.of(id(2), id(1)), p.calls().stream().map(Pack.Call::who).toList(), "another's call is not the leader's");
        p.over();
        p.tick(300);
        p.call(id(1), "answer");
        p.hunt(id(1));
        assertEquals(List.of("answer", "hunt"), p.calls().stream().map(Pack.Call::name).toList(), "no other call of its stands for that one");
    }

    /** One they hunted beside dies, and none of their own: they fall apart all the same, once. */
    @Test
    void aPackFallsApartWithAnothersLeader() {
        final Turns t = new Turns(() -> 0);
        final Pack p = new Pack(group(), t, () -> 0, 7);
        for (int i = 1; i <= 3; i++) p.join(id(i), HOUND, new Pack.Spot(i, 0));
        p.look(prey(0, 0), OPEN);
        p.wish(id(2), "bite", List.of(), 3);
        t.tick(7);
        assertTrue(t.mine(id(2)));
        p.fall();
        assertEquals(0, p.lost());
        assertNull(p.leader());
        assertFalse(t.mine(id(2)));
        assertEquals(List.of("lost", "lost", "lost"), p.calls().stream().map(Pack.Call::name).toList());
        p.look(prey(0, 0), OPEN);
        for (int i = 1; i <= 3; i++) assertEquals("scatter", p.part(id(i)).name());
        p.tick(57);
        p.fall();
        assertEquals(50, p.lost(), "it does not scatter anew");
        assertEquals(List.of(), p.calls());
        p.join(id(4), HOUND, new Pack.Spot(4, 0));
        assertNull(p.leader(), "nobody leads it any more");
    }

    @Test
    void anotherHuntIsCalledAnew() {
        final Turns t = new Turns(() -> 0);
        final Pack p = pack(2, t);
        p.hunt(id(1));
        p.look(prey(0, 0), OPEN);
        p.wish(id(1), "bite", List.of(), 3);
        t.tick(0);
        p.calls();
        p.over();
        assertFalse(t.mine(id(1)));
        assertEquals(Map.of(), count(p, 2));
        p.tick(100);
        assertEquals(List.of(), p.calls(), "no answer comes after the end");
        p.hunt(id(1));
        assertEquals(1, p.calls().size());
    }

    @Test
    void oneThatLeavesTakesItsTurnAndItsCallsWithIt() {
        final Turns t = new Turns(() -> 0);
        final Pack p = pack(2, t);
        p.hunt(id(1));
        p.wish(id(100), "gore", List.of(), 9);
        t.tick(0);
        assertTrue(p.begin(id(100), "gore"));
        p.leave(id(1), true);
        p.health(0.1);
        p.leave(id(100), false);
        assertNull(t.alone());
        assertFalse(t.striking(id(100)));
        p.tick(50);
        assertEquals(List.of("answer"), p.calls().stream().map(Pack.Call::name).toList(), "of the one still there");
        assertTrue(p.join(id(3), HOUND, new Pack.Spot(1, 1)));
        assertTrue(p.join(id(4), HOUND, new Pack.Spot(1, 1)));
        int begun = 0;
        for (int now = 20; now < 70; now++) {
            for (int i = 2; i <= 4; i++) p.wish(id(i), "bite", List.of(), 3);
            t.tick(now);
            for (int i = 2; i <= 4; i++) if (p.begin(id(i), "bite")) begun++;
        }
        assertEquals(2, begun, "the next leader is not the angry one");
    }

    @Test
    void aWishGoesWithWhoeverWishedIt() {
        final Turns t = new Turns(() -> 0);
        final Pack p = pack(2, t);
        p.wish(id(2), "bite", List.of(), 3);
        p.leave(id(2), true);
        t.tick(0);
        assertFalse(t.mine(id(2)));
    }

    @Test
    void ofThoseLeftTheKindThatLeadsIsNext() {
        final Pack p = pack(2, new Turns(() -> 0));
        p.join(id(101), WARDEN, new Pack.Spot(0, 12));
        p.leave(id(100), false);
        assertEquals(id(101), p.leader());
    }

    @Test
    void theLeaderCallsAndEachAnswersOnce() {
        final Pack p = pack(4, new Turns(() -> 0));
        p.tick(0);
        p.hunt(id(2));
        final List<String> heard = new ArrayList<>();
        for (int now = 0; now < 60; now++) {
            p.tick(now);
            for (final Pack.Call c : p.calls()) heard.add(now + " " + c.name() + " " + c.who().getLeastSignificantBits());
        }
        assertEquals(List.of("0 hunt 100", "5 answer 1", "10 answer 2", "15 answer 3", "20 answer 4"), heard);
    }

    @Test
    void theLeadersDeathLeavesDisorder() {
        final Turns t = new Turns(() -> 0);
        final Pack p = pack(4, t);
        p.tick(10);
        p.look(prey(0, 0), OPEN);
        p.wish(id(1), "bite", List.of(), 3);
        t.tick(10);
        assertTrue(t.mine(id(1)));
        p.calls();
        p.hunt(id(1));
        p.calls();
        p.leave(id(100), true);
        assertFalse(t.mine(id(1)), "a turn that waits goes back");
        assertNull(p.leader());
        assertEquals(List.of("lost", "lost", "lost", "lost"), p.calls().stream().map(Pack.Call::name).toList());
        p.tick(60);
        assertEquals(List.of(), p.calls(), "nobody answers a dead leader");
        p.tick(20);
        p.look(prey(0, 0), OPEN);
        assertEquals(Map.of("scatter", 4), count(p, 4));
        assertEquals(12, Math.hypot(p.part(id(1)).at().x() - 3, p.part(id(1)).at().z() - 3), 0.01);
        p.wish(id(1), "bite", List.of(), 3);
        t.tick(20);
        assertFalse(t.mine(id(1)), "whoever scatters does not strike");
        p.tick(110);
        p.look(prey(0, 0), OPEN);
        assertEquals(Map.of(), count(p, 4));
        p.hunt(id(1));
        assertEquals(List.of(), p.calls());
        assertTrue(p.join(id(101), WARDEN, new Pack.Spot(0, 0)));
        assertNull(p.leader(), "no new leader");
        int begun = 0;
        for (int now = 110; now < 140; now++) {
            p.tick(now);
            for (int i = 1; i <= 4; i++) p.wish(id(i), "bite", List.of(), 3);
            t.tick(now);
            for (int i = 1; i <= 4; i++) if (p.begin(id(i), "bite")) begun++;
        }
        assertEquals(1, begun, "one at a time");
    }

    @Test
    void inDisorderAnAttackThatFillsTheRoomStillNeedsItEmpty() {
        final Turns t = new Turns(() -> 0);
        final Pack p = pack(2, t);
        p.join(id(101), WARDEN, new Pack.Spot(0, 12));
        p.leave(id(100), true);
        p.tick(200); // they have scattered
        p.wish(id(1), "bite", List.of(), 3);
        t.tick(200);
        assertTrue(p.begin(id(1), "bite"));
        for (int now = 201; now < 222; now++) { // the round ends ten ticks after the bite's blow at 212
            p.wish(id(101), "gore", List.of(), 9);
            t.tick(now);
            assertFalse(t.mine(id(101)), "at " + now);
        }
    }

    @Test
    void aLeaderThatOnlyLeavesIsFollowed() {
        final Pack p = pack(3, new Turns(() -> 0));
        p.leave(id(100), false);
        assertEquals(id(1), p.leader());
        assertEquals(-1, p.lost());
        p.tick(0);
        p.look(prey(0, 0), OPEN);
        assertNotNull(p.part(id(1)), "a leader for want of another hunts with the rest");
        assertNull(one(p, 3, "drive"), "nobody to drive it to");
    }

    // ---- whole fights ----

    /** What one made-up fight came to. */
    private record Fight(int blows, int pairs, int gores, int threes) {
    }

    /**
     * A warden and six hounds against a prey that runs, stands and turns by chance, over open ground. Each goes to its
     * place, wants to strike when it is near enough, and strikes when it is its turn. Every blow is held to the rules.
     */
    private static Fight fight(final long seed) {
        final Random r = new Random(seed);
        final Turns turns = new Turns(r::nextDouble);
        final Pack p = new Pack(group(), turns, r::nextDouble, 0);
        final Map<UUID, double[]> at = new LinkedHashMap<>();
        at.put(id(100), new double[] {0, 20});
        for (int i = 1; i <= 6; i++) at.put(id(i), new double[] {r.nextDouble() * 20 - 10, 15 + r.nextDouble() * 10});
        at.forEach((who, a) -> p.join(who, who.equals(id(100)) ? WARDEN : HOUND, new Pack.Spot(a[0], a[1])));
        final double[] prey = {0, 0};
        double yaw = 0;
        double speed = 0;
        final Map<UUID, Integer> begun = new HashMap<>();
        final List<int[]> blows = new ArrayList<>(); // tick, 1 for a gore and 2 for a break, the most there may be in a round
        boolean angry = false;
        for (int now = 0; now < 2400; now++) {
            p.tick(now);
            if (now == 1200) {
                p.health(0.3);
                angry = true;
            }
            if (now == 1800) {
                final UUID gone = id(1 + r.nextInt(6));
                p.leave(gone, true);
                at.remove(gone);
                final Integer since = begun.remove(gone);
                if (since != null && now - since <= 12) blows.add(new int[] {now - 1, 2, 0}); // who leaves breaks off too, before this tick
            }
            if (now == 2100) {
                p.leave(id(100), true);
                at.remove(id(100));
                begun.remove(id(100));
            }
            if (r.nextInt(40) == 0) {
                yaw = r.nextDouble() * 2 * Math.PI;
                speed = r.nextBoolean() ? 0.28 : 0;
            }
            prey[0] += Math.cos(yaw) * speed;
            prey[1] += Math.sin(yaw) * speed;
            turns.tick(now);
            for (final UUID who : at.keySet()) {
                final boolean warden = who.equals(id(100));
                if (turns.mine(who) && Math.hypot(prey[0] - at.get(who)[0], prey[1] - at.get(who)[1]) < (warden ? 9 : 4) && p.begin(who, warden ? "gore" : "bite")) begun.put(who, now);
            }
            for (final Map.Entry<UUID, double[]> e : at.entrySet()) {
                final UUID who = e.getKey();
                final double[] a = e.getValue();
                final boolean warden = who.equals(id(100));
                final String attack = warden ? "gore" : "bite";
                final double gap = Math.hypot(prey[0] - a[0], prey[1] - a[1]);
                final Pack.Part part = p.part(who);
                final double[] to = part == null || turns.mine(who) ? prey : new double[] {part.at().x(), part.at().z()};
                final double far = Math.hypot(to[0] - a[0], to[1] - a[1]);
                final double step = Math.min(far, begun.containsKey(who) ? 0.1 : 0.32);
                if (far > 0.01) {
                    a[0] += (to[0] - a[0]) / far * step;
                    a[1] += (to[1] - a[1]) / far * step;
                }
                p.at(who, new Pack.Spot(a[0], a[1]));
                if (begun.containsKey(who)) {
                    final int since = now - begun.get(who);
                    if (since == (warden ? 9 : 12)) blows.add(new int[] {now, warden ? 1 : 0, now >= 2100 + 24 ? 1 : angry ? 3 : 2});
                    if (since == 24 || r.nextInt(150) == 0) {
                        if (since < (warden ? 9 : 12)) blows.add(new int[] {now, 2, 0}); // broken off
                        begun.remove(who);
                        turns.end(who);
                    }
                } else if (gap < (warden ? 9 : 6) && r.nextInt(3) > 0) {
                    p.wish(who, attack, r.nextBoolean() ? List.of("turned_away") : List.of(), gap);
                }
            }
            if (now % 10 == 0) {
                p.look(new Pack.Prey(new Pack.Spot(prey[0], prey[1]), Math.cos(yaw), Math.sin(yaw), Math.cos(yaw) * speed, Math.sin(yaw) * speed), OPEN);
                if (now < 2100) holdParts(p, prey, at.get(id(100)));
            }
            assertTrue(p.calls().size() < 10);
        }
        return held(seed, blows);
    }

    private static void holdParts(final Pack p, final double[] prey, final double[] warden) {
        final Map<String, Integer> n = count(p, 6);
        assertTrue(n.getOrDefault("drive", 0) <= 1 && n.getOrDefault("behind", 0) <= 2 && n.getOrDefault("feint", 0) <= 1 && n.getOrDefault("cut_off", 0) <= 1, n.toString());
        final double way = Math.atan2(warden[1] - prey[1], warden[0] - prey[0]);
        for (int i = 1; i <= 6; i++) {
            final Pack.Part a = p.part(id(i));
            if (a == null || a.name().equals("cut_off") || a.name().equals("aside")) continue;
            final double off = Math.abs(Math.IEEEremainder(Math.atan2(a.at().z() - prey[1], a.at().x() - prey[0]) - way, 2 * Math.PI));
            assertTrue(off > Math.toRadians(89), a + " shuts the way to the warden");
            for (int j = 1; j < i; j++) if (p.part(id(j)) != null && !p.part(id(j)).name().equals("aside")) assertTrue(a.at().to(p.part(id(j)).at()) > 0.5, "two in one place: " + a + " " + p.part(id(j)));
        }
    }

    /**
     * Rounds of blows: 10 ticks at least from one to the next in a round, 40 at least between two rounds, a gore alone. A
     * break counts as a blow for the pause after it; only an attack begun before it still falls.
     */
    private static Fight held(final long seed, final List<int[]> events) {
        int blows = 0;
        int pairs = 0;
        int threes = 0;
        int gores = 0;
        int round = 0;
        int[] last = {-1000, 0};
        int[] blow = last;
        for (final int[] e : events) {
            final int gap = e[0] - last[0];
            last = e;
            if (e[1] == 2) {
                if (gap > 10 + 12) round = 0; // of the next round, begun while the pause ran out
                continue;
            }
            blows++;
            final String at = "seed " + seed + " at " + e[0] + ": ";
            assertTrue(e[0] - blow[0] >= 10, at + "two blows " + (e[0] - blow[0]) + " ticks apart");
            if (gap < 40) {
                round++;
                assertTrue(gap <= 10 + 12, at + "a blow in the pause, " + gap + " ticks after the last");
                assertTrue(round == 1 || e[1] == 0 && blow[1] == 0, at + "a gore was not alone");
                assertTrue(round <= e[2], at + round + " in one round");
                if (round == 2) pairs++;
                if (round == 3) threes++;
            } else {
                round = 1;
            }
            gores += e[1];
            blow = e;
        }
        return new Fight(blows, pairs, gores, threes);
    }

    @Test
    void wholeFightsKeepTheRules() {
        int blows = 0;
        int pairs = 0;
        int gores = 0;
        int threes = 0;
        for (long seed = 1; seed <= 200; seed++) {
            final Fight f = fight(seed);
            blows += f.blows();
            pairs += f.pairs();
            gores += f.gores();
            threes += f.threes();
        }
        // and they do fight: a pack that never struck would keep every rule
        assertTrue(blows > 200 * 20, "only " + blows + " blows");
        assertTrue(pairs > 200 * 3, "only " + pairs + " pairs");
        assertTrue(gores > 200, "only " + gores + " gores");
        assertTrue(threes > 100, "only " + threes + " rounds of three");
    }
}
