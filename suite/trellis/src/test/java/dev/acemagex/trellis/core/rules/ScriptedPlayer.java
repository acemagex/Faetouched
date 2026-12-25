package dev.acemagex.trellis.core.rules;

import dev.acemagex.trellis.FakeHost;
import dev.acemagex.trellis.core.rules.GardenAct.Brush;
import dev.acemagex.trellis.core.rules.GardenAct.Buy;
import dev.acemagex.trellis.core.rules.GardenAct.HitPest;
import dev.acemagex.trellis.core.rules.GardenAct.Plant;
import dev.acemagex.trellis.core.rules.GardenAct.Use;
import dev.acemagex.trellis.core.rules.Kinds.Mechanic;
import dev.acemagex.trellis.core.rules.Kinds.Mode;
import dev.acemagex.trellis.core.rules.Kinds.Purchase;
import dev.acemagex.trellis.core.rules.TileState.Top;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * A simulated player for the scripted sessions, after the numbers check's {@code player2.js} with its rules brought to
 * the author's present ones (the touchable edge, the third round's placements, magic only for a seed bred here). It
 * decides every {@code every} seconds: up to {@code acts} tile acts (planting and brushing cost 2) and up to 4 fist hits.
 * Unlike the model's player it does not walk: it reaches every tile, so it is a little quicker than the check's prompt
 * player. It plans the brushes from the pair table, keeps two adjacent tiles for each pair, plants its other seeds for
 * income, harvests what is ripe and not kept, waters what would dry before it looks again (defended and pollinating
 * plants first), speeds ordinary plants with charges to spare, and cuts weeds next to plants first.
 */
final class ScriptedPlayer {

    /** How it plays. */
    record Style(int every, int acts, boolean water, boolean pests, boolean scythe, double miss) {
        static final Style PROMPT = new Style(1, 2, true, true, true, 0);
        static final Style NEVER_WATERS = new Style(1, 2, false, true, true, 0);
        static final Style IGNORES_PESTS = new Style(1, 2, true, false, true, 0);
        static final Style NEVER_SCYTHES = new Style(1, 2, true, true, false, 0);
    }

    /** One brush of the plan: the child and its two parents' species. */
    record Step(String child, String a, String b) {
    }

    final GardenSession s;
    final Style style;
    final Random r;
    final List<Step> plan;
    final Map<Integer, Tile> slotA = new HashMap<>();
    final Map<Integer, Tile> slotB = new HashMap<>();
    final Map<Tile, Boolean> kept = new LinkedHashMap<>();
    Tile defendTile;
    int budget;

    ScriptedPlayer(final GardenSession s, final Style style, final long seed) {
        this.s = s;
        this.style = style;
        this.r = new Random(seed);
        this.plan = plan(s);
        final int cx = s.width() / 2 - 1;
        final int cz = s.depth() / 2 - 1;
        for (int j = 0; j < plan.size(); j++) {
            slotA.put(j, free(cx - 1, cz - 2 + 2 * j, null));
            slotB.put(j, free(cx, cz - 2 + 2 * j, slotA.get(j)));
            kept.put(slotA.get(j), true);
            kept.put(slotB.get(j), true);
        }
        defendTile = free(cx + 2, cz, null);
        kept.put(defendTile, true);
    }

    /** The brushes that reach the tier's round from the four, in order (the earliest way to each species). */
    static List<Step> plan(final GardenSession s) {
        final Map<String, Integer> round = new HashMap<>();
        final Map<String, Step> how = new HashMap<>();
        for (final String sp : s.four) round.put(sp, 0);
        boolean changed = true;
        while (changed) {
            changed = false;
            for (final GardenData.PairTable.Pair p : s.data.pairs().all()) {
                if (!round.containsKey(p.a()) || !round.containsKey(p.b()) || round.containsKey(p.child())) continue;
                round.put(p.child(), Math.max(round.get(p.a()), round.get(p.b())) + 1);
                how.put(p.child(), new Step(p.child(), p.a(), p.b()));
                changed = true;
            }
        }
        String goal = null;
        for (final Map.Entry<String, Integer> e : round.entrySet()) {
            if (e.getValue() < s.rounds()) continue;
            if (goal == null || e.getValue() < round.get(goal) || (e.getValue().equals(round.get(goal))
                    && s.sp(e.getKey()).fertility() < s.sp(goal).fertility())) goal = e.getKey();
        }
        final List<Step> out = new ArrayList<>();
        add(goal, how, out);
        return out;
    }

