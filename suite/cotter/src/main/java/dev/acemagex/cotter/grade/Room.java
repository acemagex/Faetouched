package dev.acemagex.cotter.grade;

import java.util.ArrayList;
import java.util.List;

/**
 * Whether a machine's results find a place all together, in a row of places that hold one kind each and never the same kind
 * twice: the slots and the tanks a basin gives its results into. Create asks for each result by itself, so two that need the
 * same free place both pass, and the second is lost. Pure.
 */
final class Room {

    /** What has to be known of the things. */
    interface Kind<S> {
        /** One place holds both. */
        boolean same(S one, S other);

        /** They differ at most in what they carry, such as a grade. */
        boolean alike(S one, S other);

        /** How much of it there is; 0 for nothing. */
        int count(S thing);

        /** How much of it one place holds. */
        int most(S thing);
    }

    private Room() {
    }

    /**
     * Each goes where the same lies already, or into the first empty place, and what came before it is there by then.
     *
     * @param spreads whether something new that is too much for one place goes on into the next empty one, as a fluid does
     */
    static <S> boolean forAll(final List<S> there, final List<S> coming, final Kind<S> kind, final boolean spreads) {
        final List<S> what = new ArrayList<>(there);
        final int[] many = there.stream().mapToInt(kind::count).toArray();
        for (final S s : coming) {
            int left = kind.count(s);
            final int most = kind.most(s);
            for (int i = 0; i < many.length && left > 0; i++) {
                if (many[i] == 0 || !kind.same(what.get(i), s)) continue;
                if (many[i] + left > most) return false;
                many[i] += left;
                left = 0;
            }
            for (int i = 0; i < many.length && left > 0; i++) {
                if (many[i] > 0) continue;
                what.set(i, s);
                many[i] = Math.min(left, most);
                left -= many[i];
                if (!spreads) break;
            }
            if (left > 0) return false;
        }
        return true;
    }

    /** Whether each might fit, whatever grade it turns out to have: into an empty place, or beside something alike. */
    static <S> boolean maybe(final List<S> there, final List<S> coming, final Kind<S> kind) {
        for (final S s : coming) {
            if (kind.count(s) == 0) continue;
            if (there.stream().noneMatch(t -> kind.count(t) == 0 || kind.alike(t, s) && kind.count(t) + kind.count(s) <= kind.most(s))) return false;
        }
        return true;
    }
}
