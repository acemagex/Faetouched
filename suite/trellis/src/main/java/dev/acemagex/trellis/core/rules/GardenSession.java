package dev.acemagex.trellis.core.rules;

import dev.acemagex.trellis.core.rules.Defs.PestType;
import dev.acemagex.trellis.core.rules.Defs.Settings;
import dev.acemagex.trellis.core.rules.Defs.Species;
import dev.acemagex.trellis.core.rules.Defs.TierDef;
import dev.acemagex.trellis.core.rules.Defs.WeedType;
import dev.acemagex.trellis.core.rules.Kinds.EndKind;
import dev.acemagex.trellis.core.rules.Kinds.Mechanic;
import dev.acemagex.trellis.core.rules.Kinds.Mode;
import dev.acemagex.trellis.core.rules.TileState.Top;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

/**
 * One garden session: the board and everything on it, run by its host (the contract's "The boundary, as an interface";
 * suite/trellis/docs/api-sketch-0.1.md, sections 5, 7 and 8). Plain Java. Time is counted in ticks of the simulation
 * (20 a second); the data's seconds are turned into ticks where they are read. Not thread-safe: one thread drives it.
 */
public final class GardenSession {

    public static final int TPS = 20;
    /** The view is sent at most this often (ticks). */
    public static final int VIEW_EVERY = 5;
    /** How long a wait told once may go untold, in ticks: whoever comes back, or starts to watch, is given the last view. */
    static final int WAIT_TOLD_EVERY = 20;
    /** Harvests add fractions, and a double can end this little under the whole number it stands for. */
    private static final double MANA_HAIR = 1e-9;

    final GardenData data;
    final GardenHost host;
    final Settings settings;
    final TierDef tierDef;
    final int width;
    final int depth;
    final int tier;
    final List<String> four;
    final Rng rng;
    final Cell[] cells;
    /** Each tile's cardinal neighbours: asked for every plant each tick, so worked out once. */
    private final int[][] nbrs;
    /** The tier's mixes in a stable order, for the draws. */
    private final TreeMap<String, Integer> weedMix;
    private final TreeMap<String, Integer> pestMix;
    final TileState[] placed;
    final Charge[] charges = new Charge[3];
    final TreeMap<Seed, Integer> hand = new TreeMap<>();
    final LinkedHashMap<UUID, PestState> pests = new LinkedHashMap<>();
    final List<Poll> polls = new ArrayList<>();
    final TreeSet<String> grown = new TreeSet<>();
    long tick;
    /** Kept with its fractions, as the contract's harvest gives them (two Glimmerbeans: 7.5); shown rounded down. */
    double mana;
    int trowelUses;
    double weedAcc;
    double pestAcc;
    int bestRound;
    boolean over;
    private final Set<Tile> touched = new HashSet<>();
    private long touchedTick = -1;
    private GardenView lastView;
    private long lastViewTick = Long.MIN_VALUE / 2;

    // ---- the kept state ------------------------------------------------------------------------------------------

    /** A seed in hand; {@code bred} for one bred in this session, with its round. Sorted for a stable hand. */
    record Seed(String species, boolean bred, int round) implements Comparable<Seed> {
        @Override
        public int compareTo(final Seed o) {
            final int c = species.compareTo(o.species);
            if (c != 0) return c;
            if (bred != o.bred) return bred ? 1 : -1;
            return Integer.compare(round, o.round);
        }
    }

    static final class Charge {
        int cap;
        int raises;
        int spares;
        final List<Long> due = new ArrayList<>();

        int regular(final long now) {
            due.removeIf(t -> t <= now);
            return Math.max(0, cap - due.size());
        }
    }

    static final class Plant {
        String species;
        long prog;          // growth ticks, 0..ripe
        long water;         // water ticks left
        long dryTicks;
        boolean dry;
        boolean enchanted;
        boolean magical;
        boolean bred;
        int round;
        boolean defended;
        Poll poll;
    }

    static final class Poll {
        Tile a;
        Tile b;
        String child;
        long left;
        int round;
    }

    static final class Cell {
        boolean edge;
        boolean tilled;
        boolean ring;
        Top top = Top.NONE;     // rock, grass, obstacle, weed as placed; a plant's Top is made from plant
        long weedNext;
        Plant plant;
    }

    // ---- making one ----------------------------------------------------------------------------------------------

    GardenSession(final GardenData data, final GardenHost host, final BeginCheck.Plan plan, final int width, final int depth,
                  final List<String> four, final long seed) {
        this.data = data;
        this.host = host;
        this.settings = data.settings();
        this.tierDef = plan.tierDef();
        this.tier = plan.tier();
        this.width = width;
        this.depth = depth;
        this.four = List.copyOf(four);
        this.rng = new Rng(seed);
        this.cells = new Cell[width * depth];
        this.placed = new TileState[width * depth];
        this.nbrs = new int[width * depth][];
        for (int i = 0; i < nbrs.length; i++) nbrs[i] = beside(i);
        this.weedMix = new TreeMap<>(tierDef.weeds());
        this.pestMix = new TreeMap<>(tierDef.pests());
        for (int i = 0; i < 3; i++) {
            charges[i] = new Charge();
            charges[i].cap = settings.cap(i);
        }
    }

