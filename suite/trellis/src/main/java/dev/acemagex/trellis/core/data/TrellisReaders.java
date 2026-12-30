package dev.acemagex.trellis.core.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.acemagex.trellis.core.rules.BeginCheck;
import dev.acemagex.trellis.core.rules.Defs.BoardShares;
import dev.acemagex.trellis.core.rules.Defs.PestType;
import dev.acemagex.trellis.core.rules.Defs.Prices;
import dev.acemagex.trellis.core.rules.Defs.Settings;
import dev.acemagex.trellis.core.rules.Defs.Species;
import dev.acemagex.trellis.core.rules.Defs.TierDef;
import dev.acemagex.trellis.core.rules.Defs.WeedType;
import dev.acemagex.trellis.core.rules.GardenData;
import dev.acemagex.trellis.core.rules.GardenData.PairTable;
import dev.acemagex.trellis.core.rules.GardenSession;
import dev.acemagex.trellis.core.rules.Kinds;
import dev.acemagex.trellis.core.rules.Kinds.Grade;
import dev.acemagex.trellis.core.rules.Kinds.Mechanic;
import dev.acemagex.trellis.core.rules.Kinds.Movement;
import dev.acemagex.trellis.core.rules.Kinds.Pattern;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Predicate;

/**
 * Reads Trellis's six data kinds from JSON into the rules' records, with the load checks (suite/trellis/docs/data-formats.md).
 * Plain Java and Gson: no game types, so every check is a plain test. A refused file or pair is left out and reported;
 * a warning loads.
 */
public final class TrellisReaders {

    private static final java.util.regex.Pattern ITEM_ID = java.util.regex.Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    /** The most any number may be: the rules add weights up in an int, and count times in ticks. */
    private static final int MOST = 1_000_000;
    /** The shortest time the rules can count, in seconds. */
    private static final double TICK = 1.0 / GardenSession.TPS;
    /** At the shortest interval it is a hundred pests in one tick, and a hundred weeds for every 100 tiles counted. */
    private static final int MOST_DEFENCE = 100;

    private TrellisReaders() {
    }

    /** The files of one load, by kind, each by its ID ({@code <namespace>:<path>}), in load order. */
    public record Files(Map<String, JsonElement> species, Map<String, JsonElement> pairs, Map<String, JsonElement> pests,
                        Map<String, JsonElement> weeds, Map<String, JsonElement> tiers, Map<String, JsonElement> settings) {

        public static Files empty() {
            return new Files(new LinkedHashMap<>(), new LinkedHashMap<>(), new LinkedHashMap<>(), new LinkedHashMap<>(),
                    new LinkedHashMap<>(), new LinkedHashMap<>());
        }
    }

    /** A load's result: the data and what was refused or warned, one line each. */
    public record Loaded(GardenData data, List<String> refused, List<String> warnings) {
    }

    /** A file the reader refuses. */
    static final class Refused extends RuntimeException {
        Refused(final String why) {
            super(why, null, false, false);
        }
    }

    public static Loaded read(final Files files) {
        return read(files, item -> true);
    }

