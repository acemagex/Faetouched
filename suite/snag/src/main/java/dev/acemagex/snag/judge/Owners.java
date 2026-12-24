package dev.acemagex.snag.judge;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Whose code a stack shows: the mod nearest to the top, which is the one that ran or that called into the game.
 *
 * <p>The game puts every mod into a Java module of its own. What a mod adds to the game's own classes by a mixin sits in
 * the game's module, but Mixin writes the mod's ID into the names of injected methods.
 */
public final class Owners {

    private static final Pattern INJECTED = Pattern.compile("^(?:handler|redirect|wrapOperation|wrapWithCondition|wrapMethod|modify\\w*|localvar|args|constant|inject\\w*|getMethod|shadow)\\$[a-z0-9]{3,8}\\$([a-z0-9_.-]+)\\$.*");
    /** Other methods of a mixin that had to be renamed, lambdas above all: "md9a64f4$unium$lambda$...". */
    private static final Pattern RENAMED = Pattern.compile("^md[0-9a-z]{6}\\$([a-z0-9_.-]+)\\$.*");
    /** Where a mod's wrapper hands over to what it wraps. */
    private static final String HANDED_OVER = "mixinextras$bridge$";

    private Owners() {
    }

    /** The mod ID in the name Mixin gave a method, or null. */
    static String injectedBy(final String method) {
        if (method.indexOf('$') < 0) return null;
        Matcher m = INJECTED.matcher(method);
        if (m.matches()) return m.group(1);
        m = RENAMED.matcher(method);
        return m.matches() ? m.group(1) : null;
    }

    /** The mod a line belongs to by its name or its module, or null. */
    private static String modOf(final StackTraceElement line, final Names names) {
        final String method = line.getMethodName();
        final String injected = injectedBy(method);
        if (injected != null) return names.isMod(injected) ? injected : null;
        final String mod = names.modOf(line.getModuleName());
        if (mod != null) return mod;
        // Many mods put their ID in front of the methods they add: "connectivity$wrapSend".
        final int dollar = method.indexOf('$');
        return dollar > 0 && names.isMod(method.substring(0, dollar)) ? method.substring(0, dollar) : null;
    }

    private static boolean ofTheGame(final StackTraceElement line, final Names names) {
        return ("minecraft".equals(line.getModuleName()) || "neoforge".equals(line.getModuleName())) && injectedBy(line.getMethodName()) == null && !line.getMethodName().contains(HANDED_OVER) && modOf(line, names) == null;
    }

    /**
     * A bridge is where a wrapper calls on. Between it and the wrapper's own line there may be the wrapper's lambdas and
     * helper classes, but none of the game's own lines.
     *
     * @return the wrapper's line, or -1 when nothing below was wrapped around this call
     */
    private static int wrapperOf(final StackTraceElement[] stack, final int bridge, final Names names) {
        for (int i = bridge + 1; i < stack.length; i++) {
            final String method = stack[i].getMethodName();
            if (!method.contains(HANDED_OVER) && method.startsWith("wrap") && injectedBy(method) != null) return i;
            if (ofTheGame(stack[i], names)) return -1;
        }
        return -1;
    }

    /** The mod, or null when nothing but the game, Java and libraries is in the stack from {@code from} downwards. */
    static String of(final StackTraceElement[] stack, final int from, final Names names, final Known known) {
        return of(stack, at(stack, from, names, known), names);
    }

    /** The mod whose line {@link #at} found, or null for -1. */
    static String of(final StackTraceElement[] stack, final int at, final Names names) {
        return at < 0 ? null : names.closer(modOf(stack[at], names), stack, at);
    }

    /** A line in short, for who wants to look it up in the code: "LevelChunkSection.astages$getBlockState". What Mixin puts in front of a name is left out. */
    static String inShort(final StackTraceElement line) {
        final String type = line.getClassName();
        final String method = line.getMethodName();
        Matcher m = INJECTED.matcher(method);
        if (!m.matches()) m = RENAMED.matcher(method);
        return type.substring(type.lastIndexOf('.') + 1) + "." + (m.matches() ? method.substring(m.end(1) + 1) : method);
    }

    /** The line of the stack that shows whose code it is, or -1 when nothing but the game, Java and libraries is in it from {@code from} downwards. */
    static int at(final StackTraceElement[] stack, final int from, final Names names, final Known known) {
        StackTraceElement above = null; // the line above this one, without those that only pass calls on
        for (int i = from; i < stack.length; i++) {
            if (known.passes(stack[i])) continue;
            final String method = stack[i].getMethodName();
            if (method.contains(HANDED_OVER)) {
                // The time went into what the wrapper stands in front of, so the wrapper and all its lines are left out.
                final int wrapper = wrapperOf(stack, i, names);
                if (wrapper >= 0) i = wrapper;
                continue;
            }
            // A redirect stands in the place of one call. When the game's own code runs right above it, it made that call after all.
            final boolean passedOn = method.startsWith("redirect$") && above != null && ofTheGame(above, names);
            above = stack[i];
            if (passedOn) continue;
            if (modOf(stack[i], names) != null) return i;
        }
        return -1;
    }
}
