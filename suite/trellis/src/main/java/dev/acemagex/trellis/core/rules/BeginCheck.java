package dev.acemagex.trellis.core.rules;

import dev.acemagex.trellis.core.rules.Defs.Species;
import dev.acemagex.trellis.core.rules.Defs.TierDef;
import dev.acemagex.trellis.core.rules.GardenData.PairTable.Pair;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The check before a session begins (the contract's "Beginning"): exactly four seeds of four species, all loaded, a
 * board whose interior is 4 to 24 a side, a tier file for the highest seed's tier, and the tier's round reachable from
 * the four through the pair table (G12: refused without naming pairs).
 */
public final class BeginCheck {

    public static final int MIN_INTERIOR = 4;
    public static final int MAX_INTERIOR = 24;
    /** Rounds are counted at most this high, so a loop in the pair table ends. */
    public static final int MAX_ROUND = 11;

    private BeginCheck() {
    }

    /** What a valid begin works out. */
    public record Plan(int tier, TierDef tierDef, int combinedDifficulty, int plotSum, List<Species> four) {
    }

    /** Either a plan or the reason key it was refused for. */
    public record Result(Plan plan, String refused) {

        public boolean ok() {
            return plan != null;
        }

        static Result no(final String key) {
            return new Result(null, key);
        }
    }

    public static Result check(final List<String> species, final int width, final int depth, final GardenData data) {
        if (species.size() != 4) return Result.no("trellis.refuse.begin.four");
        if (new HashSet<>(species).size() != 4) return Result.no("trellis.refuse.begin.different");
        final List<Species> four = species.stream().map(id -> data.species().get(id)).toList();
        if (four.contains(null)) return Result.no("trellis.refuse.begin.unknown");
        if (width - 2 < MIN_INTERIOR || depth - 2 < MIN_INTERIOR) return Result.no("trellis.refuse.begin.small");
        if (width - 2 > MAX_INTERIOR || depth - 2 > MAX_INTERIOR) return Result.no("trellis.refuse.begin.large");
        int tier = 0;
        int difficulty = 0;
        int plot = 0;
        for (final Species s : four) {
            tier = Math.max(tier, s.tier());
            difficulty += s.difficulty();
            plot += s.plot();
        }
        final TierDef def = data.tiers().get(tier);
        if (def == null) return Result.no("trellis.refuse.begin.no_tier");
        if (bestRound(species, data) < def.rounds()) return Result.no("trellis.refuse.begin.unreachable");
        return new Result(new Plan(tier, def, difficulty, plot, four), null);
    }

    /**
     * True when one of these is a crossbreed the player has not unlocked: a species some pair gives is brought only by
     * who has won it once (the contract's "The species unlock").
     */
    public static boolean locked(final List<String> species, final Set<String> unlocked, final GardenData data) {
        return species.stream().anyMatch(s -> data.pairs().isCrossbreed(s) && !unlocked.contains(s));
    }

    /** The highest round any species reaches from these at round 0, both parents available, to a fixed point. */
    public static int bestRound(final List<String> start, final GardenData data) {
        final Map<String, Integer> round = new HashMap<>();
        for (final String s : start) round.put(s, 0);
        boolean changed = true;
        while (changed) {
            changed = false;
            for (final Pair p : data.pairs().all()) {
                final Integer a = round.get(p.a());
                final Integer b = round.get(p.b());
                if (a == null || b == null) continue;
                final int r = Math.min(MAX_ROUND, Math.max(a, b) + 1);
                final Integer had = round.get(p.child());
                if (had == null || had < r) {
                    round.put(p.child(), r);
                    changed = true;
                }
            }
        }
        int best = 0;
        for (final int r : round.values()) best = Math.max(best, r);
        return best;
    }

    /** Species at or below a tier, for the load's "no path to the round" warning. */
    public static Set<String> speciesUpTo(final int tier, final GardenData data) {
        final Set<String> out = new HashSet<>();
        for (final Species s : data.species().values()) if (s.tier() <= tier) out.add(s.id());
        return out;
    }
}