    /** {@code isItem}: whether the game has an item of this ID, for what a species' plants leave. */
    public static Loaded read(final Files files, final Predicate<String> isItem) {
        final List<String> refused = new ArrayList<>();
        final List<String> warnings = new ArrayList<>();
        Settings settings = Settings.DEFAULT;
        String settingsFrom = null;
        for (final Map.Entry<String, JsonElement> e : files.settings().entrySet()) {
            try {
                settings = settings(e.getValue());
                if (settingsFrom != null) warnings.add("settings " + e.getKey() + " replaces " + settingsFrom + " (the last loaded wins)");
                settingsFrom = e.getKey();
            } catch (final RuntimeException ex) {
                refused.add("settings " + e.getKey() + ": " + ex.getMessage());
            }
        }
        final Map<String, Species> species = new TreeMap<>();
        for (final Map.Entry<String, JsonElement> e : files.species().entrySet()) {
            try {
                final Species s = species(e.getKey(), e.getValue());
                final boolean leaves = s.produce().isEmpty() || isItem.test(s.produce());
                if (!leaves) warnings.add("species " + e.getKey() + ": its produce " + s.produce() + " is no item: its plants leave seeds alone");
                species.put(e.getKey(), leaves ? s : s.withoutProduce());
            } catch (final RuntimeException ex) {
                refused.add("species " + e.getKey() + ": " + ex.getMessage());
            }
        }
        final Map<String, WeedType> weeds = new TreeMap<>();
        for (final Map.Entry<String, JsonElement> e : files.weeds().entrySet()) {
            try {
                weeds.put(e.getKey(), weed(e.getKey(), e.getValue()));
            } catch (final RuntimeException ex) {
                refused.add("weed " + e.getKey() + ": " + ex.getMessage());
            }
        }
        final Map<String, PestType> pests = new TreeMap<>();
        for (final Map.Entry<String, JsonElement> e : files.pests().entrySet()) {
            try {
                pests.put(e.getKey(), pest(e.getKey(), e.getValue()));
            } catch (final RuntimeException ex) {
                refused.add("pest " + e.getKey() + ": " + ex.getMessage());
            }
        }
        final List<PairTable.Pair> pairs = new ArrayList<>();
        final Set<String> keys = new HashSet<>();
        for (final Map.Entry<String, JsonElement> e : files.pairs().entrySet()) {
            // a file's pairs are kept aside and join the table only once the whole file has read: a malformed entry
            // anywhere in it refuses the file whole, the pairs read before it included
            final List<PairTable.Pair> mine = new ArrayList<>();
            final Set<String> myKeys = new HashSet<>();
            final List<String> myWarnings = new ArrayList<>();
            final List<String> myRefusals = new ArrayList<>();
            try {
                final JsonObject o = object(e.getValue());
                known(o, "format", "pairs");
                format(o);
                final JsonArray arr = array(o, "pairs");
                if (arr == null || arr.isEmpty()) throw new Refused("no pairs");
                int k = 0;
                for (final JsonElement pe : arr) {
                    final String where = "pairs " + e.getKey() + "[" + k++ + "]";
                    final JsonObject po = object(pe);
                    known(po, "parents", "child");
                    final JsonArray par = array(po, "parents");
                    if (par == null || par.size() != 2) {
                        myRefusals.add(where + ": parents must be two species");
                        continue;
                    }
                    if (!par.get(0).isJsonPrimitive() || !par.get(1).isJsonPrimitive()) throw new Refused("[" + (k - 1) + "]: a parent is not an ID");
                    final String a = par.get(0).getAsString();
                    final String b = par.get(1).getAsString();
                    final String c = string(po, "child");
                    if (a.equals(b)) {
                        myRefusals.add(where + ": both parents are " + a);
                        continue;
                    }
                    if (!species.containsKey(a) || !species.containsKey(b) || !species.containsKey(c)) {
                        myRefusals.add(where + ": a parent or the child is no species (" + a + ", " + b + " -> " + c + ")");
                        continue;
                    }
                    final String key = PairTable.key(a, b);
                    if (keys.contains(key) || !myKeys.add(key)) {
                        myRefusals.add(where + ": the pair " + a + " x " + b + " is listed twice");
                        continue;
                    }
                    mine.add(new PairTable.Pair(a, b, c));
                    final int higher = Math.max(species.get(a).tier(), species.get(b).tier());
                    if (species.get(c).tier() < higher) {
                        myWarnings.add(where + ": " + c + " is tier " + species.get(c).tier() + ", below its higher parent's " + higher);
                    }
                }
                pairs.addAll(mine);
                keys.addAll(myKeys);
                refused.addAll(myRefusals);
                warnings.addAll(myWarnings);
            } catch (final RuntimeException ex) {
                refused.add("pairs " + e.getKey() + ": " + ex.getMessage());
            }
        }
        final SortedMap<Integer, TierDef> tiers = new TreeMap<>();
        for (final Map.Entry<String, JsonElement> e : files.tiers().entrySet()) {
            try {
                final TierDef t = tier(e.getValue(), settings.board(), weeds, pests);
                if (tiers.containsKey(t.tier())) warnings.add("tier " + e.getKey() + " replaces an earlier file for tier " + t.tier());
                tiers.put(t.tier(), t);
            } catch (final RuntimeException ex) {
                refused.add("tier " + e.getKey() + ": " + ex.getMessage());
            }
        }
        final GardenData data = new GardenData(species, new PairTable(pairs), pests, weeds, tiers, settings);
        if (!tiers.isEmpty()) {
            for (int t = 1; t < tiers.lastKey(); t++) if (!tiers.containsKey(t)) warnings.add("tier " + t + " has no file: a plot of that tier cannot begin");
        }
        for (final TierDef t : tiers.values()) {
            final String why = beginnable(t, data);
            if (why != null) warnings.add("tier " + t.tier() + ": " + why);
        }
        return new Loaded(data, List.copyOf(refused), List.copyOf(warnings));
    }

