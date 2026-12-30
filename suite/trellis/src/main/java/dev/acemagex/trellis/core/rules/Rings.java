package dev.acemagex.trellis.core.rules;

import dev.acemagex.trellis.core.rules.Kinds.Mode;
import dev.acemagex.trellis.core.rules.Kinds.Purchase;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * What the garden's two rings of choices offer: the seeds of the shared hand, and what mana buys. A choice keeps its name
 * and its place for as long as a ring is open. Grey only saves a gardener the refusal: the act is decided again when it comes.
 */
public final class Rings {

    /** As many as a ring has room for. */
    public static final int MOST = 9;

    private Rings() {
    }

    /** One kind of seed: {@code left} may fall to 0 while the ring is open. {@code middle} for the kind planted again by a second click. */
    public record SeedChoice(String key, String species, boolean bred, int left, boolean middle) {
    }

    /** One purchase, its price as it is now, and why it can't be had; null when it can. */
    public record Offer(String key, Purchase what, Mode mode, int price, String why) {
    }

    private record Kind(boolean bred, String species) {
    }

    private static final Comparator<Kind> BROUGHT_FIRST = Comparator.comparing(Kind::bred).thenComparing(Kind::species);

    private static TreeMap<Kind, Integer> kinds(final List<GardenView.Seeds> hand) {
        final TreeMap<Kind, Integer> out = new TreeMap<>(BROUGHT_FIRST);
        for (final GardenView.Seeds s : hand) out.merge(new Kind(s.bred(), s.species()), s.count(), Integer::sum);
        return out;
    }

    /**
     * The seed ring as it opens: brought kinds by their IDs, then bred ones, at most {@link #MOST}. The kind planted last lies
     * in the middle while one is left; a bred one never does.
     *
     * @param last the species this gardener planted last, null for none
     */
    public static List<SeedChoice> seeds(final List<GardenView.Seeds> hand, final String last) {
        final List<SeedChoice> out = new ArrayList<>();
        for (final Map.Entry<Kind, Integer> e : kinds(hand).entrySet()) {
            if (out.size() == MOST) break;
            final Kind k = e.getKey();
            out.add(new SeedChoice(key(k.bred() ? "bred" : "seed", k.species()), k.species(), k.bred(), e.getValue(), !k.bred() && k.species().equals(last)));
        }
        return out;
    }

    /** The same ring with what is left now. */
    public static List<SeedChoice> again(final List<SeedChoice> ring, final List<GardenView.Seeds> hand) {
        final TreeMap<Kind, Integer> now = kinds(hand);
        return ring.stream().map(c -> new SeedChoice(c.key(), c.species(), c.bred(), now.getOrDefault(new Kind(c.bred(), c.species()), 0), c.middle())).toList();
    }

    /** Letters, digits and underscores, 32 at most: the species' ID as far as that goes, and its hash, so that no two are alike. */
    static String key(final String kind, final String species) {
        final String path = species.substring(species.indexOf(':') + 1).replaceAll("[^a-z0-9]", "_");
        return kind + "_" + path.substring(0, Math.min(16, path.length())) + "_" + Integer.toHexString(species.hashCode());
    }
}
