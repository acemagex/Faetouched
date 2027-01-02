package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.core.Checker;
import dev.acemagex.instinct.core.json.Json;
import dev.acemagex.instinct.tool.Load;
import dev.acemagex.instinct.tool.Wild;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

/**
 * Each fault an agent might write, and the words that must come back (the trial's test.js, every case, its words kept),
 * with the refusals 0.1.0 adds (docs/engine.md).
 */
class CheckerTest {
    static Json.Obj o(final String json) {
        return (Json.Obj) Json.parse(json);
    }

    static Json.Obj st(final Json.Obj t, final String n) {
        return (Json.Obj) ((Json.Obj) t.get("states")).get(n);
    }

    @SuppressWarnings("unchecked")
    static List<Object> list(final Json.Obj o, final String k) {
        return (List<Object>) o.get(k);
    }

    static Json.Obj door(final Json.Obj t, final String n, final String k, final int i) {
        return (Json.Obj) list(st(t, n), k).get(i);
    }

    static Json.Obj any(final Json.Obj t, final int i) {
        return (Json.Obj) list(t, "anytime").get(i);
    }

    private static final Map<String, Object[]> FAULTS = new LinkedHashMap<>();

    private static void fault(final String name, final Consumer<Json.Obj> spoil, final String want) {
        FAULTS.put(name, new Object[] {spoil, Pattern.compile(want)});
    }

