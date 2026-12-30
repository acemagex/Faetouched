package dev.acemagex.stint.golem;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** What to take out of a chest for one piece: all that it needs, or nothing. */
public final class Stock {

    /** So many of an item, by its ID; {@code count} 0 for an empty slot. */
    public record Lot(String item, int count) {
        public Lot {
            Objects.requireNonNull(item, "item");
        }
    }

    /** How many to take of each slot; or what is missing, and then nothing is to be taken. */
    public record Plan(int[] take, Optional<Lot> lacks) { }

    private Stock() {
    }

    public static Plan plan(final List<Lot> slots, final List<Lot> needs) {
        final int[] take = new int[slots.size()];
        for (final Lot need : needs) {
            int still = need.count();
            for (int i = 0; i < take.length && still > 0; i++) {
                if (!slots.get(i).item().equals(need.item())) continue;
                final int some = Math.min(still, slots.get(i).count() - take[i]);
                take[i] += some;
                still -= some;
            }
            if (still > 0) return new Plan(new int[take.length], Optional.of(new Lot(need.item(), still)));
        }
        return new Plan(take, Optional.empty());
    }
}
