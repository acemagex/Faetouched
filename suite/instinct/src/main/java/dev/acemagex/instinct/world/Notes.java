package dev.acemagex.instinct.world;

import dev.acemagex.instinct.way.Area;
import dev.acemagex.instinct.way.Body;
import dev.acemagex.instinct.way.Floors;
import dev.acemagex.instinct.way.Trace;
import org.jetbrains.annotations.Nullable;

/**
 * What the way-finding of one creature leaves written for those who look on at it: its last search, and the land that it knows. There
 * only while somebody looks at that ({@link Shows}), and nothing but the view reads it.
 */
final class Notes {
    /** Its last search, by the count of all it began, and null before the first since somebody looks on. What a search before that came upon is gone. */
    @Nullable Finder.Seek look;
    int number;
    /** The land it goes over, or went over last, or while it stands that of its last search; with the body and the area it had then. Null before it knew any. */
    @Nullable Floors map;
    @Nullable Body body;
    @Nullable Area area;

    /** What it goes over as somebody begins to look on. */
    Notes(@Nullable final Walks walks) {
        goes(walks);
    }

    /** What it goes over now, if it is under way: a search that begins meanwhile may be one from the far end of its way, and know nothing of the land about it. */
    void goes(@Nullable final Walks walks) {
        if (walks == null || walks.journey() == null || walks.journey().land() == null) return;
        map = walks.journey().land();
        body = walks.body();
        area = walks.journey().aim().area();
    }

    /** Nobody looks on any more. */
    void ends() {
        if (look != null) look.forgets();
    }

    /** It begins a search, over land that it is given bit by bit. Only the last one is looked at. */
    void begins(final Finder.Seek seek, final int count, final Body goes, @Nullable final Area keepsTo) {
        ends();
        look = seek;
        number = count;
        map = seek.land();
        body = goes;
        area = keepsTo;
    }

    /** What a search is to be noted in, if this is a creature that is looked at. */
    @Nullable
    static Trace trace(@Nullable final Notes notes, final dev.acemagex.instinct.way.Search.Ask ask, final Body body) {
        return notes == null ? null : new Trace(ask, body);
    }
}