    static {
        fault("a state that is not there", t -> door(t, "hunt.jog", "go", 1).put("to", "hunt.wallk"), "hunt\\.jog\\.go\\[2\\]: there is no state \"hunt\\.wallk\": did you mean \"hunt\\.walk\"");
        fault("a fact that is not there", t -> door(t, "calm", "go", 0).put("when", "has(pray)"), "calm\\.go\\[1\\]: \"has\\(pray\\)\" there is no \"pray\": did you mean \"prey\"");
        fault("a key that is not there", t -> st(t, "gore").put("cooldown", 5.0), "gore: there is no \"cooldown\" here");
        fault("a task that is not there", t -> ((Json.Obj) list(st(t, "calm.stroll"), "do").get(0)).put("type", "wandr"), "calm\\.stroll\\.do\\[1\\]: there is no task \"wandr\": did you mean \"wander\"");
        fault("a mark the clip has not got", t -> ((Json.Obj) list(st(t, "gore"), "do").get(1)).put("at", "strike"), "gore\\.do\\[2\\]\\.at: the clip \"gore\" has no mark \"strike\"");
        fault("a word that is never so", t -> door(t, "hunt.walk", "go", 1).put("when", "going == 'stuck'"), "going is never 'stuck': it is one of");
        fault("a creature where a yes or no belongs", t -> door(t, "calm", "go", 0).put("when", "prey"), "gives a creature, and a yesno is wanted: ask has\\(prey\\)");
        fault("JavaScript signs", t -> door(t, "gore", "then", 0).put("when", "gap < 3 && off < 60"), "cannot read \"&\" at character 9: write \"and\"");
        fault("a state with no way out", t -> {
            st(t, "staggered").remove("most");
            st(t, "staggered").put("go", new ArrayList<>());
        }, "staggered: could last for ever: give it \"most\"");
        fault("a move with no time limit", t -> st(t, "grab.carry").remove("most"), "grab\\.carry: could last for ever");
        fault("a fact nobody declared", t -> ((Json.Obj) t.get("facts")).remove("going"), "there is no fact \"going\": add \"going\": \\{\"type\":\"going\"\\} to \"facts\"");
        fault("a quantity with no range", t -> ((Json.Obj) t.get("facts")).put("gap", o("{\"type\": \"rule\", \"quantity\": {\"type\": \"health\"}}")), "facts\\.gap: a quantity needs \"range\"");
        fault("a state that stays and ends", t -> st(t, "recover").put("stays", true), "recover: \"stays\", but a task in it ends by itself and \"then\" leads on");
        fault("a move that can fail and says not what then", t -> st(t, "hunt.leap").remove("otherwise"), "hunt\\.leap: can fail and has no \"otherwise\", nor has any state around it within the one that commits");
        fault("a clip that ends, and nothing after", t -> st(t, "recover").remove("then"), "recover: its play will end, and there is no \"then\"");
        fault("ways out that go round", t -> st(t, "recover").put("then", "staggered"), "ways out go round in a circle");
        fault("a way out that could refuse", t -> st(t, "recover").put("rest", 20.0), "recover can refuse \\(it has \"rest\"\\)");
        fault("a state nothing leads to", t -> list(st(t, "hunt.sprint"), "go").remove(0), "gore: nothing leads here");
        fault("a door another always takes first", t -> list(st(t, "hunt.walk"), "go").add(o("{\"to\": \"hunt.sprint\", \"when\": \"off < 5 and time_here > 20\"}")), "hunt\\.walk\\.go\\[3\\]: is never taken: whenever");
        fault("a door hidden behind an \"or\"", t -> st(t, "hunt.sprint").put("go", new ArrayList<>(List.of(o("{\"to\": \"hunt.jog\", \"when\": \"ahead != 'open' or gap < 6\"}"), o("{\"to\": \"gore\", \"when\": \"gap <= gore_range and off < 25\"}")))), "hunt\\.sprint\\.go\\[2\\]: is never taken: whenever");
        fault("arrived, and not answered", t -> {
            door(t, "hunt", "go", 3).put("when", "going == 'no_way'");
            door(t, "hunt.baffled", "go", 0).put("when", "time_here >= 20 and going == 'under_way'");
        }, "hunt\\.walk: goes somewhere \\(by the go_to of hunt, where one door would do for all inside it\\), and no door here or around it says what to do when it has arrived");
        fault("two states that take turns from anywhere", t -> any(t, 1).put("when", "airborne >= 8"), "anytime\\[3\\]: and anytime\\[2\\] can both be open at once: it would go to and fro between fall and flounder");
        fault("a door that is fetched back at once", t -> {
            door(t, "calm", "go", 1).put("when", "has(caller)");
            st(t, "called").remove("rest");
        }, "calm\\.go\\[2\\]: leads to called while anytime\\[4\\] may still hold, which fetches it back to calm at once");
        fault("a door to a state that is active already", t -> door(t, "hunt.jog", "go", 1).put("to", "hunt"), "hunt\\.jog\\.go\\[2\\]: leads to hunt, which is active already whenever this is asked");
        fault("a tree that may begin in a move", t -> {
            st(t, "calm").put("start", new ArrayList<>(List.of(o("{\"to\": \"calm.dive\", \"when\": \"told_calm\"}"), o("{\"to\": \"calm.stand\"}"))));
            ((Json.Obj) t.get("states")).put("calm.dive", o("{\"says\": \"x\", \"do\": [{\"type\": \"play\", \"clip\": \"gore\"}], \"then\": \"recover\"}"));
            st(t, "calm").remove("stays");
            st(t, "calm.stand").put("stays", true);
            st(t, "calm.stroll").put("stays", true);
        }, "start: may begin in calm\\.dive, which does not stay");
        fault("a must-open door left to odds that can all refuse", t -> st(t, "recover").put("then", new ArrayList<>(List.of(o("{\"pick\": \"odds\", \"of\": [{\"to\": \"grab\", \"odds\": 1}, {\"to\": \"gore\", \"odds\": 1}]}")))), "recover\\.then\\[1\\]: the last door of \"then\" must be open always: one of its choices needs no \"when\"");
        fault("a hold from a mark that is not there", t -> ((Json.Obj) ((Json.Obj) st(t, "grab.reach").get("while")).get("grip")).put("from", "shut"), "grab\\.reach\\.while\\.grip: the clip \"grab\" has no mark \"shut\"");
        fault("a condition that cannot hold", t -> door(t, "hunt.sprint", "go", 0).put("when", "gap < 5 and gap > 12"), "hunt\\.sprint\\.go\\[1\\]: \"gap < 5 and gap > 12\" can never hold");
        fault("a leap allowed and not answered", t -> door(t, "hunt", "go", 1).put("when", "ahead == 'round' and stage == 'none'"), "hunt\\.walk: allows way-finding to offer a leap, and no door");
        fault("no way, and not answered", t -> door(t, "hunt", "go", 3).put("when", "going == 'arrived' and rise >= 2"), "hunt\\.sprint: goes somewhere .*, and no door here or around it says what to do when there is no way");
        fault("memory of the wrong kind", t -> ((Json.Obj) st(t, "grab").get("set")).put("throw_at", "prey"), "grab\\.set\\.throw_at: \"prey\" is a creature, and \"throw_at\" keeps a place");
        fault("ignoring what never comes", t -> st(t, "hunt.leap").put("ignores", new ArrayList<>(List.of("stunned"))), "hunt\\.leap\\.ignores: nothing in \"anytime\" goes to \"stunned\"");
        fault("a count from a state that is not there", t -> ((Json.Obj) t.get("facts")).put("missed", o("{\"type\": \"since_state\", \"state\": \"grab.mis\"}")), "facts\\.missed\\.state: there is no state \"grab\\.mis\": did you mean \"grab\\.miss\"");
        fault("an area with no bottom", t -> ((Json.Obj) t.get("area")).remove("under"), "area: needs one of the two: \"under\"");
        fault("a question about an area it has not got", t -> t.remove("area"), "facts\\.empty_for: asks about its area, and the file has no \"area\"");
        fault("no plain words", t -> st(t, "calm").remove("says"), "calm: needs \"says\"");
        fault("a length that is not fixed", t -> st(t, "recover").put("most", "gap * 2"), "recover\\.most: must be fixed when the file loads, and \"gap\" changes");
        // ---- 0.1.0's own ----
        fault("units that do not go together", t -> door(t, "hunt.walk", "go", 1).put("when", "off < 15 and time_here > gap"), "hunt\\.walk\\.go\\[2\\]: \"off < 15 and time_here > gap\" time_here and gap are not of one kind: time_here is in ticks, gap in blocks");
        fault("a unit that is not there", t -> ((Json.Obj) ((Json.Obj) t.get("numbers")).get("gore_range")).put("unit", "block"), "numbers\\.gore_range\\.unit: there is no unit \"block\": did you mean \"blocks\"");
        fault("a length in blocks", t -> {
            ((Json.Obj) ((Json.Obj) t.get("numbers")).get("leave_be_for")).put("unit", "blocks");
            st(t, "turn").put("most", "leave_be_for");
        }, "turn\\.most: is a length in ticks, and \"leave_be_for\" is in blocks");
        fault("a move that stays", t -> {
            st(t, "hunt.leap").put("stays", true);
            st(t, "hunt.leap").remove("then");
        }, "hunt\\.leap: is a move \\(\"commits\"\\) that stays");
        fault("a key with no place in a number", t -> ((Json.Obj) ((Json.Obj) t.get("numbers")).get("gore_range")).put("vaule", 5.0), "numbers\\.gore_range: there is no \"vaule\" here: did you mean \"value\"");
        fault("a rule that is neither asked nor counted", t -> ((Json.Obj) t.get("facts")).put("wet", o("{\"type\": \"rule\"}")), "facts\\.wet: a rule needs one of the two: \"condition\"");
        fault("a rule both asked and counted", t -> ((Json.Obj) t.get("facts")).put("wet", o("{\"type\": \"rule\", \"condition\": {\"type\": \"chance\"}, \"quantity\": {\"type\": \"health\"}, \"range\": [0, 10]}")), "facts\\.wet: a rule needs one of the two: \"condition\"");
        fault("a task that is not in a list", t -> st(t, "hunt").put("do", list(st(t, "hunt"), "do").get(0)), "hunt\\.do: must be a list");
        fault("what it ignores, not in a list", t -> st(t, "hunt.leap").put("ignores", "calm"), "hunt\\.leap\\.ignores: must be a list");
        fault("what holds, not by name", t -> st(t, "calm").put("while", "still"), "calm\\.while: must be an object of names");
        fault("what is set, not by name", t -> st(t, "calm").put("set", new ArrayList<>(List.of("searched"))), "calm\\.set: must be an object of names");
        fault("a yes in quotes", t -> st(t, "gore").put("commits", "true"), "gore\\.commits: must be true or false");
        fault("a no in quotes that would count as yes", t -> ((Json.Obj) st(t, "calm").get("while")).put("untouchable", "false"), "calm\\.while\\.untouchable: must be true or false");
        fault("a mark of another task's clip", t -> list(st(t, "gore"), "do").add(o("{\"type\": \"play\", \"clip\": \"land_feet\", \"from\": \"hook\"}")), "gore\\.do\\[3\\]\\.from: the clip \"land_feet\" has no mark \"hook\"");
    }

