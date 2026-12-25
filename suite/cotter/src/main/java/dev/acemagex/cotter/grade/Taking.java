package dev.acemagex.cotter.grade;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** What a basin's recipe takes, worked out ahead: Create's real run, one wish after the other, on counts alone. Pure. */
final class Taking {

    /** So much of what lies in one place. */
    record Part(int place, int count) { }

    /** Whether a place serves a wish while it still holds so much. */
    interface Serves<W> {
        boolean serves(W wish, int place, int left);
    }

    /** How much a wish is for. */
    interface Wants<W> {
        int of(W wish);
    }

    private Taking() {
    }

    /** For each wish the first place that serves it, and nothing at all if one finds none: the real run then fails too. */
    static <W> Optional<List<Part>> of(final int[] held, final List<W> wishes, final Wants<W> wants, final Serves<W> serves) {
        final int[] left = held.clone();
        final List<Part> out = new ArrayList<>();
        for (final W wish : wishes) {
            final int count = wants.of(wish);
            int at = 0;
            while (at < left.length && !(left[at] >= count && serves.serves(wish, at, left[at]))) at++;
            if (at == left.length) return Optional.empty();
            left[at] -= count;
            out.add(new Part(at, count));
        }
        return Optional.of(out);
    }
}
