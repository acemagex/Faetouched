package dev.acemagex.instinct.core.show;

import java.util.List;
import java.util.Map;

/** About how many bytes a look takes in memory, beyond what it shares with the one before it: rather too many than too few. */
final class Weight {
    /** A look itself, with its table of parts. */
    private static final int LOOK = 136;
    private static final int THING = 24;
    private static final int LIST = 48;
    private static final int POINT = 40;
    private static final int ENTRY = 64;

    private Weight() {
    }

    static int of(final Shot is, final Shot before) {
        if (is == before) return 0;
        final Shot was = before == null ? Shot.NONE : before;
        int n = LOOK;
        if (is.now() != null && is.now() != was.now()) n += 56 + text(is.now().state()) + text(is.now().why()) + text(is.now().still());
        if (is.values() != null && is.values() != was.values()) n += values(is.values(), was.values());
        if (is.clocks() != null && is.clocks() != was.clocks()) n += THING + ticks(is.clocks().began()) + ticks(is.clocks().left()) + ticks(is.clocks().rests());
        if (is.changes() != was.changes()) {
            n += LIST;
            for (final String s : is.changes()) n += 4 + (among(s, was.changes()) ? 0 : text(s));
        }
        if (is.sight() != null && is.sight() != was.sight()) n += 200 + LIST + is.sight().eyes().size() * 56;
        if (is.pack() != was.pack()) {
            n += LIST;
            for (final Shot.Mate m : is.pack()) n += 48 + text(m.part()) + (m.to() == null ? 0 : POINT);
        }
        if (is.route() != was.route()) n += route(is.route(), was.route());
        if (is.search() != null && is.search() != was.search()) n += 56 + text(is.search().why()) + (was.search() != null && is.search().at() == was.search().at() ? 0 : places(is.search().at()));
        if (is.ground() != null && is.ground() != was.ground()) n += THING + places(is.ground().stands()) + places(is.ground().out());
        return n;
    }

    private static int values(final Shot.Values is, final Shot.Values before) {
        final Shot.Values was = before != null && before.is().size() == is.is().size() ? before : null;
        int n = THING + 2 * (LIST + 16 + 4 * is.is().size());
        for (int i = 0; i < is.is().size(); i++) {
            final Object v = is.is().get(i);
            if (v != null && !(v instanceof Boolean) && (was == null || was.is().get(i) != v)) n += v instanceof String s ? text(s) : THING;
            if (was == null || was.read().get(i) != is.read().get(i)) n += 16;
        }
        return n;
    }

    private static int route(final List<Shot.Track> is, final List<Shot.Track> was) {
        int n = LIST;
        for (int i = 0; i < is.size(); i++) {
            final Shot.Track t = is.get(i);
            n += 48 + text(t.word()) + (t.goal() == null ? 0 : POINT);
            if (i >= was.size() || was.get(i).points() != t.points()) n += LIST + t.points().size() * (POINT + 4);
        }
        return n;
    }

    private static int places(final Shot.Places p) {
        return 64 + 4 * p.at().length;
    }

    private static int ticks(final Map<String, Integer> of) {
        int n = 64;
        for (final String s : of.keySet()) n += ENTRY + text(s);
        return n;
    }

    private static int text(final String s) {
        return s == null ? 0 : 48 + s.length();
    }

    private static boolean among(final String s, final List<String> l) {
        for (final String o : l) if (o == s) return true;
        return false;
    }
}