    @TestFactory
    List<DynamicTest> refused() {
        final List<DynamicTest> out = new ArrayList<>();
        for (final Map.Entry<String, Object[]> f : FAULTS.entrySet()) {
            out.add(DynamicTest.dynamicTest(f.getKey(), () -> {
                final Json.Obj t = Creatures.raw("leshy.tree.json");
                @SuppressWarnings("unchecked")
                final Consumer<Json.Obj> spoil = (Consumer<Json.Obj>) f.getValue()[0];
                spoil.accept(t);
                final Checker.Result r = Creatures.check("leshy.tree.json", t);
                final Pattern want = (Pattern) f.getValue()[1];
                assertTrue(r.errors().stream().anyMatch(e -> want.matcher(e).find()), "wanted " + want + ", got:\n" + (r.errors().isEmpty() ? "nothing wrong" : String.join("\n", r.errors())));
            }));
        }
        return out;
    }

    /** The checker follows every "start" to learn what can be come to: round and round here, and the server with it. */
    @Test
    void refusedAStateThatBeginsInItself() {
        final Json.Obj t = Creatures.raw("leshy.tree.json");
        st(t, "calm").put("start", "calm");
        final Checker.Result r = assertTimeoutPreemptively(Duration.ofSeconds(20), () -> Creatures.check("leshy.tree.json", t));
        assertTrue(r.errors().contains("calm.start[1]: \"start\" must lead to a state directly inside calm, and calm is not"), r.errors().toString());
    }

