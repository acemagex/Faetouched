package net.faetouched.fixes.fix.flight;

import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client classes: touched only in a game with a window. */
final class FlightClient {

    private FlightClient() {
    }

    /** The next server may not have the fix, and then flight is the game's own there. */
    static void setup() {
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, event -> FlightSettings.told(null));
    }
}
