package dev.acemagex.wicket.doorway;

import java.util.function.ToIntFunction;

/** One line of text in the room. */
public final class Line {

    /** The sign before each of the game's marks for colours. */
    private static final char MARK = '\u00a7';

    /** The part of a text that is seen: from this letter up to that one. */
    public record Seen(int from, int to) {
    }

    private Line() {
    }

    /** What is seen of a text that may be longer than its line. The letters before the cursor are, up to the line's width, and then what follows. */
    public static Seen seen(final String all, final int cursor, final int wide, final ToIntFunction<String> width) {
        int from = 0, to = all.length();
        while (from < cursor && width.applyAsInt(all.substring(from, cursor)) > wide) from++;
        while (to > cursor && width.applyAsInt(all.substring(from, to)) > wide) to--;
        return new Seen(from, to);
    }

    /**
     * The name in a map's own words about a place. These are several lines, and the first is a label with the name in a colour,
     * in whatever language. Empty if there is no name.
     */
    public static String name(final String words) {
        final int end = words.indexOf('\n'), mark = words.indexOf(MARK);
        if (mark < 0 || end >= 0 && mark > end) return "";
        final StringBuilder b = new StringBuilder();
        for (int i = mark; i < (end < 0 ? words.length() : end); i++) {
            if (words.charAt(i) == MARK) i++;
            else b.append(words.charAt(i));
        }
        final String name = b.toString().strip();
        return name.startsWith("<") ? "" : name;
    }
}
