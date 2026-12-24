package dev.acemagex.trellis.core.rules;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.acemagex.trellis.FakeHost;
import dev.acemagex.trellis.Recorded;
import dev.acemagex.trellis.TestData;
import dev.acemagex.trellis.core.rules.Defs.TierDef;
import dev.acemagex.trellis.core.rules.TileState.Top;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * Whole gardens, tick by tick, for the plant editor's preview ({@link Recorded}): a board tilled inside its edge, seeds put
 * in, and acts at their ticks. No pest comes by itself, since its way there is the game's path finding; one that has
 * reached its plant eats. Recorded: every tile that changes, what each act came to, and the timers now and then.
 */
class PreviewGardensTest {

    @Test
    void theRecordedGardensArePlayedAsTheyWere() {
        Recorded.hold("garden", c -> new Played(c).play());
    }

    /** One case. */
    private static final class Played implements GardenHost {
        private final JsonObject c;
        private final JsonArray lines = new JsonArray();
        private final GardenSession s;
        private boolean laid;
        private int pests;

        Played(final JsonObject c) {
            this.c = c;
            final GardenData data = Recorded.read(c).data();
            final int width = c.getAsJsonArray("board").get(0).getAsInt();
            final int depth = c.getAsJsonArray("board").get(1).getAsInt();
            final TierDef t = data.tier(c.get("tier").getAsInt()).orElseThrow();
            final boolean weeds = !c.has("weeds") || c.get("weeds").getAsBoolean();
            final TierDef played = new TierDef(t.tier(), t.introduces(), t.timer(), t.rounds(), weeds ? t.weeds() : Map.of(),
                    weeds ? t.weedInterval() : 0, Map.of(), 0, 0, t.defenceMultiplier(), t.board());
            s = new GardenSession(data, this, new BeginCheck.Plan(t.tier(), played, 0, 0, List.of()), width, depth, List.of(), c.get("seed").getAsLong());
            s.mana = c.has("mana") ? c.get("mana").getAsDouble() : data.settings().startMana();
            for (int i = 0; i < s.cells.length; i++) {
                final GardenSession.Cell cell = new GardenSession.Cell();
                cell.edge = i % width == 0 || i / width == 0 || i % width == width - 1 || i / width == depth - 1;
                cell.tilled = !cell.edge;
                s.cells[i] = cell;
            }
            if (c.has("rings")) for (final JsonElement r : c.getAsJsonArray("rings")) s.cells[s.index(tile(r))].ring = true;
            if (c.has("stand")) {
                for (final JsonElement e : c.getAsJsonArray("stand")) {
                    final JsonObject w = e.getAsJsonObject();
                    final GardenSession.Cell cell = s.cells[s.index(tile(w.get("at")))];
                    final Defs.WeedType type = data.weeds().get(TestData.id(w.get("weed").getAsString()));
                    cell.top = new Top.Weed(type.id(), type.health());
                    cell.weedNext = s.secs(type.fertility());
                }
            }
            for (int i = 0; i < s.cells.length; i++) s.sync(i);
            laid = true;
        }

        JsonElement play() {
            final JsonArray steps = c.getAsJsonArray("steps");
            final long ticks = c.get("ticks").getAsLong();
            final int every = c.get("sample").getAsInt();
            int next = 0;
            while (true) {
                for (; next < steps.size() && steps.get(next).getAsJsonObject().get("tick").getAsLong() == s.tick; next++) step(steps.get(next).getAsJsonObject());
                if (s.tick >= ticks || s.over) break;
                if (s.tick > 0 && s.tick % every == 0) sample();
                s.tick();
            }
            if (next < steps.size() && !s.over) throw new IllegalStateException("steps out of order, or after the last tick");
            sample();
            line("random " + Long.toUnsignedString(s.rng.state()));
            return lines;
        }

