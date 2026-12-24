package dev.acemagex.trellis.core.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.acemagex.trellis.FakeHost;
import dev.acemagex.trellis.TestData;
import dev.acemagex.trellis.Twin;
import dev.acemagex.trellis.core.rules.Kinds.Mode;
import dev.acemagex.trellis.core.rules.Kinds.Purchase;
import dev.acemagex.trellis.core.rules.TileState.Top;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

/**
 * The boards shared with the plant editor's copy of these rules (visualizer/src/shared/garden/session.ts): each is set up,
 * played with its acts and looked at on the ticks it names, and must answer what is recorded beside it.
 */
class TwinBoardsTest {

    @TestFactory
    Stream<DynamicTest> everyBoardAnswersAsRecorded() {
        return Twin.names("board-").stream().map(name -> DynamicTest.dynamicTest(name, () -> Twin.check(name, play(Twin.read(name)))));
    }

    @Test
    void whatAPlantLeavesIsAsRecorded() {
        final JsonArray stages = new JsonArray();
        for (int stage = 0; stage <= 3; stage++) {
            final Leaves l = Leaves.of(stage);
            final JsonObject o = new JsonObject();
            o.addProperty("stage", stage);
            o.addProperty("seeds", l.seeds());
            o.addProperty("produce", l.produce());
            stages.add(o);
        }
        final JsonObject out = new JsonObject();
        out.add("stages", stages);
        Twin.check("leaves", out);
    }

    private static JsonObject play(final JsonObject c) {
        final FakeHost host = new FakeHost();
        final GardenSession s = GardenSession.resume(board(c), TestData.data(), host);
        final List<JsonObject> acts = objects(c.getAsJsonArray("acts"));
        final TreeSet<Long> look = new TreeSet<>();
        c.getAsJsonArray("look").forEach(t -> look.add(t.getAsLong()));
        final List<Pest> came = new ArrayList<>();
        final JsonElement[] refused = new JsonElement[acts.size()];
        final JsonArray frames = new JsonArray();
        // counted apart from the garden's own ticks, which stand still once it is over
        for (long t = 0; t <= look.last(); t++) {
            for (int k = 0; k < acts.size(); k++) {
                if (acts.get(k).get("at").getAsLong() == t) refused[k] = act(s, acts.get(k), came);
                arrivals(s, came);
            }
            if (look.contains(t)) frames.add(frame(s, came));
            if (t < look.last()) s.tick();
            arrivals(s, came);
        }
        final JsonObject out = new JsonObject();
        final JsonArray said = new JsonArray();
        for (int k = 0; k < refused.length; k++) {
            assertTrue(refused[k] != null, "act " + k + " is after the last tick looked at");
            said.add(refused[k]);
        }
        out.add("refused", said);
        out.addProperty("won", host.won != null);
        out.add("grown", list(new TreeSet<>(s.grown())));
        out.add("frames", frames);
        return out;
    }

    /** A pest in the order it came: a case names one by its number, since its own ID is a random one. */
    private record Pest(UUID id, String type) {
    }

    private static void arrivals(final GardenSession s, final List<Pest> came) {
        for (final PestState p : s.pests()) {
            if (came.stream().noneMatch(o -> o.id().equals(p.id()))) came.add(new Pest(p.id(), p.type()));
        }
    }

    // ---- setting a board up --------------------------------------------------------------------------------------

    private static GardenState board(final JsonObject c) {
        final GardenData data = TestData.data();
        final int width = c.get("width").getAsInt();
        final int depth = c.get("depth").getAsInt();
        final GardenState.CellRec[] cells = new GardenState.CellRec[width * depth];
        for (int i = 0; i < cells.length; i++) {
            cells[i] = new GardenState.CellRec(edge(i, width, depth), false, false, 0, 0, "", 0, Optional.empty());
        }
        for (final JsonObject t : objects(c.getAsJsonArray("tiles"))) {
            final int i = t.get("z").getAsInt() * width + t.get("x").getAsInt();
            cells[i] = cell(t, edge(i, width, depth), data);
        }
        final List<GardenState.ChargeRec> charges = new ArrayList<>();
        for (int k = 0; k < 3; k++) charges.add(new GardenState.ChargeRec(data.settings().cap(k), 0, 0, List.of()));
        final List<GardenState.SeedRec> hand = new ArrayList<>();
        if (c.has("hand")) {
            for (final JsonObject h : objects(c.getAsJsonArray("hand"))) {
                hand.add(new GardenState.SeedRec(h.get("species").getAsString(), h.get("bred").getAsBoolean(), h.get("round").getAsInt(), h.get("count").getAsInt()));
            }
        }
        final List<String> four = c.getAsJsonArray("four").asList().stream().map(JsonElement::getAsString).toList();
        return new GardenState(
                new GardenState.Meta(GardenState.FORMAT, width, depth, c.get("tier").getAsInt(), four, c.get("seed").getAsLong(), 0, false, 0),
                new GardenState.Economy(c.has("mana") ? c.get("mana").getAsDouble() : data.settings().startMana(),
                        c.has("trowel_uses") ? c.get("trowel_uses").getAsInt() : 0, 0, 0, charges, hand, List.of()),
                List.of(cells), List.of(), List.of());
    }

