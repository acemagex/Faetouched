package dev.acemagex.heddle.timed;

import java.util.function.Consumer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Where the timed input's server-to-client payloads go on a client: the client half sets {@link #handler} at start-up,
 * so common code registers the payloads without naming a client class (suite/README.md). On a dedicated server it stays
 * empty and nothing arrives. Internal.
 */
public final class TimedClientBridge {

    private static volatile Consumer<CustomPacketPayload> handler = p -> { };

    private TimedClientBridge() {
    }

    public static void set(final Consumer<CustomPacketPayload> h) {
        handler = h;
    }

    public static void receive(final CustomPacketPayload payload) {
        handler.accept(payload);
    }
}
