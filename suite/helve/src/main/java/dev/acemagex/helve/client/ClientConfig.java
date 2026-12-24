package dev.acemagex.helve.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/** What a player may choose for themselves. */
final class ClientConfig {

    /** Where the words about a part stand. */
    enum Place { PART, CROSSHAIR }

    static final ModConfigSpec SPEC;
    static final ModConfigSpec.EnumValue<Place> WORDS;

    static {
        final ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        WORDS = b.comment("Where the words about a part stand: beside the part itself, or beside the crosshair.")
                .translation("helve.configuration.words").defineEnum("words", Place.PART);
        SPEC = b.build();
    }

    private ClientConfig() {
    }
}
