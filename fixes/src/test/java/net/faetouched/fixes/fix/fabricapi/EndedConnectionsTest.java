package net.faetouched.fixes.fix.fabricapi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.Set;

import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.util.thread.ReentrantBlockableEventLoop;
import net.neoforged.neoforge.common.extensions.ICommonPacketListener;
import org.junit.jupiter.api.Test;

/** Listeners that answer two questions only: whose connection, and which server. */
class EndedConnectionsTest {

    private static final class Server extends ReentrantBlockableEventLoop<Runnable> {
        Server() {
            super("test");
        }

        @Override
        protected Runnable wrapRunnable(Runnable task) {
            return task;
        }

        @Override
        protected boolean shouldRun(Runnable task) {
            return true;
        }

        @Override
        protected Thread getRunningThread() {
            return Thread.currentThread();
        }
    }

    private static ICommonPacketListener listener(Connection connection, Server server) {
        return (ICommonPacketListener) Proxy.newProxyInstance(EndedConnectionsTest.class.getClassLoader(),
                new Class<?>[] {ICommonPacketListener.class}, (self, method, args) -> switch (method.getName()) {
                    case "getConnection" -> connection;
                    case "getMainThreadEventLoop" -> server;
                    case "hashCode" -> System.identityHashCode(self);
                    case "equals" -> self == args[0];
                    case "toString" -> "listener";
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    private static Connection connection() {
        return new Connection(PacketFlow.SERVERBOUND);
    }

    @Test
    void theEndOfOneConnectionLeavesTheOthers() {
        Server server = new Server();
        Connection leaving = connection();
        ICommonPacketListener stays = listener(connection(), server);
        Map<Object, String> table = LocalReceivers.table();
        table.put(listener(leaving, server), "leaves");
        table.put(stays, "stays");
        EndedConnections.forget(leaving);
        assertEquals(Set.of(stays), table.keySet());
    }

    @Test
    void aStoppedServerTakesItsGuestsAndNobodyElses() {
        Server stopped = new Server();
        ICommonPacketListener elsewhere = listener(connection(), new Server());
        Map<Object, String> table = LocalReceivers.table();
        table.put(listener(connection(), stopped), "a guest");
        table.put(listener(connection(), stopped), "another");
        table.put(elsewhere, "stays");
        EndedConnections.forgetAllOf(stopped);
        assertEquals(Set.of(elsewhere), table.keySet());
    }

    @Test
    void aClosedConnectionIsOverAndAnOpenOneIsNot() {
        Connection connection = connection();
        EmbeddedChannel channel = new EmbeddedChannel(connection);
        assertFalse(EndedConnections.isOver(listener(connection, new Server())));
        channel.close();
        assertTrue(EndedConnections.isOver(listener(connection, new Server())));
    }
}
