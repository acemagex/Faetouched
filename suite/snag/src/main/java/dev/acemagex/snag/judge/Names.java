package dev.acemagex.snag.judge;

/** What the running game knows about its mods. */
public interface Names {

    /** The mod whose code a Java module holds, or null for the game, NeoForge, Java and shared libraries. */
    String modOf(String module);

    /** Whether there is a mod with this ID, other than the game and NeoForge. */
    boolean isMod(String id);

    /** The name players know a mod by. */
    String nameOf(String mod);

    /** The mod whose file brings this one along, or null. */
    String broughtBy(String mod);

    /** A name that says more than the mod's, where the rest of the stack from line {@code at} downwards tells: a script that a mod runs. */
    default String closer(final String mod, final StackTraceElement[] stack, final int at) {
        return mod;
    }
}
