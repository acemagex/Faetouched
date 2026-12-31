package net.faetouched.fixes.fix.fabricapi;

import net.minecraft.network.Connection;
import net.neoforged.neoforge.common.extensions.ICommonPacketListener;

/** Apart from {@link LocalReceivers}, which is tested without the game. */
public final class EndedConnections {

    private EndedConnections() {
    }

    public static void forget(Connection ended) {
        LocalReceivers.forget(l -> l instanceof ICommonPacketListener listener && listener.getConnection() == ended);
    }
}