    /**
     * Null when some four different species can begin a plot of this tier and reach its round: one of the four of
     * exactly this tier (the highest seed sets the tier), none above it. Otherwise why not, for the load's warning.
     */
    static String beginnable(final TierDef t, final GardenData data) {
        // Only a parent in some pair adds to a round, so the pool is the tier's own species and the parents at or below
        // it. The search still grows with them, as sets of four: a reviewer's probe timed a tier that warns at about 1 s
        // with 80 parents and 20 species of its own, 2 s with 100 (B-163); a tier that can begin returns at its first set.
        final Set<String> parents = new HashSet<>();
        for (final PairTable.Pair p : data.pairs().all()) {
            parents.add(p.a());
            parents.add(p.b());
        }
        final List<String> pool = new ArrayList<>();
        for (final String s : BeginCheck.speciesUpTo(t.tier(), data)) {
            if (parents.contains(s) || data.species().get(s).tier() == t.tier()) pool.add(s);
        }
        // a set of four may hold species that add nothing: fill up to four with them
        for (final String s : new java.util.TreeSet<>(BeginCheck.speciesUpTo(t.tier(), data))) if (pool.size() < 4 && !pool.contains(s)) pool.add(s);
        if (pool.size() < 4) return "fewer than four species of its tier or lower";
        java.util.Collections.sort(pool);
        boolean own = false;
        for (final String s : pool) own |= data.species().get(s).tier() == t.tier();
        if (!own) return "no species of its own: no four seeds begin a plot of this tier";
        final int n = pool.size();
        for (int a = 0; a < n; a++) {
            for (int b = a + 1; b < n; b++) {
                for (int c = b + 1; c < n; c++) {
                    for (int d = c + 1; d < n; d++) {
                        final List<String> four = List.of(pool.get(a), pool.get(b), pool.get(c), pool.get(d));
                        boolean hasOwn = false;
                        for (final String s : four) hasOwn |= data.species().get(s).tier() == t.tier();
                        if (hasOwn && BeginCheck.bestRound(four, data) >= t.rounds()) return null;
                    }
                }
            }
        }
        return "no four species of its tier or lower reach its " + t.rounds() + " round(s) through the pair table";
    }

    static JsonArray array(final JsonObject o, final String key) {
        if (!o.has(key)) return null;
        if (!o.get(key).isJsonArray()) throw new Refused(key + " must be a list");
        return o.getAsJsonArray(key);
    }

    // ---- each kind ----------------------------------------------------------------------------------------------

    static Species species(final String id, final JsonElement e) {
        final JsonObject o = object(e);
        // no "magical" key: magic is a mark a session puts on a plant it bred, not a species' setting (the author's F1)
        known(o, "format", "tier", "difficulty", "plot", "water", "growth", "hardiness", "fertility", "mana", "wilt", "model", "produce");
        format(o);
        return new Species(id, intIn(o, "tier", 1, 11), intIn(o, "difficulty", 1, 1_000), intIn(o, "plot", 1, 1_000),
                seconds(o, "water"), seconds(o, "growth"), positive(o, "hardiness"), seconds(o, "fertility"),
                intIn(o, "mana", 0, 1_000_000), seconds(o, "wilt"), o.has("model") ? string(o, "model") : "", o.has("produce") ? itemId(o, "produce") : "");
    }