    @Test
    void theTwoCreaturesAreGoodWithNothingToLookAt() {
        for (final String n : List.of("leshy.tree.json", "wisp.tree.json")) {
            final Checker.Result r = Creatures.check(n, Creatures.text(n));
            assertEquals(List.of(), r.errors(), n);
            assertEquals(List.of(), r.warnings(), n);
        }
    }

    @Test
    void aByteOrderMarkDoesNoHarm() {
        assertEquals(List.of(), Creatures.check("leshy.tree.json", (char) 0xFEFF + Creatures.text("leshy.tree.json")).errors());
    }

    @Test
    void aClipCarriesItsBodyByANumber() {
        final String body = Creatures.text("leshy.body.json").replace("\"gore\": { \"ticks\": 24,", "\"gore\": { \"ticks\": 24, \"carries\": \"far\",");
        final Checker.Result r = Checker.check("leshy.tree.json", Creatures.text("leshy.tree.json"), Creatures.vocabulary(), n -> n.equals("leshy.body.json") ? body : null);
        assertTrue(r.errors().contains("body (leshy.body.json): clips.gore.carries must be a number of blocks a tick, 0 or more"), r.errors().toString());
    }

    @Test
    void aBlowThatCouldNeverFallIsRefused() {
        final String text = Creatures.text("leshy.tree.json");
        final String back = text.replace("\"at\": \"hook\", \"until\": \"hook_end\"", "\"at\": \"hook_end\", \"until\": \"hook\"");
        final Checker.Result r = Checker.check("leshy.tree.json", back, Creatures.vocabulary(), n -> n.equals("leshy.body.json") ? Creatures.text(n) : null);
        assertTrue(r.errors().stream().anyMatch(e -> e.contains("comes before \"hook_end\", so it would never act")), r.errors().toString());
        final String body = Creatures.text("leshy.body.json").replace("\"hook\": 9, \"hook_end\": 13", "\"hook\": 0, \"hook_end\": 0");
        final Checker.Result s = Checker.check("leshy.tree.json", text, Creatures.vocabulary(), n -> n.equals("leshy.body.json") ? body : null);
        assertTrue(s.errors().stream().anyMatch(e -> e.contains("its last mark is where the clip begins")), s.errors().toString());
    }