    private static void add(final String sp, final Map<String, Step> how, final List<Step> out) {
        final Step st = how.get(sp);
        if (st == null || out.contains(st)) return;
        add(st.a(), how, out);
        add(st.b(), how, out);
        out.add(st);
    }

    private Tile free(final int x, final int z, final Tile beside) {
        Tile best = null;
        double bd = Double.MAX_VALUE;
        for (int zz = 1; zz < s.depth() - 1; zz++) {
            for (int xx = 1; xx < s.width() - 1; xx++) {
                final Tile t = new Tile(xx, zz);
                if (kept.containsKey(t) || s.tile(t).top() instanceof Top.Obstacle) continue;
                if (beside != null && !t.adjacent(beside)) continue;
                final double d = Math.hypot(xx - x, zz - z);
                if (d < bd) {
                    bd = d;
                    best = t;
                }
            }
        }
        if (best == null && beside != null) return free(x, z, null);
        return best;
    }

    private boolean done(final String child) {
        if (s.grown().contains(child)) return true;
        for (final GardenSession.Seed k : s.hand.keySet()) if (k.bred() && k.species().equals(child)) return true;
        for (final GardenSession.Poll p : s.polls) if (p.child.equals(child)) return true;
        for (final GardenSession.Cell c : s.cells) if (c.plant != null && c.plant.bred && c.plant.species.equals(child)) return true;
        return false;
    }

    private boolean act(final GardenAct a, final int cost) {
        if (budget < cost) return false;
        if (style.miss() > 0 && r.nextDouble() < style.miss()) return false;
        final boolean ok = s.act(FakeHost.ALEX, a).applied();
        if (ok) budget -= cost;
        return ok;
    }

    private long ttd(final int i) {
        final GardenSession.Plant pl = s.cells[i].plant;
        return pl.dry ? -1 : pl.water / s.drain(i);
    }

