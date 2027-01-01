package dev.acemagex.stint.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/** What a player may choose for themselves, in {@code stint-client.toml} (0.22.0). */
final class WordsConfig {

    static final ModConfigSpec SPEC;
    /** Whether words stand beside a piece of work. */
    static final ModConfigSpec.BooleanValue SHOW;
    /** Set by the game: whether this player has changed the chip once. */
    static final ModConfigSpec.BooleanValue SIZE_KNOWN;

    /** Set by the game: whether this player has looked closer at a tracing table once. */
    static final ModConfigSpec.BooleanValue CLOSER_KNOWN;

    static {
        final ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("words");
        SHOW = b.comment("Short words beside a piece of work you look at: how to start it, and how to change the chip.").define("show", true);
        SIZE_KNOWN = b.comment("The game sets this once you have changed the chip, and the words about it are gone. Set it to false to read them again.").define("chip_known", false);
        CLOSER_KNOWN = b.comment("The game sets this once you have looked closer at a tracing table, and the words about it are gone. Set it to false to read them again.").define("closer_known", false);
        b.pop();
        SPEC = b.build();
    }

    private WordsConfig() {
    }

    /** The player changed the chip: they need no telling any more, in this world or another. */
    static void sizeKnown() {
        known(SIZE_KNOWN);
    }

    static void closerKnown() {
        known(CLOSER_KNOWN);
    }

    private static void known(final ModConfigSpec.BooleanValue what) {
        if (!SPEC.isLoaded() || what.get()) return;
        what.set(true);
        what.save();
    }
}
