package dev.acemagex.helve.surface;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;

/** Which of several places an arrow points at. The same places always come in the same order, whoever asks. */
final class SendOrder {

    /** @param far the distance between the two surfaces, squared */
    record Spot<T>(T value, boolean full, boolean preferred, double far, BlockPos pos, String kind) {
    }

    private SendOrder() {
    }

    /** Empty places first, then the preferred, then the nearest; the rest only settles ties. An owner's own order is kept. */
    static <T> List<Spot<T>> sorted(final List<Spot<T>> spots) {
        return spots.stream().sorted(Comparator.comparing((Spot<T> s) -> s.full()).thenComparing(s -> !s.preferred()).thenComparingDouble(Spot::far)
                .thenComparing(s -> s.pos()).thenComparing(s -> s.kind())).toList();
    }

    /**
     * The player's choice is a place, not a number: places fill and empty while they look, and a number would then mean another one.
     *
     * @param chosen the place they stepped to before, if they did
     * @param full   whether it was full when they chose it. One that has filled since is not their choice any more
     * @param next   they ask for the one after it
     * @return the place; none when all are full and the player has not stepped to one
     */
    static <T> Optional<T> choose(final List<Spot<T>> sorted, final Predicate<T> chosen, final boolean full, final boolean next) {
        for (int i = 0; i < sorted.size(); i++) {
            if (!chosen.test(sorted.get(i).value())) continue;
            if (next) return Optional.of(sorted.get((i + 1) % sorted.size()).value());
            if (full || !sorted.get(i).full()) return Optional.of(sorted.get(i).value());
        }
        return sorted.isEmpty() || sorted.getFirst().full() && !next ? Optional.empty() : Optional.of(sorted.getFirst().value());
    }
}