    @Test
    void everyRuleInAListIsLookedAt() {
        final String text = Creatures.text("leshy.tree.json").replace("{ \"type\": \"cantrip:stun\", \"ticks\": 30 }", "[{ \"type\": \"nobody:has_this\" }]");
        final Checker.Result r = Checker.check("leshy.tree.json", text, Creatures.vocabulary(), n -> n.equals("leshy.body.json") ? Creatures.text(n) : null);
        assertTrue(r.warnings().stream().anyMatch(w -> w.contains(".then[1]") && w.contains("nobody:has_this")), r.warnings().toString());
    }

    @Test
    void seenARuleWhoseNameNobodyHereKnows() {
        final Json.Obj t = Creatures.raw("wisp.tree.json");
        ((Json.Obj) t.get("facts")).put("light", o("{\"type\": \"rule\", \"quantity\": {\"type\": \"faetouched:light_level\"}, \"range\": [0, 15]}"));
        assertTrue(String.join(",", Creatures.check("wisp.tree.json", t).warnings()).contains("facts.light.quantity: no rule \"faetouched:light_level\" is known here"));
    }

    @Test
    void refusedAKeyWrittenTwiceWithItsPlace() {
        final String text = Creatures.text("leshy.tree.json").replace("\"says\": \"Jogs.\",", "\"says\": \"Jogs.\", \"stays\": true,");
        assertTrue(Creatures.check("leshy.tree.json", text).errors().contains("hunt.jog: \"stays\" is written twice; the second would silently replace the first"));
    }

    @Test
    void refusedJsonThatCannotBeReadWithItsLine() {
        final Checker.Result r = Creatures.check("leshy.tree.json", "{\n  \"format\": 1,,\n}");
        assertTrue(r.errors().get(0).startsWith("the file: not JSON: line 2, column 15"), r.errors().toString());
    }

    @Test
    void seenTwoStatesThatWouldGoToAndFro() {
        final Json.Obj t = Creatures.raw("leshy.tree.json");
        door(t, "hunt.walk", "go", 1).put("when", "gap > 3");
        door(t, "hunt.jog", "go", 1).put("when", "gap < 5");
        assertTrue(String.join(",", Creatures.check("leshy.tree.json", t).warnings()).contains("go to and fro every tick"));
    }

    @Test
    void refusedAStateThatIsNeverLeft() {
        final Checker.Result r = Checker.check("x", "{\"format\": 1, \"start\": \"a\", \"facts\": {}, \"states\": {\"a\": {\"says\": \"a\", \"stays\": true}}}", Creatures.vocabulary(), n -> null);
        assertTrue(r.errors().contains("a: is never left: no door, \"then\", \"otherwise\" or \"most\" here or around it, and nothing in \"anytime\" can take it from here"), r.errors().toString());
    }

    @Test
    void refusedABodyWhoseClipHasNoLength() {
        final String body = Creatures.text("leshy.body.json").replace("\"gore\": { \"ticks\": 24,", "\"gore\": {");
        assertTrue(!body.equals(Creatures.text("leshy.body.json")));
        final Checker.Result r = Checker.check("leshy.tree.json", Creatures.text("leshy.tree.json"), Creatures.vocabulary(), n -> n.equals("leshy.body.json") ? body : null);
        assertTrue(r.errors().contains("body (leshy.body.json): clips.gore.ticks must be a whole number of ticks, 1 or more"), r.errors().toString());
    }

    @Test
    void refusedSteepGroundThatIsHalfSaid() {
        final String body = Creatures.text("leshy.body.json").replaceFirst("\\{", "{ \"steep\": { \"rise\": 6, \"within\": 8 },");
        final Checker.Result r = Checker.check("leshy.tree.json", Creatures.text("leshy.tree.json"), Creatures.vocabulary(), n -> n.equals("leshy.body.json") ? body : null);
        assertTrue(r.errors().contains("body (leshy.body.json): steep must have rise, within, level and ahead, each a number of blocks"), r.errors().toString());
    }

