package dev.acemagex.helve.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/** What a player may choose for themselves. */
final class ClientConfig {

    /** Where the words about a part stand. */
    enum Place { CROSSHAIR, PART }

    static final ModConfigSpec SPEC;
    static final ModConfigSpec.EnumValue<Place> WORDS;

    static {
        final ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        WORDS = b.comment("Where the words about a part stand: beside the crosshair, or in the world beside the part.")
                .translation("helve.configuration.words").defineEnum("words", Place.CROSSHAIR);
        SPEC = b.build();
    }

    private ClientConfig() {
    }
}