    /** One decision. */
    void decide() {
        budget = style.acts();
        if (style.pests()) {
            int hits = 0;
            for (final PestState p : List.copyOf(s.pests())) {
                while (hits < 4 && s.pest(p.id()).isPresent() && !s.pest(p.id()).get().under()) {
                    s.act(FakeHost.ALEX, new HitPest(p.id()));
                    hits++;
                }
            }
        }
        final long look = (long) (style.every() + 1) * GardenSession.TPS;
        // 0. raise the watering can while the mana beyond the next brushes allows (the model's player took raises too)
        if (style.water()) {
            final GardenSession.Charge can = s.charges[1];
            final double price = s.settings.prices().raise() * (can.raises + 1);
            if (can.cap < s.settings.maxCap() && s.mana - price >= reserve()) act(new Buy(Purchase.RAISE, Mode.WATERING_CAN), 1);
        }
        // 1. water what would dry before the next look, the most precious first; then cut the weeds draining the kept plants
        if (style.water()) {
            final List<Integer> due = new ArrayList<>();
            for (int i = 0; i < s.cells.length; i++) if (s.cells[i].plant != null && ttd(i) <= look && worth(i) >= 2) due.add(i);
            due.sort(Comparator.comparingInt(this::worth).reversed());
            for (final int i : due) {
                if (s.available(Mode.WATERING_CAN) == 0 && worth(i) >= 3 && s.data.mechanicsAt(s.tier).contains(Mechanic.SPARES)) {
                    s.act(FakeHost.ALEX, new Buy(Purchase.SPARE, Mode.WATERING_CAN));
                }
                act(new Use(Mode.WATERING_CAN, s.at(i)), 1);
            }
        }
        // 2. brush the next pair when both are ready
        for (int j = 0; j < plan.size(); j++) {
            final Step st = plan.get(j);
            if (done(st.child())) continue;
            final int a = s.index(slotA.get(j));
            final int b = s.index(slotB.get(j));
            if (s.harvestable(a) && s.harvestable(b)) act(new Brush(slotA.get(j), slotB.get(j)), 2);
        }
        // 3. bred seeds to their slot (a parent of a later brush) or to the defence tile
        for (final GardenSession.Seed k : List.copyOf(s.hand.keySet())) {
            if (!k.bred()) continue;
            Tile to = defendTile;
            for (int j = 0; j < plan.size(); j++) {
                if (done(plan.get(j).child())) continue;
                if (plan.get(j).a().equals(k.species())) to = slotA.get(j);
                else if (plan.get(j).b().equals(k.species())) to = slotB.get(j);
            }
            prepAndPlant(to, k.species(), true);
        }
        // 3b. the weeds draining kept plants, then the ordinary plants about to dry (the model's order: water 90+,
        // brush 89, bred seeds 88, weeds by a defended or pollinating plant 86, parents 80, other weeds by plants 72)
        if (style.scythe()) {
            for (int i = 0; i < s.cells.length; i++) {
                if (!(s.cells[i].top instanceof Top.Weed)) continue;
                int touches = 0;
                for (final int n : s.nbrs(i)) if (s.cells[n].plant != null) touches = Math.max(touches, worth(n));
                if (touches >= 2) act(new Use(Mode.SCYTHE, s.at(i)), 1);
            }
        }
        if (style.water()) {
            for (int i = 0; i < s.cells.length; i++) {
                if (s.cells[i].plant != null && ttd(i) <= look && worth(i) < 2) act(new Use(Mode.WATERING_CAN, s.at(i)), 1);
            }
        }
        // 4. brought parents onto their slots
        for (int j = 0; j < plan.size(); j++) {
            final Step st = plan.get(j);
            if (done(st.child())) continue;
            if (s.four.contains(st.a())) prepAndPlant(slotA.get(j), st.a(), false);
            if (s.four.contains(st.b())) prepAndPlant(slotB.get(j), st.b(), false);
        }
        // 5. weeds next to plants
        if (style.scythe()) {
            for (int i = 0; i < s.cells.length; i++) {
                if (!(s.cells[i].top instanceof Top.Weed)) continue;
                boolean touches = false;
                for (final int n : s.nbrs(i)) touches |= s.cells[n].plant != null;
                if (touches) act(new Use(Mode.SCYTHE, s.at(i)), 1);
            }
        }
        // 6. income: harvest what is ripe and not kept, plant spare brought seeds beside their own kind
        for (int i = 0; i < s.cells.length; i++) {
            if (kept.containsKey(s.at(i)) || !s.harvestable(i)) continue;
            act(new Use(Mode.FIST, s.at(i)), 1);
        }
        for (final GardenSession.Seed k : List.copyOf(s.hand.keySet())) {
            if (k.bred() || neededForSlot(k.species()) || plantsOutsideSlots() >= 6) continue;
            final Tile t = incomeTile(k.species());
            if (t != null) prepAndPlant(t, k.species(), false);
        }
        // 7. summon when there is no income and the next brush is out of reach
        final boolean seeds = s.hand.keySet().stream().anyMatch(k -> !k.bred());
        if (!seeds && s.mana >= s.settings.prices().summon() && plantsOutsideSlots() < 2) act(new Buy(Purchase.SUMMON, null), 1);
        // 8. other weeds, and boosts with charges to spare
        if (style.scythe()) {
            for (int i = 0; i < s.cells.length && s.available(Mode.SCYTHE) > 1; i++) {
                if (s.cells[i].top instanceof Top.Weed) act(new Use(Mode.SCYTHE, s.at(i)), 1);
            }
        }
        if (style.water()) {
            for (int i = 0; i < s.cells.length && s.available(Mode.WATERING_CAN) > 2; i++) {
                final GardenSession.Plant pl = s.cells[i].plant;
                if (pl != null && !pl.magical && !pl.dry && pl.poll == null && pl.prog < s.ripe(pl.species)) {
                    act(new Use(Mode.WATERING_CAN, s.at(i)), 1);
                }
            }
        }
    }

    /** The mana the brushes still to come will cost. */
    private double reserve() {
        double r = 0;
        for (final Step st : plan) if (!done(st.child())) r += s.settings.prices().brushPerDifficulty() * s.sp(st.child()).difficulty();
        return r;
    }

    private int plantsOutsideSlots() {
        int n = 0;
        for (int i = 0; i < s.cells.length; i++) if (s.cells[i].plant != null && !kept.containsKey(s.at(i))) n++;
        return n;
    }

    private boolean neededForSlot(final String sp) {
        for (int j = 0; j < plan.size(); j++) {
            if (done(plan.get(j).child())) continue;
            if ((plan.get(j).a().equals(sp) && s.plantAt(slotA.get(j)) == null) || (plan.get(j).b().equals(sp) && s.plantAt(slotB.get(j)) == null)) {
                return true;
            }
        }
        return false;
    }

