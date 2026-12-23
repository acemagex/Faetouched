package dev.acemagex.helve.surface;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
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

    /** @param step how often the player asked for another place. With only full places, none is chosen before the first step. */
    static <T> Optional<T> choose(final List<Spot<T>> sorted, final int step) {
        if (sorted.isEmpty()) return Optional.empty();
        final boolean full = sorted.getFirst().full();
        if (full && step == 0) return Optional.empty();
        return Optional.of(sorted.get(Math.floorMod(full ? step - 1 : step, sorted.size())).value());
    }
}
