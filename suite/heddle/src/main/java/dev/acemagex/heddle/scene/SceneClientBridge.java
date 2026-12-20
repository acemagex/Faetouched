package dev.acemagex.heddle.scene;

import java.util.function.Consumer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Where the server-to-client payloads of 0.10.0 go on a client ({@link ScenePayloads.Effect},
 * {@link ScenePayloads.TestScene}): the client half sets the handler at start-up, so common code registers the payloads
 * without naming a client class (suite/README.md, rule 4). On a dedicated server it stays empty. Internal.
 */
public final class SceneClientBridge {

    private static volatile Consumer<CustomPacketPayload> handler = p -> { };

    private SceneClientBridge() {
    }

    public static void set(final Consumer<CustomPacketPayload> h) {
        handler = h;
    }

    public static void receive(final CustomPacketPayload payload) {
        handler.accept(payload);
    }
}