    /** The begin check, then a generated board placed through the host. */
    public static Begun begin(final List<String> four, final int width, final int depth, final long seed,
                              final GardenData data, final GardenHost host) {
        final BeginCheck.Result r = BeginCheck.check(four, width, depth, data);
        if (!r.ok()) return new Begun(null, r.refused());
        final GardenSession s = new GardenSession(data, host, r.plan(), width, depth, four, seed);
        final TileState[] board = BoardGenerator.generate(width, depth, s.tier, r.plan().combinedDifficulty(),
                r.plan().plotSum(), data, s.rng);
        for (int i = 0; i < board.length; i++) {
            final Cell c = new Cell();
            c.edge = board[i].edge();
            c.tilled = board[i].tilled();
            c.ring = board[i].ring();
            c.top = board[i].top();
            if (c.top instanceof Top.Weed) c.weedNext = s.secs(data.weeds().get(((Top.Weed) c.top).type()).fertility());
            s.cells[i] = c;
        }
        s.mana = s.settings.startMana();
        for (final String sp : four) s.hand.merge(new Seed(sp, false, 0), s.settings.startSeeds(), Integer::sum);
        for (int i = 0; i < s.cells.length; i++) s.sync(i);
        s.sendView(true);
        return new Begun(s, null);
    }

    /** A begun session, or the reason key the begin was refused for. */
    public record Begun(GardenSession session, String refused) {
        public boolean ok() {
            return session != null;
        }
    }

    // ---- the checkpoint -----------------------------------------------------------------------------------------

    /** The whole state, for the record. */
    public GardenState checkpoint() {
        final GardenState.Meta meta = new GardenState.Meta(GardenState.FORMAT, width, depth, tier, four, rng.state(), tick, over, bestRound);
        final List<GardenState.ChargeRec> ch = new ArrayList<>();
        for (final Charge c : charges) {
            c.regular(tick);
            ch.add(new GardenState.ChargeRec(c.cap, c.raises, c.spares, List.copyOf(c.due)));
        }
        final List<GardenState.SeedRec> seeds = new ArrayList<>();
        for (final Map.Entry<Seed, Integer> e : hand.entrySet()) {
            seeds.add(new GardenState.SeedRec(e.getKey().species(), e.getKey().bred(), e.getKey().round(), e.getValue()));
        }
        final GardenState.Economy eco = new GardenState.Economy(mana, trowelUses, weedAcc, pestAcc, ch, seeds, List.copyOf(grown));
        final List<GardenState.CellRec> cs = new ArrayList<>();
        for (final Cell c : cells) {
            int kind = 0;
            int n = 0;
            String type = "";
            if (c.top instanceof Top.Rock r) {
                kind = 1;
                n = r.size();
            } else if (c.top instanceof Top.Grass g) {
                kind = 2;
                n = g.tall() ? 1 : 0;
            } else if (c.top instanceof Top.Obstacle o) {
                kind = 3;
                n = o.variant();
            } else if (c.top instanceof Top.Weed w) {
                kind = 4;
                n = w.health();
                type = w.type();
            }
            final Plant p = c.plant;
            cs.add(new GardenState.CellRec(c.edge, c.tilled, c.ring, kind, n, type, kind == 4 ? c.weedNext : 0,
                    p == null ? Optional.empty() : Optional.of(new GardenState.PlantRec(p.species, p.prog, p.water, p.dryTicks,
                            p.dry, p.enchanted, p.magical, p.bred, p.round, p.defended))));
        }
        final List<GardenState.PollRec> ps = new ArrayList<>();
        for (final Poll p : polls) ps.add(new GardenState.PollRec(p.a.x(), p.a.z(), p.b.x(), p.b.z(), p.child, p.left, p.round));
        final List<GardenState.PestRec> pr = new ArrayList<>();
        for (final PestState p : pests.values()) pr.add(GardenState.PestRec.of(p));
        return new GardenState(meta, eco, cs, ps, pr);
    }