    static WeedType weed(final String id, final JsonElement e) {
        final JsonObject o = object(e);
        known(o, "format", "grade", "fertility", "health", "damage", "model");
        format(o);
        return new WeedType(id, enumOf(Grade.class, string(o, "grade"), "grade"), seconds(o, "fertility"),
                intIn(o, "health", 1, 4), intIn(o, "damage", 0, 20), o.has("model") ? string(o, "model") : "");
    }

    static PestType pest(final String id, final JsonElement e) {
        final JsonObject o = object(e);
        known(o, "format", "grade", "movement", "speed", "health", "strength", "pattern", "group", "model");
        format(o);
        final double speed = positive(o, "speed");
        if (speed > 10) throw new Refused("speed above 10");
        return new PestType(id, enumOf(Grade.class, string(o, "grade"), "grade"), enumOf(Movement.class, string(o, "movement"), "movement"),
                speed, intIn(o, "health", 1, 20), positive(o, "strength"),
                o.has("pattern") ? enumOf(Pattern.class, string(o, "pattern"), "pattern") : Pattern.PLAIN,
                o.has("group") ? intIn(o, "group", 1, 8) : 1, o.has("model") ? string(o, "model") : "");
    }

    static TierDef tier(final JsonElement e, final BoardShares base, final Map<String, WeedType> weeds, final Map<String, PestType> pests) {
        final JsonObject o = object(e);
        known(o, "format", "tier", "introduces", "timer", "rounds", "weeds", "weed_interval", "pests", "pest_interval", "pest_cap", "defence_multiplier", "defense_multiplier", "board");
        format(o);
        // both spellings, as Heddle's Spelling does for the other mods: these classes may not name Heddle (ArchitectureTest)
        if (o.has("defence_multiplier") && o.has("defense_multiplier")) {
            throw new Refused("\"defence_multiplier\" and \"defense_multiplier\" are two spellings of one key: give one of them");
        }
        final String defence = o.has("defense_multiplier") ? "defense_multiplier" : "defence_multiplier";
        final Set<Mechanic> intro = EnumSet.noneOf(Mechanic.class);
        if (o.has("introduces")) {
            for (final JsonElement m : array(o, "introduces")) {
                if (!m.isJsonPrimitive()) throw new Refused("introduces must list words");
                intro.add(enumOf(Mechanic.class, m.getAsString(), "mechanic"));
            }
        }
        final Map<String, Integer> wmix = mix(o, "weeds", weeds.keySet(), "weed");
        final Map<String, Integer> pmix = mix(o, "pests", pests.keySet(), "pest");
        if (!wmix.isEmpty() && !o.has("weed_interval")) throw new Refused("weeds with no weed_interval");
        if (!pmix.isEmpty() && (!o.has("pest_interval") || !o.has("pest_cap"))) throw new Refused("pests with no pest_interval or pest_cap");
        // looked at with a mix or without one: a number written for a mix that was forgotten is not passed over
        final double weedEvery = o.has("weed_interval") ? seconds(o, "weed_interval") : 0;
        final double pestEvery = o.has("pest_interval") ? seconds(o, "pest_interval") : 0;
        final int pestCap = o.has("pest_cap") ? intIn(o, "pest_cap", 1, 64) : 0;
        final double mult = o.has(defence) ? number(o, defence) : 3;
        if (mult < 1) throw new Refused(defence + " below 1");
        if (mult > MOST_DEFENCE) throw new Refused(defence + " above " + MOST_DEFENCE);
        return new TierDef(intIn(o, "tier", 1, 11), intro, seconds(o, "timer"), intIn(o, "rounds", 1, 11), wmix,
                wmix.isEmpty() ? 0 : weedEvery, pmix, pmix.isEmpty() ? 0 : pestEvery, pmix.isEmpty() ? 0 : pestCap, mult, o.has("board") ? board(object(o.get("board")), base) : base);
    }

