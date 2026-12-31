package dev.acemagex.stint.golem;

import dev.acemagex.stint.pattern.PatternConfig;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Whether there are golems in this world: {@code golems.enabled} in {@code config/stint-server.toml}, off as shipped. Off, nothing of them can be had
 * or used, and what a world already holds stands still as in land that is not loaded; nothing is lost. The server decides, and tells a client as it joins.
 */
public final class Switch {

    private static ModConfigSpec.BooleanValue enabled;
    /** For the rows alone: in place of the setting; null for none. */
    public static Boolean forTest;

    private Switch() {
    }

    /** Its part of Stint's server config. */
    public static void define(final ModConfigSpec.Builder b) {
        b.push("golems");
        enabled = b.comment("Golems: a charm that remembers finished pieces, recordings of them, a hearth, and golems that make a piece again.",
                "Off: none of it can be had or used, and what a world already holds stands still until it is on again.")
                .define("enabled", false);
        b.pop();
    }

    /** A client that has not been told yet takes it as off. */
    static boolean on() {
        return forTest != null ? forTest : PatternConfig.SPEC.isLoaded() && enabled.get();
    }

    /** A player's own game may not have heard of a change yet: there it leaves the answer to the server. */
    static boolean on(final Level level) {
        return level.isClientSide || on();
    }

    static void set(final boolean now) {
        enabled.set(now);
        PatternConfig.SPEC.save();
    }
}