    /**
     * A session again from its checkpoint, on data loaded now. Places nothing and spawns no pest: the blocks are where
     * they were, and the host makes the pests from {@link #pests()} when the plot's chunks load. Throws when the
     * checkpoint is of another format, or its tier, or any species, weed or pest type it names no longer loads: never half a
     * garden, whose tick would break off midway.
     */
    public static GardenSession resume(final GardenState st, final GardenData data, final GardenHost host) {
        final GardenState.Meta m = st.meta();
        if (m.format() != GardenState.FORMAT) throw new IllegalStateException("a garden checkpoint of format " + m.format());
        final TierDef def = data.tier(m.tier()).orElseThrow(() -> new IllegalStateException("tier " + m.tier() + " no longer loads"));
        final Set<String> species = new TreeSet<>(m.four());
        for (final GardenState.SeedRec r : st.economy().hand()) species.add(r.species());
        for (final GardenState.PollRec r : st.polls()) species.add(r.child());
        for (final GardenState.CellRec r : st.cells()) {
            r.plant().ifPresent(p -> species.add(p.species()));
            if (r.kind() == 4 && !data.weeds().containsKey(r.type())) throw new IllegalStateException("weed " + r.type() + " no longer loads");
        }
        for (final String sp : species) if (!data.species().containsKey(sp)) throw new IllegalStateException("species " + sp + " no longer loads");
        for (final GardenState.PestRec r : st.pests()) if (!data.pests().containsKey(r.type())) throw new IllegalStateException("pest " + r.type() + " no longer loads");
        if (st.cells().size() != m.width() * m.depth()) throw new IllegalStateException("a checkpoint whose cells do not fill its board");
        final BeginCheck.Plan plan = new BeginCheck.Plan(m.tier(), def, 0, 0, List.of());
        final GardenSession s = new GardenSession(data, host, plan, m.width(), m.depth(), m.four(), m.rng());
        s.tick = m.tick();
        s.over = m.over();
        s.bestRound = m.bestRound();
        final GardenState.Economy e = st.economy();
        s.mana = e.mana();
        s.trowelUses = e.trowelUses();
        s.weedAcc = e.weedAcc();
        s.pestAcc = e.pestAcc();
        for (int k = 0; k < 3 && k < e.charges().size(); k++) {
            final GardenState.ChargeRec c = e.charges().get(k);
            s.charges[k].cap = c.cap();
            s.charges[k].raises = c.raises();
            s.charges[k].spares = c.spares();
            s.charges[k].due.addAll(c.due());
        }
        for (final GardenState.SeedRec r : e.hand()) s.hand.put(new Seed(r.species(), r.bred(), r.round()), r.count());
        s.grown.addAll(e.grown());
        for (int i = 0; i < s.cells.length; i++) {
            final GardenState.CellRec r = st.cells().get(i);
            final Cell c = new Cell();
            c.edge = r.edge();
            c.tilled = r.tilled();
            c.ring = r.ring();
            c.top = switch (r.kind()) {
                case 1 -> new Top.Rock(r.n());
                case 2 -> new Top.Grass(r.n() == 1);
                case 3 -> new Top.Obstacle(r.n());
                case 4 -> new Top.Weed(r.type(), r.n());
                default -> Top.NONE;
            };
            c.weedNext = r.weedNext();
            if (r.plant().isPresent()) {
                final GardenState.PlantRec pr = r.plant().get();
                final Plant p = new Plant();
                p.species = pr.species();
                p.prog = pr.prog();
                p.water = pr.water();
                p.dryTicks = pr.dryTicks();
                p.dry = pr.dry();
                p.enchanted = pr.enchanted();
                p.magical = pr.magical();
                p.bred = pr.bred();
                p.round = pr.round();
                p.defended = pr.defended();
                c.plant = p;
            }
            s.cells[i] = c;
        }
        for (final GardenState.PollRec r : st.polls()) {
            final Poll p = new Poll();
            p.a = new Tile(r.ax(), r.az());
            p.b = new Tile(r.bx(), r.bz());
            p.child = r.child();
            p.left = r.left();
            p.round = r.round();
            s.plantAt(p.a).poll = p;
            s.plantAt(p.b).poll = p;
            s.polls.add(p);
        }
        for (final GardenState.PestRec r : st.pests()) {
            final PestState p = r.state();
            s.pests.put(p.id(), p);
        }
        for (int i = 0; i < s.cells.length; i++) s.placed[i] = s.state(i);
        return s;
    }

    // ---- reading ------------------------------------------------------------------------------------------------

    public int width() {
        return width;
    }

    public int depth() {
        return depth;
    }

    public int tier() {
        return tier;
    }

    public int rounds() {
        return tierDef.rounds();
    }

    /** The tier's timer in seconds of the world's time: the host's to keep (C13). */
    public double tierTimer() {
        return tierDef.timer();
    }

    public long now() {
        return tick;
    }

    public boolean over() {
        return over;
    }

    public double mana() {
        return mana;
    }

    public List<String> four() {
        return four;
    }

    public TileState tile(final Tile t) {
        return state(index(t));
    }

    public boolean inside(final Tile t) {
        return t.x() >= 0 && t.z() >= 0 && t.x() < width && t.z() < depth;
    }

    public Collection<PestState> pests() {
        return Collections.unmodifiableCollection(pests.values());
    }

    /** A pest's type in the data this session began with, whatever has been loaded since. */
    public Optional<PestType> pestType(final PestState p) {
        return Optional.ofNullable(data.pests().get(p.type()));
    }

    public Optional<PestState> pest(final UUID id) {
        return Optional.ofNullable(pests.get(id));
    }

    /** The species grown under defence so far: what a win unlocks. */
    public Set<String> grown() {
        return Collections.unmodifiableSet(grown);
    }

    /** The plant tile nearest a point, for a pest's goal; empty when the board has no plant. */
    public Optional<Tile> nearestPlant(final double x, final double z) {
        Tile best = null;
        double bd = Double.MAX_VALUE;
        for (int i = 0; i < cells.length; i++) {
            if (cells[i].plant == null) continue;
            final double dx = i % width - x;
            final double dz = i / width - z;
            final double d = dx * dx + dz * dz;
            if (d < bd) {
                bd = d;
                best = at(i);
            }
        }
        return Optional.ofNullable(best);
    }

    /** Seconds of growth to ripe for a species (three steps). */
    public long ripe(final String species) {
        return 3 * secs(sp(species).growth());
    }

    // ---- a tick -------------------------------------------------------------------------------------------------

    /** One tick of the simulation's time; the host calls it only while the plot is held and loaded. */
    public void tick() {
        if (over) return;
        tick++;
        final boolean defence = defenceRuns();
        final double mult = defence ? tierDef.defenceMultiplier() : 1;
        weeds(mult);
        pests(mult);
        plants();
        pollinations();
        if (defence) defences();
        sendView(false);
    }

    boolean defenceRuns() {
        for (final Cell c : cells) if (c.plant != null && c.plant.defended) return true;
        return false;
    }

