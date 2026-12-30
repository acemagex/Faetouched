package dev.acemagex.helve.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/** What a player may choose for themselves. */
final class ClientConfig {

    /** Where the words about a part stand. */
    enum Place { PART, CROSSHAIR }

    static final ModConfigSpec SPEC;
    static final ModConfigSpec.EnumValue<Place> WORDS;
    static final ModConfigSpec.DoubleValue ZOOM;
    static final ModConfigSpec.BooleanValue EASE;

    static {
        final ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        WORDS = b.comment("Where the words about a part stand: beside the part itself, or beside the crosshair.")
                .translation("helve.configuration.words").defineEnum("words", Place.PART);
        ZOOM = b.comment("How many times larger things are while you look closer. 1 leaves the view as it is, and shows the page alone.")
                .translation("helve.configuration.zoom").defineInRange("zoom", 2.5, 1, 8);
        EASE = b.comment("Whether the view glides there. Off, it is there at once.")
                .translation("helve.configuration.ease").define("ease", true);
        SPEC = b.build();
    }

    private ClientConfig() {
    }
}
