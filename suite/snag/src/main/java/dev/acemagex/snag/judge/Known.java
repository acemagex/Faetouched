package dev.acemagex.snag.judge;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Places in the code that can be said in plain words, read from {@code META-INF/snag/known.txt}. Its first lines explain
 * how to add one. The first rule that fits a stack counts, so the special ones stand above the general ones.
 */
public final class Known {

    static final String FILE = "META-INF/snag/known.txt";

    enum Sort {
        /** What the owner was doing. */
        DOING,
        /** The same, and the owner is whoever called this place. */
        ASKED,
        /** Where the game was. */
        PLACE,
        /** A mod that only hands the game's own work on: it is not the owner of what runs above it. */
        PASSES,
        /** A wait somebody asked for, such as a limit on frames. */
        PURPOSE
    }

    /** @param type a class, or a package when it ends in a dot. @param method the start of a method's name, or "" for any. */
    record Rule(Sort sort, String type, String method, String words) {

        boolean fits(final StackTraceElement line) {
            final String name = line.getClassName();
            final boolean typeFits = type.endsWith(".") ? name.startsWith(type) : name.equals(type) || name.startsWith(type) && name.charAt(type.length()) == '$';
            return typeFits && line.getMethodName().contains(method);
        }
    }

    /**
     * A rule and where the stack fits it, counted from the top. {@code first} is the topmost line; {@code line} is the
     * same, or for {@code ASKED} the last of the game's own steps on the way there.
     */
    record Found(Rule rule, int first, int line) {
    }

    private final List<Rule> rules;

    Known(final List<Rule> rules) {
        this.rules = List.copyOf(rules);
    }

    public static Known read() {
        try (InputStream in = Known.class.getClassLoader().getResourceAsStream(FILE)) {
            if (in == null) throw new IllegalStateException(FILE + " is not in the jar");
            return parse(new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)).lines().toList());
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static Known parse(final List<String> lines) {
        final List<Rule> rules = new ArrayList<>();
        for (final String line : lines) {
            if (line.isBlank() || line.startsWith("#")) continue;
            final String[] part = line.split("\\|", 3);
            if (part.length != 3) throw new IllegalArgumentException("not sort | class.method | words: " + line);
            final String place = part[1].trim();
            final int hash = place.indexOf('#');
            rules.add(new Rule(Sort.valueOf(part[0].trim().toUpperCase(Locale.ROOT)), hash < 0 ? place : place.substring(0, hash), hash < 0 ? "" : place.substring(hash + 1), part[2].trim()));
        }
        return new Known(rules);
    }

    List<Rule> rules() {
        return rules;
    }

    /** Another task begins here, which the game runs while it waits for something else. */
    private static final Set<String> TASK = Set.of("doRunTask", "pollTask", "pollTaskInternal", "runAllTasks");

    static boolean isTask(final StackTraceElement line) {
        return TASK.contains(line.getMethodName());
    }

    /** The first rule of these sorts that fits any line. */
    Found find(final StackTraceElement[] stack, final Set<Sort> sorts) {
        for (final Rule rule : rules) {
            if (!sorts.contains(rule.sort)) continue;
            int first = -1;
            int last = -1;
            for (int i = 0; i < stack.length; i++) {
                if (first >= 0 && (rule.sort != Sort.ASKED || isTask(stack[i]))) break; // above another task it is that task's
                if (!rule.fits(stack[i])) continue;
                if (first < 0) first = i;
                last = i;
            }
            if (first >= 0) return new Found(rule, first, last);
        }
        return null;
    }

    boolean passes(final StackTraceElement line) {
        for (final Rule rule : rules) {
            if (rule.sort == Sort.PASSES && rule.fits(line)) return true;
        }
        return false;
    }
}