    static Settings settings(final JsonElement e) {
        final JsonObject o = object(e);
        known(o, "format", "start_mana", "start_seeds", "party", "charges", "refill", "max_cap", "water_boost", "prices", "harvest",
                "eat_seconds", "weed_tiles_cap", "board");
        format(o);
        final Settings d = Settings.DEFAULT;
        final int[] caps = d.caps().clone();
        if (o.has("charges")) {
            final JsonObject c = object(o.get("charges"));
            known(c, "mattock", "watering_can", "scythe");
            final String[] names = { "mattock", "watering_can", "scythe" };
            for (int i = 0; i < 3; i++) {
                if (!c.has(names[i])) continue;
                final JsonObject m = object(c.get(names[i]));
                known(m, "cap");
                caps[i] = intIn(m, "cap", 1, 32);
            }
        }
        final int maxCap = o.has("max_cap") ? intIn(o, "max_cap", 1, 32) : d.maxCap();
        for (final int c : caps) if (c > maxCap) throw new Refused("a starting cap above max_cap");
        Prices p = d.prices();
        if (o.has("prices")) {
            final JsonObject q = object(o.get("prices"));
            known(q, "summon", "raise", "spare", "trowel", "trowel_uses", "brush_per_difficulty");
            p = new Prices(opt(q, "summon", p.summon(), 0), opt(q, "raise", p.raise(), 0), opt(q, "spare", p.spare(), 0),
                    opt(q, "trowel", p.trowel(), 0), opt(q, "trowel_uses", p.trowelUses(), 1), opt(q, "brush_per_difficulty", p.brushPerDifficulty(), 0));
        }
        double step = d.harvestStep();
        double max = d.harvestMax();
        if (o.has("harvest")) {
            final JsonObject h = object(o.get("harvest"));
            known(h, "step", "max");
            if (h.has("step")) step = nonNegative(h, "step");
            if (h.has("max")) max = nonNegative(h, "max");
            if (max < 1) throw new Refused("harvest.max below 1");
        }
        return new Settings(o.has("start_mana") ? intIn(o, "start_mana", 0, 1_000_000) : d.startMana(),
                o.has("start_seeds") ? intIn(o, "start_seeds", 1, 16) : d.startSeeds(),
                o.has("party") ? intIn(o, "party", 1, 16) : d.party(), caps,
                o.has("refill") ? seconds(o, "refill") : d.refill(), maxCap,
                o.has("water_boost") ? nonNegative(o, "water_boost") : d.waterBoost(), p, step, max,
                o.has("eat_seconds") ? seconds(o, "eat_seconds") : d.eatSeconds(),
                o.has("weed_tiles_cap") ? intIn(o, "weed_tiles_cap", 1, 1_000_000) : d.weedTilesCap(),
                o.has("board") ? board(object(o.get("board")), BoardShares.DEFAULT) : d.board());
    }

    static BoardShares board(final JsonObject o, final BoardShares base) {
        known(o, "small_rocks", "medium_rocks", "large_rocks", "grass", "tall_grass_part", "obstacles", "rings_per", "weeds_per_100", "weeds_max", "tilled");
        return new BoardShares(share(o, "small_rocks", base.smallRocks()), share(o, "medium_rocks", base.mediumRocks()),
                share(o, "large_rocks", base.largeRocks()), share(o, "grass", base.grass()), share(o, "tall_grass_part", base.tallGrassPart()),
                share(o, "obstacles", base.obstacles()), opt(o, "rings_per", base.ringsPer(), 1),
                o.has("weeds_per_100") ? nonNegative(o, "weeds_per_100") : base.weedsPer100(),
                opt(o, "weeds_max", base.weedsMax(), 0), share(o, "tilled", base.tilled()));
    }

    // ---- small readers ------------------------------------------------------------------------------------------