    private void weeds(final double mult) {
        if (tierDef.weeds().isEmpty()) return;
        final int counted = Math.min(cells.length, settings.weedTilesCap());
        weedAcc += counted / 100.0 / (tierDef.weedInterval() * TPS) * mult;
        while (weedAcc >= 1) {
            weedAcc -= 1;
            final List<Integer> empty = new ArrayList<>();
            for (int i = 0; i < cells.length; i++) if (cells[i].top instanceof Top.None && cells[i].plant == null) empty.add(i);
            final Integer at = rng.pick(empty);
            if (at != null) newWeed(at, rng.pickWeighted(weedMix));
        }
        for (int i = 0; i < cells.length; i++) {
            final Cell c = cells[i];
            if (!(c.top instanceof Top.Weed w) || c.weedNext > tick) continue;
            final WeedType wt = data.weeds().get(w.type());
            c.weedNext += secs(wt.fertility());
            final List<Integer> empty = new ArrayList<>();
            for (final int n : nbrs[i]) if (cells[n].top instanceof Top.None && cells[n].plant == null) empty.add(n);
            final Integer to = rng.pick(empty);
            if (to != null) newWeed(to, w.type());
        }
    }

    private void newWeed(final int i, final String type) {
        final WeedType wt = data.weeds().get(type);
        cells[i].top = new Top.Weed(type, wt.health());
        cells[i].weedNext = tick + secs(wt.fertility());
        sync(i);
    }

    private void pests(final double mult) {
        spawnPests(mult);
        eat();
    }

    /** A tier with no pests in its mix spawns none; pests already on the board (a lower tier's, a test's) still eat. */
    private void spawnPests(final double mult) {
        if (tierDef.pests().isEmpty()) return;
        pestAcc += mult / (tierDef.pestInterval() * TPS);
        while (pestAcc >= 1) {
            pestAcc -= 1;
            final String type = rng.pickWeighted(pestMix);
            final PestType pt = data.pests().get(type);
            if (pests.size() + pt.group() > tierDef.pestCap()) continue;
            final List<Integer> edge = new ArrayList<>();
            for (int i = 0; i < cells.length; i++) if (cells[i].edge && !cells[i].top.blocks()) edge.add(i);
            final Integer at = rng.pick(edge);
            if (at == null) continue;
            for (int k = 0; k < pt.group(); k++) {
                final PestState p = new PestState(new UUID(rng.nextLong(), rng.nextLong()), type, at % width, at / width,
                        pt.health(), pt.movement() == Kinds.Movement.BURROWING, null, 0);
                pests.put(p.id(), p);
                host.spawnPest(p);
            }
        }
    }

    /** A pest whose meal ended (eaten, moved, or gone): a burrowing one goes back under at once, so it never travels seen. */
    private PestState leftMeal(final PestState p) {
        final PestType pt = data.pests().get(p.type());
        return p.eating(null, 0).under(pt != null && pt.movement() == Kinds.Movement.BURROWING);
    }

    private void eat() {
        for (final PestState p : new ArrayList<>(pests.values())) {
            if (p.eating() == null) continue;
            final Plant pl = plantAt(p.eating());
            if (pl == null) {
                pests.put(p.id(), leftMeal(p));
                continue;
            }
            final double meal = p.meal() + mealPerTick(p, pl);
            if (meal >= 1 - 1e-9) {
                pests.put(p.id(), leftMeal(p));
                kill(index(p.eating()));
            } else {
                pests.put(p.id(), p.eating(p.eating(), meal));
            }
        }
    }

    /**
     * The share of a meal a pest eats in a tick: a whole plant takes eat_seconds x hardiness (halved while pollinating)
     * / strength seconds. Counted as a share, as the numbers check's model does, so a pollination ending mid-meal changes
     * only the rate.
     */
    double mealPerTick(final PestState p, final Plant pl) {
        final double hard = sp(pl.species).hardiness() * (pl.poll != null ? 0.5 : 1);
        return data.pests().get(p.type()).strength() / (settings.eatSeconds() * hard * TPS);
    }

    private void plants() {
        for (int i = 0; i < cells.length; i++) {
            final Plant pl = cells[i].plant;
            if (pl == null) continue;
            // its tile is looked at only when what it shows may have changed: every act and end does so itself
            boolean shows = false;
            if (!pl.dry) {
                pl.water -= drain(i);
                if (pl.water <= 0) {
                    pl.water = 0;
                    pl.dry = true;
                    pl.dryTicks = 0;
                    shows = true;
                }
            } else {
                pl.dryTicks++;
                if (pl.dryTicks >= secs(sp(pl.species).wilt())) {
                    kill(i);
                    continue;
                }
            }
            if (!pl.dry && pl.poll == null) {
                final long step = Math.max(1, secs(sp(pl.species).growth()));
                final long was = pl.prog;
                pl.prog = Math.min(ripe(pl.species), was + 1);
                shows |= pl.prog / step != was / step;
            }
            if (shows) sync(i);
        }
    }

    /** Water ticks a plant loses this tick: doubled while pollinating, plus each adjacent weed's damage. */
    long drain(final int i) {
        final Plant pl = cells[i].plant;
        long d = pl.poll != null ? 2 : 1;
        for (final int n : nbrs[i]) if (cells[n].top instanceof Top.Weed w) d += data.weeds().get(w.type()).damage();
        return d;
    }

