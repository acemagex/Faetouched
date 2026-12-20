package dev.acemagex.trellis.core.rules;

import dev.acemagex.trellis.core.rules.Defs.PestType;
import dev.acemagex.trellis.core.rules.Defs.Settings;
import dev.acemagex.trellis.core.rules.Defs.Species;
import dev.acemagex.trellis.core.rules.Defs.TierDef;
import dev.acemagex.trellis.core.rules.Defs.WeedType;
import dev.acemagex.trellis.core.rules.Kinds.Mechanic;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;

/** Everything the rules read from data, loaded and checked (by {@code core.data}). Immutable. */
public final class GardenData {

    public static final GardenData EMPTY = new GardenData(Map.of(), new PairTable(List.of()), Map.of(), Map.of(),
            new TreeMap<>(), Settings.DEFAULT);

    private final Map<String, Species> species;
    private final PairTable pairs;
    private final Map<String, PestType> pests;
    private final Map<String, WeedType> weeds;
    private final SortedMap<Integer, TierDef> tiers;
    private final Settings settings;

    public GardenData(final Map<String, Species> species, final PairTable pairs, final Map<String, PestType> pests,
                      final Map<String, WeedType> weeds, final SortedMap<Integer, TierDef> tiers, final Settings settings) {
        this.species = Map.copyOf(species);
        this.pairs = pairs;
        this.pests = Map.copyOf(pests);
        this.weeds = Map.copyOf(weeds);
        this.tiers = Collections.unmodifiableSortedMap(new TreeMap<>(tiers));
        this.settings = settings;
    }

    public Map<String, Species> species() {
        return species;
    }

    public Optional<Species> species(final String id) {
        return Optional.ofNullable(species.get(id));
    }

    public PairTable pairs() {
        return pairs;
    }

    public Map<String, PestType> pests() {
        return pests;
    }

    public Map<String, WeedType> weeds() {
        return weeds;
    }

    public SortedMap<Integer, TierDef> tiers() {
        return tiers;
    }

    public Optional<TierDef> tier(final int tier) {
        return Optional.ofNullable(tiers.get(tier));
    }

    public Settings settings() {
        return settings;
    }

    /** Every mechanic introduced at this tier or below. */
    public Set<Mechanic> mechanicsAt(final int tier) {
        final EnumSet<Mechanic> out = EnumSet.noneOf(Mechanic.class);
        for (final TierDef t : tiers.headMap(tier + 1).values()) out.addAll(t.introduces());
        return out;
    }

    /** Unordered pairs of species to one child (the author's C17). */
    public static final class PairTable {

        public record Pair(String a, String b, String child) {
        }

        private final List<Pair> pairs;
        private final Map<String, String> byKey = new HashMap<>();
        private final Map<String, Pair> byChild = new HashMap<>();

        public PairTable(final List<Pair> pairs) {
            this.pairs = List.copyOf(pairs);
            for (final Pair p : this.pairs) {
                byKey.put(key(p.a(), p.b()), p.child());
                byChild.putIfAbsent(p.child(), p);
            }
        }

        public static String key(final String a, final String b) {
            return a.compareTo(b) <= 0 ? a + "|" + b : b + "|" + a;
        }

        public List<Pair> all() {
            return pairs;
        }

        public Optional<String> child(final String a, final String b) {
            return Optional.ofNullable(byKey.get(key(a, b)));
        }

        /** A species that is the child of some pair. */
        public boolean isCrossbreed(final String species) {
            return byChild.containsKey(species);
        }
    }
}
