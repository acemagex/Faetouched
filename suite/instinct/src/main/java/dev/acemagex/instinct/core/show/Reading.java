package dev.acemagex.instinct.core.show;

import dev.acemagex.instinct.core.Mind;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What a look tells of a mind: what it has written down, and nothing that it would have to ask. A fact asked for reads the
 * world, which may remember that it was asked, so only {@link Mind#known} is used, never {@link Mind#get}.
 */
public final class Reading {
    /** Changes shown, and the letters of one: a line of a log can be long. */
    private static final int CHANGES = 6;
    private static final int LETTERS = 240;
    /** Ticks its clock may be behind: one far from everybody thinks more seldom. */
    private static final int BEHIND = 10;

    private Reading() {
    }

    /** @param time the level's @param before the look before, or null */
    public static Shot.Now now(final Mind mind, final long time, final String still, final Shot.Now before) {
        long clock = time - mind.t();
        if (before != null && clock > before.clock() && clock - before.clock() <= BEHIND) clock = before.clock();
        final List<String> recent = mind.recent();
        return new Shot.Now(mind.at(), mind.at() == null ? 0 : mind.entered(mind.at()), clock, recent.isEmpty() ? null : why(recent.get(recent.size() - 1)), still == null ? null : cut(still));
    }

    /** What a change's line says between "because" and the door. */
    private static String why(final String change) {
        final String word = " because ";
        final int from = change.indexOf(word) + word.length();
        final int to = change.endsWith("]") ? change.lastIndexOf(" [") : change.length();
        return cut(from < word.length() || to < from ? change : change.substring(from, to));
    }

    private static String cut(final String s) {
        return s.length() <= LETTERS ? s : s.substring(0, LETTERS) + "...";
    }

    /** @param number the one its outline was sent under */
    public static Shot.Values values(final Mind mind, final Sheet sheet, final int number) {
        final int facts = sheet.names().size() - sheet.memory();
        final List<Object> is = new ArrayList<>(sheet.names().size());
        final List<Integer> read = new ArrayList<>(sheet.names().size());
        for (int i = 0; i < sheet.names().size(); i++) {
            is.add(mind.known(sheet.names().get(i)));
            final int at = i < facts ? mind.readAt(sheet.names().get(i)) : -1;
            read.add(at < 0 ? Shot.NEVER : mind.t() - at <= Shot.LATELY ? Shot.FRESH : at);
        }
        return new Shot.Values(number, is, read);
    }

    public static Shot.Clocks clocks(final Mind mind, final Sheet sheet) {
        final Map<String, Integer> began = new LinkedHashMap<>();
        for (final String n : mind.line()) began.put(n, mind.entered(n));
        final Map<String, Integer> left = new LinkedHashMap<>();
        for (final String n : sheet.since().values()) if (mind.left().containsKey(n)) left.put(n, mind.left().get(n));
        final Map<String, Integer> rests = new LinkedHashMap<>(mind.rests());
        rests.entrySet().removeIf(e -> e.getValue() <= mind.t() || !mind.tree().states.containsKey(e.getKey()) || mind.tree().states.get(e.getKey()).rest == 0);
        return new Shot.Clocks(began, left, rests);
    }

    public static List<String> changes(final Mind mind) {
        final List<String> all = mind.recent();
        return all.subList(Math.max(0, all.size() - CHANGES), all.size()).stream().map(Reading::cut).toList();
    }
}