    private void pollinations() {
        for (final Poll p : new ArrayList<>(polls)) {
            final Plant a = plantAt(p.a);
            final Plant b = plantAt(p.b);
            if (!a.dry && !b.dry) p.left--;
            if (p.left <= 0) {
                polls.remove(p);
                a.poll = null;
                b.poll = null;
                hand.merge(new Seed(p.child, true, p.round), 1, Integer::sum);
                sync(index(p.a));
                sync(index(p.b));
            }
        }
    }

    /** Every plant grown under defence this tick is counted before a win is told, so a win unlocks them all. */
    private void defences() {
        boolean won = false;
        for (int i = 0; i < cells.length; i++) {
            final Plant pl = cells[i].plant;
            if (pl == null || !pl.defended || pl.prog < ripe(pl.species)) continue;
            pl.defended = false;
            grown.add(pl.species);
            bestRound = Math.max(bestRound, pl.round);
            sync(i);
            if (pl.round >= tierDef.rounds() && !over) {
                won = true;
            }
        }
        if (!won) return;
        host.win(Collections.unmodifiableSet(new TreeSet<>(grown)));
        end(EndKind.WON);
    }

    // ---- acts ---------------------------------------------------------------------------------------------------

    public GardenAct.Outcome act(final UUID player, final GardenAct act) {
        if (over) return GardenAct.Outcome.no("trellis.refuse.over");
        if (!host.holders().contains(player)) return GardenAct.Outcome.no("trellis.refuse.not_holder");
        if (touchedTick != tick) {
            touched.clear();
            touchedTick = tick;
        }
        final List<Tile> tiles = tilesOf(act);
        for (final Tile t : tiles) {
            if (!inside(t)) return GardenAct.Outcome.no("trellis.refuse.outside");
            if (touched.contains(t)) return GardenAct.Outcome.no("trellis.refuse.busy");
        }
        final GardenAct.Outcome out = switch (act) {
            case GardenAct.Use u -> use(u.mode(), u.tile());
            case GardenAct.Brush b -> brush(b.a(), b.b());
            case GardenAct.Trowel t -> trowel(t.from(), t.to());
            case GardenAct.Plant p -> plant(p.tile(), p.species(), p.bred());
            case GardenAct.Buy b -> Purchases.buy(this, b.what(), b.mode());
            case GardenAct.HitPest h -> hit(h.pest());
            // a pest speaks for itself, through pestReport: never a player for it
            case GardenAct.PestReport p -> GardenAct.Outcome.no("trellis.refuse.mode");
        };
        if (out.applied()) {
            touched.addAll(tiles);
            sendView(false);
        }
        return out;
    }

    private static List<Tile> tilesOf(final GardenAct act) {
        return switch (act) {
            case GardenAct.Use u -> List.of(u.tile());
            case GardenAct.Brush b -> List.of(b.a(), b.b());
            case GardenAct.Trowel t -> List.of(t.from(), t.to());
            case GardenAct.Plant p -> List.of(p.tile());
            default -> List.of();
        };
    }

    private GardenAct.Outcome use(final Mode mode, final Tile t) {
        final int i = index(t);
        final Cell c = cells[i];
        switch (mode) {
            case MATTOCK -> {
                if (c.top instanceof Top.Rock r) {
                    if (!spend(0)) return GardenAct.Outcome.no("trellis.refuse.no_charge");
                    c.top = r.size() > 1 ? new Top.Rock(r.size() - 1) : Top.NONE;
                    sync(i);
                    return GardenAct.Outcome.OK;
                }
                if (c.edge) return GardenAct.Outcome.no("trellis.refuse.edge");
                if (!(c.top instanceof Top.None) || c.plant != null || c.tilled) return GardenAct.Outcome.no("trellis.refuse.mattock");
                if (!spend(0)) return GardenAct.Outcome.no("trellis.refuse.no_charge");
                c.tilled = true;
                sync(i);
                return GardenAct.Outcome.OK;
            }
            case WATERING_CAN -> {
                final Plant pl = c.plant;
                if (pl == null) return GardenAct.Outcome.no("trellis.refuse.can");
                if (!spend(1)) return GardenAct.Outcome.no("trellis.refuse.no_charge");
                final Species s = sp(pl.species);
                if (pl.dry) {
                    pl.dry = false;
                    pl.dryTicks = 0;
                } else if (!pl.magical && pl.poll == null && pl.prog < ripe(pl.species)) {
                    pl.prog = Math.min(ripe(pl.species), pl.prog + secs(settings.waterBoost()));
                }
                pl.water = secs(s.water());
                sync(i);
                return GardenAct.Outcome.OK;
            }
            case SCYTHE -> {
                if (c.plant != null) {
                    if (!spend(2)) return GardenAct.Outcome.no("trellis.refuse.no_charge");
                    kill(i);
                    return GardenAct.Outcome.OK;
                }
                if (c.top instanceof Top.Grass g) {
                    if (!spend(2)) return GardenAct.Outcome.no("trellis.refuse.no_charge");
                    c.top = g.tall() ? new Top.Grass(false) : Top.NONE;
                    sync(i);
                    return GardenAct.Outcome.OK;
                }
                if (c.top instanceof Top.Weed w) {
                    if (!spend(2)) return GardenAct.Outcome.no("trellis.refuse.no_charge");
                    c.top = w.health() > 1 ? new Top.Weed(w.type(), w.health() - 1) : Top.NONE;
                    sync(i);
                    return GardenAct.Outcome.OK;
                }
                return GardenAct.Outcome.no("trellis.refuse.scythe");
            }
            case FIST -> {
                if (!harvestable(i)) return GardenAct.Outcome.no("trellis.refuse.harvest");
                harvest(i);
                return GardenAct.Outcome.OK;
            }
            default -> {
                return GardenAct.Outcome.no("trellis.refuse.mode");
            }
        }
    }