    private Tile incomeTile(final String sp) {
        Tile best = null;
        double bd = Double.MAX_VALUE;
        final int cx = s.width() / 2;
        final int cz = s.depth() / 2;
        for (int i = 0; i < s.cells.length; i++) {
            final Tile t = s.at(i);
            final GardenSession.Cell c = s.cells[i];
            if (c.edge || kept.containsKey(t) || c.plant != null || c.top instanceof Top.Obstacle) continue;
            if (c.top instanceof Top.Weed && !style.scythe()) continue;
            double d = Math.hypot(t.x() - cx, t.z() - cz) + (c.top instanceof Top.None ? 0 : 2) + (c.tilled ? 0 : 1);
            for (final int n : s.nbrs(i)) if (s.cells[n].plant != null && s.cells[n].plant.species.equals(sp)) d -= 3;
            if (d < bd) {
                bd = d;
                best = t;
            }
        }
        return best;
    }

    private void prepAndPlant(final Tile t, final String sp, final boolean bred) {
        if (t == null) return;
        final int i = s.index(t);
        final GardenSession.Cell c = s.cells[i];
        if (c.plant != null) return;
        final boolean has = s.hand.entrySet().stream().anyMatch(e -> e.getKey().species().equals(sp) && e.getKey().bred() == bred && e.getValue() > 0);
        if (!has) return;
        if (c.top instanceof Top.Weed || c.top instanceof Top.Grass) {
            if (style.scythe() || c.top instanceof Top.Grass) act(new Use(Mode.SCYTHE, t), 1);
            return;
        }
        if (c.top instanceof Top.Rock || !c.tilled) {
            act(new Use(Mode.MATTOCK, t), 1);
            return;
        }
        act(new Plant(t, sp, bred), 2);
    }

    private int worth(final int i) {
        final GardenSession.Plant pl = s.cells[i].plant;
        if (pl.defended) return 4;
        if (pl.poll != null) return 3;
        return kept.containsKey(s.at(i)) ? 2 : 1;
    }

    /** The last unwon run's state at its end, for tracing a loss. */
    static String lastTrace = "";

    /** Plays until the win, the timer or {@code limit} seconds; returns the second of the win, or -1. */
    static int play(final GardenSession s, final Style style, final long seed, final int limitSeconds) {
        return play(s, style, seed, limitSeconds, () -> { });
    }

    /** The same, with something to do after each tick. */
    static int play(final GardenSession s, final Style style, final long seed, final int limitSeconds, final Runnable each) {
        final ScriptedPlayer p = new ScriptedPlayer(s, style, seed);
        final int cx = s.width() / 2;
        final StringBuilder events = new StringBuilder();
        for (int sec = 0; sec < limitSeconds; sec++) {
            if (s.over()) break;
            if (sec % style.every() == 0) p.decide();
            PestWalker.step(s, cx, s.depth() / 2.0);
            for (int t = 0; t < GardenSession.TPS && !s.over(); t++) {
                final GardenSession.Plant[] before = new GardenSession.Plant[s.cells.length];
                for (int i = 0; i < s.cells.length; i++) before[i] = s.cells[i].plant;
                s.tick();
                each.run();
                for (int i = 0; i < s.cells.length; i++) {
                    if (before[i] != null && s.cells[i].plant == null && events.length() < 900) {
                        events.append(' ').append(before[i].dry ? "wilted " : "eaten ").append(before[i].species.substring(before[i].species.indexOf(':') + 1))
                                .append(before[i].defended ? "(defended)" : "").append('@').append(s.tick / GardenSession.TPS).append(';');
                    }
                }
            }
            if (s.over()) return sec + 1;
        }
        final StringBuilder b = new StringBuilder("plan " + p.plan + "; mana " + Math.round(s.mana) + "; hand " + s.hand + "; grown " + s.grown()
                + "; polls " + s.polls.size() + "; slots");
        for (int j = 0; j < p.plan.size(); j++) {
            final GardenSession.Plant a = s.plantAt(p.slotA.get(j));
            final GardenSession.Plant bb = s.plantAt(p.slotB.get(j));
            b.append(" [").append(a == null ? "-" : a.species + "@" + a.prog).append(", ").append(bb == null ? "-" : bb.species + "@" + bb.prog).append("]");
        }
        final GardenSession.Plant d = s.plantAt(p.defendTile);
        b.append("; defend ").append(d == null ? "-" : d.species + "@" + d.prog + (d.dry ? " dry" : "")).append(";").append(events);
        lastTrace = b.toString();
        return -1;
    }
}
