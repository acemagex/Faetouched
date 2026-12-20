package dev.acemagex.knack.client.behaviour;

import dev.acemagex.heddle.api.client.RegisterHeddleClientEvent;
import dev.acemagex.knack.api.client.RegisterKnackClientEvent;
import dev.acemagex.knack.client.behaviour.burst.BurstClient;
import dev.acemagex.knack.client.behaviour.ramp.RampClient;

/** The client halves of Knack's own behaviours (segments 3 and 4 fill them; this file stays as the core wrote it). */
public final class ClientBuiltins {

    private ClientBuiltins() {
    }

    public static void register(final RegisterKnackClientEvent e) {
        RampClient.register(e);
        BurstClient.register(e);
    }

    public static void registerHeddle(final RegisterHeddleClientEvent e) {
        RampClient.registerHeddle(e);
        BurstClient.registerHeddle(e);
    }
}