    private static boolean edge(final int i, final int width, final int depth) {
        final int x = i % width;
        final int z = i / width;
        return x == 0 || z == 0 || x == width - 1 || z == depth - 1;
    }

    private static GardenState.CellRec cell(final JsonObject t, final boolean edge, final GardenData data) {
        final boolean ring = is(t, "ring");
        if (t.has("plant")) {
            final JsonObject p = t.getAsJsonObject("plant");
            final Defs.Species sp = data.species(p.get("species").getAsString()).orElseThrow();
            final long ripe = 3 * ticks(sp.growth());
            final long prog = Math.round(ripe * (p.has("grown") ? p.get("grown").getAsDouble() : 0));
            final boolean bred = is(p, "bred");
            final int round = p.has("round") ? p.get("round").getAsInt() : bred ? 1 : 0;
            return new GardenState.CellRec(edge, true, ring, 0, 0, "", 0, Optional.of(new GardenState.PlantRec(sp.id(), prog,
                    ticks(sp.water()), 0, false, ring, bred, bred, round, bred && prog < ripe)));
        }
        if (t.has("weed")) {
            final Defs.WeedType w = data.weeds().get(t.get("weed").getAsString());
            return new GardenState.CellRec(edge, is(t, "tilled"), ring, 4, w.health(), w.id(), ticks(w.fertility()), Optional.empty());
        }
        final int kind = t.has("rock") ? 1 : t.has("grass") ? 2 : is(t, "obstacle") ? 3 : 0;
        final int n = kind == 1 ? t.get("rock").getAsInt() : kind == 2 ? t.get("grass").getAsInt() - 1 : 0;
        return new GardenState.CellRec(edge, is(t, "tilled"), ring, kind, n, "", 0, Optional.empty());
    }

    private static boolean is(final JsonObject o, final String key) {
        return o.has(key) && o.get(key).getAsBoolean();
    }

    private static long ticks(final double seconds) {
        return Math.round(seconds * GardenSession.TPS);
    }

    // ---- the acts ------------------------------------------------------------------------------------------------

    /** Why it was refused, or JSON's null for done. */
    private static JsonElement act(final GardenSession s, final JsonObject a, final List<Pest> came) {
        final GardenAct act = switch (a.get("do").getAsString()) {
            case "use" -> new GardenAct.Use(mode(a), tile(a));
            case "brush" -> new GardenAct.Brush(tile(a.getAsJsonObject("a")), tile(a.getAsJsonObject("b")));
            case "trowel" -> new GardenAct.Trowel(tile(a.getAsJsonObject("from")), tile(a.getAsJsonObject("to")));
            case "plant" -> new GardenAct.Plant(tile(a), a.get("species").getAsString(), a.get("bred").getAsBoolean());
            case "buy" -> new GardenAct.Buy(Kinds.parse(Purchase.class, a.get("what").getAsString()), mode(a));
            case "hit" -> new GardenAct.HitPest(pest(a, came));
            case "pest" -> {
                s.testAddPest(a.get("type").getAsString(), a.get("x").getAsDouble(), a.get("z").getAsDouble());
                yield null;
            }
            case "eat" -> {
                s.pestReport(pest(a, came), new PestState.Report.Eating(tile(a)));
                yield null;
            }
            case "leave" -> {
                s.pestReport(pest(a, came), new PestState.Report.StoppedEating());
                yield null;
            }
            default -> throw new IllegalArgumentException("no act " + a);
        };
        if (act == null) return JsonNull.INSTANCE;
        final GardenAct.Outcome o = s.act(FakeHost.ALEX, act);
        return o.applied() ? JsonNull.INSTANCE : new JsonPrimitive(o.reason());
    }

    private static Mode mode(final JsonObject a) {
        return a.has("mode") ? Kinds.parse(Mode.class, a.get("mode").getAsString()) : null;
    }