    @Test
    void refusedAFrontThatIsTurnedRound() {
        final String body = Creatures.text("leshy.body.json").replaceFirst("\\{", "{ \"front\": [0.6, 0.25],");
        final Checker.Result r = Checker.check("leshy.tree.json", Creatures.text("leshy.tree.json"), Creatures.vocabulary(), n -> n.equals("leshy.body.json") ? body : null);
        assertTrue(r.errors().contains("body (leshy.body.json): front must be [from, to] in blocks aside of its middle, the second the larger"), r.errors().toString());
    }

    private static Checker.Result way(final String way) {
        final String body = Creatures.text("leshy.body.json").replaceFirst("\\{", "{ \"way\": " + way + ",");
        return Checker.check("leshy.tree.json", Creatures.text("leshy.tree.json"), Creatures.vocabulary(), n -> n.equals("leshy.body.json") ? body : null);
    }

    @Test
    void aBodySaysHowItGoes() {
        assertTrue(way("{}").good(), () -> way("{}").errors().toString());
        final Checker.Result r = way("{ \"turn\": 7.5, \"wade\": 0, \"jump\": 0, \"dives\": 4 }");
        assertTrue(r.good(), () -> r.errors().toString());
        assertEquals(java.util.Map.of("turn", 7.5, "wade", 0.0, "jump", 0.0, "dives", 4.0), r.tree().body.way);
        assertEquals(List.of("body (leshy.body.json): way.turn must be a number above 0"), way("{ \"turn\": 0 }").errors());
        assertEquals(List.of("body (leshy.body.json): way.drop must be a number of blocks, 0 or more"), way("{ \"drop\": -1 }").errors());
        assertEquals(List.of("body (leshy.body.json): way.dives must be a number of times, 0 or more"), way("{ \"dives\": -1 }").errors());
        assertTrue(way("{ \"precision\": 0, \"search\": 100, \"eager\": 1 }").good());
        assertEquals(List.of("body (leshy.body.json): way.precision must be a number from 0 to 1"), way("{ \"precision\": 1.5 }").errors());
        assertEquals(List.of("body (leshy.body.json): way.search must be a number of places from 100 to 100000: about two thousand cost a millisecond"), way("{ \"search\": 20 }").errors());
        assertEquals(List.of("body (leshy.body.json): way.width is not known. There are: turn, length, drop, jump, wade, dives, precision, search, eager, climb, fly, leap, swim"), way("{ \"width\": 2 }").errors());
        assertEquals(List.of("body (leshy.body.json): way must be an object: {} for a body as its box and its paces say"), way("true").errors());
    }

    /** One that flies says so in its way, and then only what a flyer can use. */
    @Test
    void flies() {
        assertNull(way("{}").tree().body.fly);
        final Checker.Result r = way("{ \"turn\": 9, \"precision\": 0.5, \"fly\": { \"over\": 0, \"up\": 0.08 } }");
        assertTrue(r.good(), () -> r.errors().toString());
        assertEquals(java.util.Map.of("over", 0.0, "up", 0.08), r.tree().body.fly);
        assertTrue(way("{ \"fly\": {} }").good());
        assertEquals(List.of("body (leshy.body.json): way.fly must be an object: {} for one that flies by the numbers that are there"), way("{ \"fly\": true }").errors());
        assertEquals(List.of("body (leshy.body.json): way.fly.down must be a number above 0"), way("{ \"fly\": { \"down\": 0 } }").errors());
        assertEquals(List.of("body (leshy.body.json): way.fly.over must be a number of blocks, 0 or more"), way("{ \"fly\": { \"over\": -1 } }").errors());
        assertEquals(List.of("body (leshy.body.json): way.fly.search must be a number of places from 100 to 100000"), way("{ \"fly\": { \"search\": 5 } }").errors());
        assertEquals(List.of("body (leshy.body.json): way.fly.speed is not known. There are: over, up, down, gather, search"), way("{ \"fly\": { \"speed\": 5 } }").errors());
        assertEquals(List.of("body (leshy.body.json): way.drop is for one that walks, and way.fly says that it flies"), way("{ \"drop\": 2, \"fly\": {} }").errors());
        assertEquals(List.of("body (leshy.body.json): way.search is for one that walks: one that flies has way.fly.search"), way("{ \"search\": 2000, \"fly\": {} }").errors());
    }