    boolean harvestable(final int i) {
        final Plant pl = cells[i].plant;
        return pl != null && !pl.dry && pl.poll == null && !pl.defended && pl.prog >= ripe(pl.species);
    }

    /** The group a harvest takes: every harvestable plant of the species joined to it through cardinal neighbours. */
    List<Integer> group(final int start) {
        final String species = cells[start].plant.species;
        final List<Integer> out = new ArrayList<>();
        final Set<Integer> seen = new HashSet<>();
        final List<Integer> q = new ArrayList<>();
        q.add(start);
        seen.add(start);
        while (!q.isEmpty()) {
            final int i = q.remove(q.size() - 1);
            out.add(i);
            for (final int n : nbrs[i]) {
                if (seen.contains(n) || cells[n].plant == null || !cells[n].plant.species.equals(species) || !harvestable(n)) continue;
                seen.add(n);
                q.add(n);
            }
        }
        return out;
    }

    /** {@code multiplier(n) x the sum of each plant's mana, an enchanted plant's twice}; fractions kept. */
    double harvest(final int start) {
        final List<Integer> g = group(start);
        double shares = 0;
        for (final int i : g) {
            final Plant pl = cells[i].plant;
            shares += sp(pl.species).mana() * (pl.enchanted ? 2 : 1);
        }
        final double mult = Math.min(settings.harvestMax(), 1 + settings.harvestStep() * (g.size() - 1));
        final double gain = mult * shares;
        for (final int i : g) {
            cells[i].plant.prog = 0;
            sync(i);
        }
        mana += gain;
        return gain;
    }

    private GardenAct.Outcome brush(final Tile ta, final Tile tb) {
        final int ia = index(ta);
        final int ib = index(tb);
        final Plant a = cells[ia].plant;
        final Plant b = cells[ib].plant;
        if (a == null || b == null) return GardenAct.Outcome.no("trellis.refuse.brush.plants");
        if (cells[ia].edge || cells[ib].edge || !ta.adjacent(tb)) return GardenAct.Outcome.no("trellis.refuse.brush.adjacent");
        final Optional<String> child = data.pairs().child(a.species, b.species);
        if (child.isEmpty() || !data.species().containsKey(child.get())) return GardenAct.Outcome.no("trellis.refuse.brush.no_child");
        if (!harvestable(ia) || !harvestable(ib)) return GardenAct.Outcome.no("trellis.refuse.brush.ready");
        final int price = settings.prices().brushPerDifficulty() * sp(child.get()).difficulty();
        if (!pay(price)) return GardenAct.Outcome.no("trellis.refuse.mana");
        final Poll p = new Poll();
        p.a = ta;
        p.b = tb;
        p.child = child.get();
        p.round = Math.max(a.round, b.round) + 1;
        p.left = Math.round((sp(a.species).fertility() + sp(b.species).fertility()) / 2 * TPS);
        a.poll = p;
        b.poll = p;
        polls.add(p);
        sync(ia);
        sync(ib);
        return GardenAct.Outcome.OK;
    }

    private GardenAct.Outcome plant(final Tile t, final String species, final boolean bred) {
        final int i = index(t);
        final Cell c = cells[i];
        if (c.edge) return GardenAct.Outcome.no("trellis.refuse.edge");
        if (!c.tilled || !(c.top instanceof Top.None) || c.plant != null) return GardenAct.Outcome.no("trellis.refuse.plant.tile");
        Seed seed = null;
        for (final Map.Entry<Seed, Integer> e : hand.entrySet()) {
            final Seed s = e.getKey();
            if (!s.species().equals(species) || s.bred() != bred || e.getValue() <= 0) continue;
            if (seed == null || (bred ? s.round() > seed.round() : s.round() < seed.round())) seed = s;
        }
        if (seed == null) return GardenAct.Outcome.no("trellis.refuse.plant.seed");
        hand.merge(seed, -1, Integer::sum);
        if (hand.get(seed) <= 0) hand.remove(seed);
        final Species s = sp(species);
        final Plant pl = new Plant();
        pl.species = species;
        pl.water = secs(s.water());
        pl.enchanted = c.ring;
        pl.bred = bred;
        // "magical" is the session's mark on a plant it bred (the author, F1: a "doesn't respond to water acceleration"
        // tag on each crossbreed plant's tile), never a species' setting; a seed bred here is the only bred seed there is
        pl.magical = bred;
        pl.round = seed.round();
        pl.defended = bred;
        c.plant = pl;
        sync(i);
        return GardenAct.Outcome.OK;
    }

    private GardenAct.Outcome trowel(final Tile from, final Tile to) {
        if (!data.mechanicsAt(tier).contains(Mechanic.TROWEL)) return GardenAct.Outcome.no("trellis.refuse.tier");
        if (trowelUses <= 0) return GardenAct.Outcome.no("trellis.refuse.trowel.none");
        final int a = index(from);
        final int b = index(to);
        final Plant pl = cells[a].plant;
        if (pl == null) return GardenAct.Outcome.no("trellis.refuse.trowel.plant");
        if (pl.poll != null) return GardenAct.Outcome.no("trellis.refuse.trowel.pollinating");
        final Cell dest = cells[b];
        if (dest.edge) return GardenAct.Outcome.no("trellis.refuse.edge");
        if (!dest.tilled || !(dest.top instanceof Top.None) || dest.plant != null) return GardenAct.Outcome.no("trellis.refuse.plant.tile");
        trowelUses--;
        cells[a].plant = null;
        cells[a].tilled = true;
        dest.plant = pl;
        for (final PestState p : new ArrayList<>(pests.values())) if (from.equals(p.eating())) pests.put(p.id(), leftMeal(p));
        sync(a);
        sync(b);
        return GardenAct.Outcome.OK;
    }

