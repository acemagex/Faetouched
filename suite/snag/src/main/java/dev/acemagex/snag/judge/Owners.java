package dev.acemagex.snag.judge;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Whose code a stack shows: the mod nearest to the top, which is the one that ran or that called into the game.
 *
 * <p>The game puts every mod into a Java module of its own. What a mod adds to the game's own classes by a mixin sits in
 * the game's module, but Mixin writes the mod's ID into the method's name.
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

    /** A redirect stands in the place of one call. When the game's own code runs right above it, it made that call after all. */
    private static boolean ofTheGame(final StackTraceElement line) {
        return "minecraft".equals(line.getModuleName()) && injectedBy(line.getMethodName()) == null;
    }

    /** The mod, or null when nothing but the game, Java and libraries is in the stack from {@code from} downwards. */
    static String of(final StackTraceElement[] stack, final int from, final Names names, final Known known) {
        boolean handedOver = false;
        StackTraceElement above = null; // the line above this one, without those that only pass calls on
        for (int i = from; i < stack.length; i++) {
            if (known.passes(stack[i])) continue;
            final StackTraceElement called = above;
            above = stack[i];
            final String method = stack[i].getMethodName();
            if (method.contains(HANDED_OVER)) {
                handedOver = true;
                continue;
            }
            final String injected = injectedBy(method);
            if (injected != null) {
                // A mod that only passed the call on is not the owner: the time went into what it stands in front of.
                final boolean passedOn = method.startsWith("wrap") && handedOver || method.startsWith("redirect") && called != null && ofTheGame(called);
                if (method.startsWith("wrap")) handedOver = false;
                if (!passedOn && names.isMod(injected)) return injected;
                continue;
            }
            final String mod = names.modOf(stack[i].getModuleName());
            if (mod != null) return mod;
        }
        return null;
    }
}