        private void step(final JsonObject st) {
            final Tile at = st.has("at") ? tile(st.get("at")) : null;
            final String what = st.get("do").getAsString();
            final GardenAct act = switch (what) {
                case "plant" -> {
                    final String species = TestData.id(st.get("species").getAsString());
                    final int round = st.has("round") ? st.get("round").getAsInt() : 0;
                    s.hand.merge(new GardenSession.Seed(species, round > 0, round), 1, Integer::sum);
                    yield new GardenAct.Plant(at, species, round > 0);
                }
                case "water" -> new GardenAct.Use(Kinds.Mode.WATERING_CAN, at);
                case "cut" -> new GardenAct.Use(Kinds.Mode.SCYTHE, at);
                case "harvest" -> new GardenAct.Use(Kinds.Mode.FIST, at);
                case "brush" -> new GardenAct.Brush(at, tile(st.get("with")));
                case "pest" -> null;
                default -> throw new IllegalArgumentException(what);
            };
            if (act == null) {
                final Defs.PestType type = s.data.pests().get(TestData.id(st.get("type").getAsString()));
                final PestState p = new PestState(new UUID(1, ++pests), type.id(), at.x(), at.z(), type.health(), false, null, 0);
                s.pests.put(p.id(), p);
                s.pestReport(p.id(), new PestState.Report.Eating(at));
                line("a pest at " + at.x() + "," + at.z());
                return;
            }
            final GardenAct.Outcome out = s.act(FakeHost.ALEX, act);
            line(what + " " + at.x() + "," + at.z() + ": " + (out.applied() ? "done" : out.reason()));
        }

        private void sample() {
            final StringBuilder hand = new StringBuilder();
            s.hand.forEach((seed, n) -> hand.append(' ').append(seed.species()).append(seed.bred() ? "*" + seed.round() : "").append(" x").append(n));
            line("mana " + Recorded.number(s.mana) + " shown " + s.view().mana() + ", can " + s.available(Kinds.Mode.WATERING_CAN) + ", scythe "
                    + s.available(Kinds.Mode.SCYTHE) + ", weeds due " + Recorded.number(s.weedAcc) + ", hand" + hand);
            for (int i = 0; i < s.cells.length; i++) {
                final GardenSession.Cell cell = s.cells[i];
                final String at = s.at(i).x() + "," + s.at(i).z();
                if (cell.top instanceof Top.Weed) line("  " + at + " spreads at " + cell.weedNext);
                final GardenSession.Plant p = cell.plant;
                if (p != null) line("  " + at + " grown " + p.prog + " water " + p.water + " dry " + p.dryTicks + " pollination " + (p.poll == null ? 0 : p.poll.left));
            }
            final String meals = s.pests.values().stream().filter(p -> p.eating() != null)
                    .map(p -> " " + p.eating().x() + "," + p.eating().z() + " " + Recorded.number(p.meal())).collect(Collectors.joining());
            if (!meals.isEmpty()) line("  meals" + meals);
        }

        private void line(final String what) {
            lines.add(s.tick + ": " + what);
        }

        private static Tile tile(final JsonElement at) {
            return new Tile(at.getAsJsonArray().get(0).getAsInt(), at.getAsJsonArray().get(1).getAsInt());
        }

        // ---- the host

        @Override
        public Set<UUID> holders() {
            return Set.of(FakeHost.ALEX);
        }

        @Override
        public void place(final Tile at, final TileState t, final boolean shown) {
            if (!laid) return;
            final StringBuilder out = new StringBuilder(at.x() + "," + at.z() + " is " + (t.edge() ? "edge" : "tilled") + (t.ring() ? " ring" : ""));
            if (t.top() instanceof Top.Plant p) {
                out.append(" plant ").append(p.species()).append(' ').append(p.stage()).append(p.dry() ? " dry" : "").append(p.pollinating() ? " pollinating" : "")
                        .append(p.enchanted() ? " enchanted" : "").append(p.defended() ? " defended" : "").append(p.magical() ? " magical" : "");
            } else if (t.top() instanceof Top.Weed w) {
                out.append(" weed ").append(w.type()).append(' ').append(w.health());
            }
            line(out.toString());
        }

        @Override
        public void spawnPest(final PestState pest) {
            throw new IllegalStateException("no pest comes by itself here");
        }

        @Override
        public void removePest(final UUID pest, final boolean shown) {
        }

        @Override
        public void send(final GardenView view) {
        }

        @Override
        public void win(final Set<String> unlocked) {
            line("won " + String.join(" ", unlocked));
        }

        @Override
        public void fail(final String reasonKey) {
        }
    }
}