    private static Tile tile(final JsonObject o) {
        return new Tile(o.get("x").getAsInt(), o.get("z").getAsInt());
    }

    private static UUID pest(final JsonObject a, final List<Pest> came) {
        final int k = a.get("pest").getAsInt();
        return k < came.size() ? came.get(k).id() : new UUID(9, k);
    }

    // ---- what is looked at ---------------------------------------------------------------------------------------

    private static JsonObject frame(final GardenSession s, final List<Pest> came) {
        final JsonObject f = new JsonObject();
        f.addProperty("tick", s.tick);
        f.addProperty("mana", s.mana);
        f.addProperty("over", s.over());
        final JsonArray hand = new JsonArray();
        for (final Map.Entry<GardenSession.Seed, Integer> e : s.hand.entrySet()) {
            final GardenSession.Seed d = e.getKey();
            hand.add(d.species() + " " + (d.bred() ? "bred" : "brought") + " " + d.round() + " x" + e.getValue());
        }
        f.add("hand", hand);
        final JsonArray charges = new JsonArray();
        for (final Mode m : Mode.CHARGED) charges.add(two(s.available(m), s.charges[m.chargeIndex()].cap));
        f.add("charges", charges);
        final JsonArray plants = new JsonArray();
        final JsonArray weeds = new JsonArray();
        for (int i = 0; i < s.cells.length; i++) {
            final GardenSession.Cell c = s.cells[i];
            if (c.top instanceof Top.Weed w) {
                final JsonObject o = new JsonObject();
                o.add("at", at(s.at(i)));
                o.addProperty("type", w.type());
                o.addProperty("health", w.health());
                o.addProperty("next", c.weedNext);
                weeds.add(o);
            }
            if (c.plant != null) plants.add(plant(s, i, c.plant));
        }
        f.add("plants", plants);
        f.add("weeds", weeds);
        final JsonArray pests = new JsonArray();
        for (final Pest known : came) pests.add(pest(known, s.pest(known.id())));
        f.add("pests", pests);
        final JsonArray polls = new JsonArray();
        for (final GardenSession.Poll p : s.polls) {
            final JsonObject o = new JsonObject();
            o.add("a", at(p.a));
            o.add("b", at(p.b));
            o.addProperty("child", p.child);
            o.addProperty("left", p.left);
            o.addProperty("round", p.round);
            polls.add(o);
        }
        f.add("polls", polls);
        return f;
    }

    private static JsonObject plant(final GardenSession s, final int i, final GardenSession.Plant p) {
        final Top.Plant drawn = (Top.Plant) s.state(i).top();
        assertEquals(p.species, drawn.species());
        final JsonObject o = new JsonObject();
        o.add("at", at(s.at(i)));
        o.addProperty("species", p.species);
        o.addProperty("stage", drawn.stage());
        o.addProperty("prog", p.prog);
        o.addProperty("water", p.water);
        o.addProperty("dry", p.dry);
        o.addProperty("dry_ticks", p.dryTicks);
        o.addProperty("enchanted", p.enchanted);
        o.addProperty("magical", p.magical);
        o.addProperty("defended", p.defended);
        o.addProperty("pollinating", p.poll != null);
        o.addProperty("round", p.round);
        o.addProperty("drain", s.drain(i));
        o.addProperty("group", s.harvestable(i) ? s.group(i).size() : 0);
        return o;
    }

    private static JsonObject pest(final Pest known, final Optional<PestState> now) {
        final JsonObject o = new JsonObject();
        o.addProperty("type", known.type());
        o.addProperty("health", now.map(PestState::health).orElse(0));
        o.addProperty("under", now.map(PestState::under).orElse(false));
        o.add("eating", now.map(PestState::eating).map(TwinBoardsTest::at).map(JsonElement.class::cast).orElse(JsonNull.INSTANCE));
        o.addProperty("meal", now.map(PestState::meal).orElse(0.0));
        o.addProperty("gone", now.isEmpty());
        return o;
    }

    private static JsonArray at(final Tile t) {
        return two(t.x(), t.z());
    }

    private static JsonArray two(final int a, final int b) {
        final JsonArray out = new JsonArray();
        out.add(a);
        out.add(b);
        return out;
    }

    private static JsonArray list(final Iterable<String> of) {
        final JsonArray out = new JsonArray();
        of.forEach(out::add);
        return out;
    }

    private static List<JsonObject> objects(final JsonArray a) {
        return a.asList().stream().map(JsonElement::getAsJsonObject).toList();
    }
}
