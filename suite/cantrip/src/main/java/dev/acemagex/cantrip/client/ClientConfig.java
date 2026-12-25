package dev.acemagex.cantrip.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/** {@code config/cantrip-client.toml}: where the staff stands on the HUD, and whether bolts wait for the server. Read as it is drawn, so an edit shows at once. */
final class ClientConfig {

    enum Side { LEFT, RIGHT }

    static final ModConfigSpec SPEC;
    static final ModConfigSpec.BooleanValue BOLTS_AT_ONCE;
    static final ModConfigSpec.BooleanValue SHOWN;
    static final ModConfigSpec.EnumValue<Side> SIDE;
    static final ModConfigSpec.IntValue DX;
    static final ModConfigSpec.IntValue DY;
    static final ModConfigSpec.DoubleValue SCALE;

    static {
        final ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("hud");
        SHOWN = b.comment("The staff's four faces beside the hotbar, while the staff you are attuned to is in either hand.").define("shown", true);
        SIDE = b.comment("The side of the hotbar they stand on, past the off hand's slot.").defineEnum("side", Side.LEFT);
        DX = b.comment("Moved right by this many pixels of the HUD (left, below 0).").defineInRange("dx", 0, -2000, 2000);
        DY = b.comment("Moved down by this many (up, below 0).").defineInRange("dy", 0, -2000, 2000);
        SCALE = b.comment("Their size.").defineInRange("scale", 1.0, 0.5, 3.0);
        b.pop();
        b.push("casting");
        BOLTS_AT_ONCE = b.comment("Your own bolts are drawn as you press, before the server's answer. Off, they appear once the server has let them go.").define("bolts_at_once", true);
        b.pop();
        SPEC = b.build();
    }

    private ClientConfig() {
    }
}