    private static Map<String, Integer> mix(final JsonObject o, final String key, final Set<String> known, final String what) {
        final Map<String, Integer> out = new TreeMap<>();
        if (!o.has(key)) return out;
        final JsonObject weights = object(o.get(key));
        for (final String type : weights.keySet()) {
            if (!known.contains(type)) throw new Refused(key + " names " + type + ", which is no " + what + " type");
            final JsonElement w = weights.get(type);
            if (!w.isJsonPrimitive() || !w.getAsJsonPrimitive().isNumber()) throw new Refused(key + ": " + type + " must be a number");
            out.put(type, whole(w.getAsDouble(), key + ": " + type, 1, MOST));
        }
        return out;
    }

    static JsonObject object(final JsonElement e) {
        if (e == null || !e.isJsonObject()) throw new Refused("not an object");
        return e.getAsJsonObject();
    }

    static void known(final JsonObject o, final String... keys) {
        final Set<String> ok = Set.of(keys);
        for (final String k : o.keySet()) if (!ok.contains(k)) throw new Refused("unknown key \"" + k + "\"");
    }

    static void format(final JsonObject o) {
        final JsonElement f = o.get("format");
        if (f == null || !f.isJsonPrimitive() || !f.getAsJsonPrimitive().isNumber() || f.getAsDouble() != 1) throw new Refused("format must be 1");
    }

    static String string(final JsonObject o, final String key) {
        if (!o.has(key) || !o.get(key).isJsonPrimitive()) throw new Refused("missing " + key);
        return o.get(key).getAsString();
    }

    private static String itemId(final JsonObject o, final String key) {
        final String id = string(o, key);
        if (!ITEM_ID.matcher(id).matches()) throw new Refused(key + " must be an item's ID with its namespace, such as minecraft:wheat, and is \"" + id + "\"");
        return id;
    }

    static double number(final JsonObject o, final String key) {
        if (!o.has(key) || !o.get(key).isJsonPrimitive() || !o.getAsJsonPrimitive(key).isNumber()) throw new Refused("missing number " + key);
        return o.get(key).getAsDouble();
    }

    static double positive(final JsonObject o, final String key) {
        final double v = number(o, key);
        if (!(v > 0)) throw new Refused(key + " must be above 0");
        return atMost(v, key);
    }

    /** A time: the rules count it in ticks, so one shorter than a tick would be none at all. */
    static double seconds(final JsonObject o, final String key) {
        final double v = positive(o, key);
        if (v < TICK) throw new Refused(key + " must be at least " + TICK + " (one tick)");
        return v;
    }

    static double nonNegative(final JsonObject o, final String key) {
        final double v = number(o, key);
        if (!(v >= 0)) throw new Refused(key + " must be 0 or more");
        return atMost(v, key);
    }

    private static double atMost(final double v, final String key) {
        if (v > MOST) throw new Refused(key + " must be at most " + MOST);
        return v;
    }

    static int intIn(final JsonObject o, final String key, final int lo, final int hi) {
        return whole(number(o, key), key, lo, hi);
    }

    private static int whole(final double v, final String what, final int lo, final int hi) {
        if (v != Math.rint(v)) throw new Refused(what + " must be a whole number");
        if (v < lo || v > hi) throw new Refused(what + " must be " + lo + " to " + hi);
        return (int) v;
    }

    private static int opt(final JsonObject o, final String key, final int dflt, final int lo) {
        return o.has(key) ? intIn(o, key, lo, 1_000_000) : dflt;
    }

    private static double share(final JsonObject o, final String key, final double dflt) {
        if (!o.has(key)) return dflt;
        final double v = number(o, key);
        if (v < 0 || v > 1) throw new Refused(key + " must be 0 to 1");
        return v;
    }

    static <E extends Enum<E>> E enumOf(final Class<E> type, final String key, final String what) {
        final E e = Kinds.parse(type, key);
        if (e == null) throw new Refused("unknown " + what + " \"" + key + "\"");
        return e;
    }
}