    /** One that swims says so in its way, beside what is for walking, but not beside what says how else it goes through water. */
    @Test
    void swims() {
        assertNull(way("{}").tree().body.swim);
        final Checker.Result r = way("{ \"drop\": 4, \"dives\": 0, \"swim\": { \"draft\": 1.2, \"share\": 1, \"under\": 0 } }");
        assertTrue(r.good(), () -> r.errors().toString());
        assertEquals(java.util.Map.of("draft", 1.2, "share", 1.0, "under", 0.0), r.tree().body.swim);
        assertEquals(java.util.Map.of(), way("{ \"swim\": {} }").tree().body.swim);
        assertEquals(List.of("body (leshy.body.json): way.swim must be an object: {} for one that swims by the numbers that are there"), way("{ \"swim\": true }").errors());
        assertEquals(List.of("body (leshy.body.json): way.swim.draft must be a number above 0"), way("{ \"swim\": { \"draft\": 0 } }").errors());
        assertEquals(List.of("body (leshy.body.json): way.swim.share must be a number above 0, and no more than 1"), way("{ \"swim\": { \"share\": 1.5 } }").errors());
        assertEquals(List.of("body (leshy.body.json): way.swim.under must be a number of ticks, 0 or more"), way("{ \"swim\": { \"under\": -1 } }").errors());
        assertEquals(List.of("body (leshy.body.json): way.swim.speed is not known. There are: draft, share, up, down, under, out"), way("{ \"swim\": { \"speed\": 5 } }").errors());
        assertEquals(List.of("body (leshy.body.json): way.dives is for one that goes along the bottom, and way.swim says that it swims"), way("{ \"dives\": 4, \"swim\": {} }").errors());
        assertEquals(List.of("body (leshy.body.json): way.wade is for one that does not swim: way.swim.draft says how deep this one wades"), way("{ \"wade\": 1, \"swim\": {} }").errors());
        assertEquals(List.of("body (leshy.body.json): way.swim is for one that walks, and way.fly says that it flies"), way("{ \"swim\": {}, \"fly\": {} }").errors());
    }

    @Test
    void aBodySaysWhatMovesItHasOnItsWay() {
        final Checker.Result r = way("{ \"leap\": { \"near\": 4, \"far\": 12, \"up\": 4, \"down\": 0 }, \"climb\": { \"up\": 3, \"ticks\": 48 } }");
        assertTrue(r.good(), () -> r.errors().toString());
        assertEquals(java.util.Map.of("leap", java.util.Map.of("near", 4.0, "far", 12.0, "up", 4.0, "down", 0.0), "climb", java.util.Map.of("up", 3.0, "ticks", 48.0)), r.tree().body.moves);
        assertEquals(List.of("body (leshy.body.json): way.leap must be an object with \"far\", a number of blocks"), way("{ \"leap\": {} }").errors());
        assertEquals(List.of("body (leshy.body.json): way.climb must be an object with \"up\", a number of blocks"), way("{ \"climb\": 3 }").errors());
        assertEquals(List.of("body (leshy.body.json): way.climb.far is not known. There are: up, ticks, high, level, whole"), way("{ \"climb\": { \"up\": 3, \"far\": 2 } }").errors());
        assertEquals(List.of("body (leshy.body.json): way.climb.up must be a number above 0"), way("{ \"climb\": { \"up\": 0 } }").errors());
        assertEquals(List.of("body (leshy.body.json): way.leap.down must be a number 0 or above"), way("{ \"leap\": { \"far\": 8, \"down\": -1 } }").errors());
        assertEquals(List.of("body (leshy.body.json): way.leap.far must be at least a block more than way.leap.near, which is 1 where it is left out"), way("{ \"leap\": { \"far\": 4.5, \"near\": 4 } }").errors());
        assertTrue(way("{ \"leap\": { \"far\": 12, \"near\": 4, \"level\": 2.9, \"carried\": 2.8 }, \"climb\": { \"up\": 3, \"high\": 5, \"level\": 3, \"whole\": 0 } }").good());
        assertEquals(List.of("body (leshy.body.json): way.leap.carried must be no more than way.leap.near, which is 1 where it is left out: a leap goes through the air first"), way("{ \"leap\": { \"far\": 12, \"carried\": 2 } }").errors());
        assertEquals(List.of("body (leshy.body.json): way.climb.whole must be less than 0.5: no height is farther than that from a whole number of blocks"), way("{ \"climb\": { \"up\": 3, \"whole\": 0.5 } }").errors());
        assertEquals(List.of("body (leshy.body.json): way.climb.high must be a number above 0"), way("{ \"climb\": { \"up\": 3, \"high\": 0 } }").errors());
    }