    private GardenAct.Outcome hit(final UUID id) {
        final PestState p = pests.get(id);
        if (p == null) return GardenAct.Outcome.no("trellis.refuse.pest.none");
        if (p.under()) return GardenAct.Outcome.no("trellis.refuse.pest.under");
        if (p.health() <= 1) {
            pests.remove(id);
            host.removePest(id, true);
        } else {
            pests.put(id, p.health(p.health() - 1));
        }
        return GardenAct.Outcome.OK;
    }

    /** A pest's entity (or a test's walker) reports. Unknown pests are ignored. */
    public void pestReport(final UUID id, final PestState.Report report) {
        final PestState p = pests.get(id);
        if (p == null || over) return;
        switch (report) {
            case PestState.Report.At at -> pests.put(id, p.at(at.x(), at.z()));
            case PestState.Report.Eating e -> {
                if (!inside(e.plant()) || plantAt(e.plant()) == null) return;
                if (e.plant().equals(p.eating())) return;
                pests.put(id, p.under(false).eating(e.plant(), 0));
            }
            case PestState.Report.StoppedEating s -> pests.put(id, p.eating(null, 0));
            case PestState.Report.Surfaced s -> pests.put(id, p.under(false));
            case PestState.Report.Burrowed b -> pests.put(id, p.under(true).eating(null, 0));
            case PestState.Report.Gone g -> pests.remove(id);
        }
    }

    // ---- for the test host's rows only ---------------------------------------------------------------------------

    /** A pest of a type at board coordinates, as an arrival would make it (the test host's watch rows set up with it). */
    public PestState testAddPest(final String type, final double x, final double z) {
        final PestType pt = data.pests().get(type);
        if (pt == null) throw new IllegalArgumentException("no pest type " + type);
        final PestState p = new PestState(new UUID(rng.nextLong(), rng.nextLong()), type, x, z, pt.health(),
                pt.movement() == Kinds.Movement.BURROWING, null, 0);
        pests.put(p.id(), p);
        host.spawnPest(p);
        return p;
    }

    /** So much mana, for the test host's rows. */
    public void testMana(final double now) {
        mana = now;
    }

    /** A plant of a species put straight on a tile (tilled, whatever stood there gone), for the test host's rows. */
    public void testPutPlant(final Tile t, final String species) {
        if (!data.species().containsKey(species)) throw new IllegalArgumentException("no species " + species);
        final int i = index(t);
        final Plant pl = new Plant();
        pl.species = species;
        pl.water = secs(sp(species).water());
        cells[i].top = Top.NONE;
        cells[i].tilled = true;
        cells[i].plant = pl;
        sync(i);
    }

    /** A tile tilled and empty, whatever stood there gone, for the test host's rows. */
    public void testEmpty(final Tile t) {
        final int i = index(t);
        cells[i].top = Top.NONE;
        cells[i].tilled = true;
        cells[i].plant = null;
        sync(i);
    }

    /** So many more brought seeds in hand, for the test host's rows. */
    public void testSeeds(final String species, final int n) {
        hand.merge(new Seed(species, false, 0), n, Integer::sum);
    }

    // ---- ending -------------------------------------------------------------------------------------------------

    /** The tier's timer ran out on the host's clock: the loss. */
    public void timerRanOut() {
        if (over) return;
        host.fail("trellis.end.timer");
        end(EndKind.FAILED);
    }

    /** Ends the session (the host's, or the rules' own on a win): weeds and pests removed; nothing more is done. */
    public void end(final EndKind kind) {
        if (over) return;
        over = true;
        for (int i = 0; i < cells.length; i++) {
            if (cells[i].top instanceof Top.Weed) {
                cells[i].top = Top.NONE;
                sync(i);
            }
        }
        for (final UUID id : new ArrayList<>(pests.keySet())) host.removePest(id, false);
        pests.clear();
        // a pollination still running ends with the session: its parents are left fully grown and not pollinating
        for (final Poll p : polls) {
            for (final Tile t : List.of(p.a, p.b)) {
                final Plant o = plantAt(t);
                if (o != null) {
                    o.poll = null;
                    sync(index(t));
                }
            }
        }
        polls.clear();
        sendView(true);
    }

    // ---- shared helpers -----------------------------------------------------------------------------------------

    /** A plant removed (eaten, wilted, scythed): its pollination ends with no seed, its defence with no loss. */
    void kill(final int i) {
        final Plant pl = cells[i].plant;
        if (pl == null) return;
        if (pl.poll != null) {
            final Poll p = pl.poll;
            polls.remove(p);
            for (final Tile t : List.of(p.a, p.b)) {
                final Plant o = plantAt(t);
                if (o != null) {
                    o.poll = null;
                    sync(index(t));
                }
            }
        }
        cells[i].plant = null;
        cells[i].tilled = true;
        final Tile t = at(i);
        for (final PestState p : new ArrayList<>(pests.values())) if (t.equals(p.eating())) pests.put(p.id(), leftMeal(p));
        sync(i);
    }

