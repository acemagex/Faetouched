package dev.acemagex.cantrip.workshop;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * What stands over a cutting block for one player: the cuts they know, then one mark for those they don't. More than fit are on
 * pages, and then both ends of the arc turn them, always in the same place.
 *
 * @param marks from the left; an empty place on a last page that isn't full
 */
record CutArc(List<Optional<Mark>> marks, int page, int pages) {

    static final int MOST = 7;
    private static final int ON_A_PAGE = MOST - 2;

    sealed interface Mark {
        /** A cut the player knows. */
        record Cut(ResourceLocation spell) implements Mark { }

        /** How many more there are, which are never named. */
        record Unknown(int count) implements Mark { }

        /** To another page. */
        record Turn(int to) implements Mark { }
    }

    static final CutArc EMPTY = new CutArc(List.of(), 0, 1);

    CutArc {
        marks = List.copyOf(marks);
    }

    /** @param page counted from 0; one that isn't there any more becomes the last */
    static CutArc of(final List<ResourceLocation> known, final int unknown, final int page) {
        final List<Mark> all = new ArrayList<>();
        known.forEach(s -> all.add(new Mark.Cut(s)));
        if (unknown > 0) all.add(new Mark.Unknown(unknown));
        if (all.size() <= MOST) return new CutArc(all.stream().map(Optional::of).toList(), 0, 1);
        final int pages = (all.size() + ON_A_PAGE - 1) / ON_A_PAGE;
        final int now = Math.clamp(page, 0, pages - 1);
        final List<Optional<Mark>> out = new ArrayList<>();
        out.add(Optional.of(new Mark.Turn((now + pages - 1) % pages)));
        for (int i = now * ON_A_PAGE; i < (now + 1) * ON_A_PAGE; i++) out.add(i < all.size() ? Optional.of(all.get(i)) : Optional.empty());
        out.add(Optional.of(new Mark.Turn((now + 1) % pages)));
        return new CutArc(out, now, pages);
    }

    /** How far a place is from the arc's middle, in places, to the right. */
    double from(final int place) {
        return place - (marks.size() - 1) / 2.0;
    }
}