    @Test
    void refusedADeclarationOfANameTakenAlready() {
        final List<String> faults = new ArrayList<>();
        try {
            Creatures.vocabulary().with("mine.declares.json", "{\"format\": 1, \"rules\": [\"cantrip:stun\"], \"tasks\": {\"face\": {\"says\": \"x\", \"ends\": false, \"settings\": {}}}}");
        } catch (final dev.acemagex.instinct.core.Vocabulary.Refused ex) {
            faults.addAll(ex.faults);
        }
        assertTrue(faults.contains("mine.declares.json: rules: \"cantrip:stun\" is declared already (test.declares.json)"), faults.toString());
        assertTrue(faults.contains("mine.declares.json: tasks.face: is declared already (the shelf)"), faults.toString());
    }

    @Test
    void aDeclaredTaskCanBeUsed() {
        final var v = Creatures.vocabulary().with("mine.declares.json", "{\"format\": 1, \"tasks\": {\"howl\": {\"says\": \"howls\", \"ends\": true, \"ticks\": 40, \"settings\": {\"loud\": \"number=1\"}}}}");
        final Checker.Result r = Checker.check("x", "{\"format\": 1, \"start\": \"a\", \"facts\": {}, \"states\": {\"a\": {\"says\": \"a\", \"do\": [{\"type\": \"howl\", \"loud\": 3}], \"then\": \"b\"}, \"b\": {\"says\": \"b\", \"stays\": true, \"go\": [{\"to\": \"a\", \"when\": \"time_here > 100\"}]}}}", v, n -> null);
        assertTrue(r.errors().contains("start: may begin in a, which does not stay: after a reload or a load it begins here, so every state it may begin in must stay"), r.errors().toString());
        assertTrue(r.errors().stream().noneMatch(e -> e.contains("howl")), r.errors().toString());
    }

    @Test
    void controlTheRandomRunSeesAStateTheCheckerCannotProveDead() {
        final Json.Obj t = Creatures.raw("leshy.tree.json");
        door(t, "hunt.sprint", "go", 0).put("when", "gap * gap < 0 - 1 and off < 25"); // past the checker's arithmetic
        final Checker.Result r = Creatures.check("leshy.tree.json", t);
        assertEquals(List.of(), r.errors());
        assertEquals(List.of("gore", "turn"), Wild.run(r.tree(), 200, 3000).unseen());
    }

    @Test
    void theCommandLineSaysGoodAndRefused() {
        final var buf = new java.io.ByteArrayOutputStream();
        final int code = dev.acemagex.instinct.tool.Main.run(new String[] {"check", Creatures.file("leshy.tree.json").toString()}, new java.io.PrintStream(buf, true, java.nio.charset.StandardCharsets.UTF_8));
        assertEquals(0, code, buf.toString());
        assertTrue(buf.toString(java.nio.charset.StandardCharsets.UTF_8).contains("good: 29 states, 24 facts"), buf.toString());
        assertTrue(Load.check(Creatures.file("wisp.tree.json"), List.of()).good());
    }
}