    /** Spends a charge of a charged mode (0 mattock, 1 can, 2 scythe): a regular one first, else a spare. */
    boolean spend(final int mode) {
        final Charge c = charges[mode];
        if (c.regular(tick) > 0) {
            c.due.add(tick + secs(settings.refill()));
            return true;
        }
        if (c.spares > 0) {
            c.spares--;
            return true;
        }
        return false;
    }

    boolean canPay(final int price) {
        return mana + MANA_HAIR >= price;
    }

    /** What mana buys in this garden, as it stands now. */
    public List<Rings.Offer> offers() {
        return Purchases.offers(this);
    }

    /** Takes a price from the mana; false, and nothing taken, when the mana the view shows is less. */
    boolean pay(final int price) {
        if (!canPay(price)) return false;
        mana = Math.max(0, mana - price);
        return true;
    }

    public int available(final Mode mode) {
        final Charge c = charges[mode.chargeIndex()];
        return c.regular(tick) + c.spares;
    }

    Plant plantAt(final Tile t) {
        return cells[index(t)].plant;
    }

    Species sp(final String id) {
        return data.species().get(id);
    }

    long secs(final double seconds) {
        return Math.round(seconds * TPS);
    }

    int index(final Tile t) {
        return t.z() * width + t.x();
    }

    Tile at(final int i) {
        return new Tile(i % width, i / width);
    }

    int[] nbrs(final int i) {
        return nbrs[i].clone();
    }

    private int[] beside(final int i) {
        final int x = i % width;
        final int z = i / width;
        final int[] out = new int[4];
        int n = 0;
        if (x > 0) out[n++] = i - 1;
        if (x < width - 1) out[n++] = i + 1;
        if (z > 0) out[n++] = i - width;
        if (z < depth - 1) out[n++] = i + width;
        return java.util.Arrays.copyOf(out, n);
    }

    TileState state(final int i) {
        final Cell c = cells[i];
        Top top = c.top;
        if (c.plant != null) {
            final Plant p = c.plant;
            final long step = secs(sp(p.species).growth());
            final int stage = (int) Math.min(3, p.prog / Math.max(1, step));
            top = new Top.Plant(p.species, stage, p.dry, p.poll != null, p.enchanted, p.defended, p.magical);
        }
        return new TileState(c.edge, c.tilled, c.ring, top);
    }

    /** Places a tile through the host when its coarse state changed. */
    void sync(final int i) {
        final TileState now = state(i);
        final TileState was = placed[i];
        if (!now.equals(was)) {
            placed[i] = now;
            host.place(at(i), now, was != null && !over);
        }
    }

    /** The mana as it is shown: what it holds in whole numbers. */
    public int shownMana() {
        return (int) Math.floor(mana + MANA_HAIR);
    }

    public GardenView view() {
        final List<GardenView.Charges> ch = new ArrayList<>();
        for (final Charge c : charges) {
            final int regular = c.regular(tick);
            final List<Integer> back = new ArrayList<>();
            for (final long d : c.due) back.add((int) (d - tick));
            Collections.sort(back);
            ch.add(new GardenView.Charges(regular + c.spares, c.cap, c.spares, List.copyOf(back)));
        }
        return new GardenView(tier, tierDef.rounds(), bestRound, shownMana(), List.copyOf(ch), trowelUses, seeds(), defenceRuns(), over);
    }

    /** The shared hand of seeds. */
    public List<GardenView.Seeds> seeds() {
        final List<GardenView.Seeds> out = new ArrayList<>(hand.size());
        for (final Map.Entry<Seed, Integer> e : hand.entrySet()) {
            out.add(new GardenView.Seeds(e.getKey().species(), e.getKey().bred(), e.getKey().round(), e.getValue()));
        }
        return List.copyOf(out);
    }

    void sendView(final boolean force) {
        if (!force && tick - lastViewTick < VIEW_EVERY) return;
        // looked at every tick, so nothing is made before it is known that it will be sent
        if (!force && lastView != null && told(lastView)) return;
        final GardenView v = view();
        lastView = v;
        lastViewTick = tick;
        host.send(v);
    }

    /**
     * True when a view already says all there is to say. The charges' return ticks count down every tick: they are left
     * out, but for a wait untold for {@link #WAIT_TOLD_EVERY}. The tier and its rounds never change.
     */
    private boolean told(final GardenView v) {
        final boolean tellWaits = tick - lastViewTick >= WAIT_TOLD_EVERY;
        for (int k = 0; k < charges.length; k++) {
            final Charge c = charges[k];
            final GardenView.Charges x = v.charges().get(k);
            c.regular(tick); // what has come back is due no more
            if (tellWaits && !c.due.isEmpty()) return false;
            if (x.cap() != c.cap || x.spares() != c.spares || x.returning().size() != c.due.size()) return false;
        }
        if (v.mana() != shownMana() || v.trowelUses() != trowelUses || v.bestRound() != bestRound || v.over() != over || v.hand().size() != hand.size()) return false;
        int at = 0;
        for (final Map.Entry<Seed, Integer> e : hand.entrySet()) {
            final GardenView.Seeds x = v.hand().get(at++);
            final Seed s = e.getKey();
            if (x.count() != e.getValue() || x.round() != s.round() || x.bred() != s.bred() || !x.species().equals(s.species())) return false;
        }
        return v.defence() == defenceRuns();
    }
}
