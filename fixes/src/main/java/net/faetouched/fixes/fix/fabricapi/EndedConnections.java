package net.faetouched.fixes.fix.fabricapi;

import net.minecraft.network.Connection;
import net.minecraft.util.thread.ReentrantBlockableEventLoop;
import net.neoforged.neoforge.common.extensions.ICommonPacketListener;

/** Whose listeners go from the {@link LocalReceivers}. */
public final class EndedConnections {

    private EndedConnections() {
    }

    public static void forget(Connection ended) {
        LocalReceivers.forget(l -> l instanceof ICommonPacketListener listener && listener.getConnection() == ended);
    }

    /** All that listen for this server. The game ends its guests' connections without a word when the host leaves. */
    public static void forgetAllOf(ReentrantBlockableEventLoop<?> stopped) {
        LocalReceivers.forget(l -> l instanceof ICommonPacketListener listener && listener.getMainThreadEventLoop() == stopped);
    }

    /** Whoever would be entered now would never be forgotten: the end of the connection has been told already. */
    public static boolean isOver(ICommonPacketListener listener) {
        return !listener.getConnection().isConnected();
    }
}
