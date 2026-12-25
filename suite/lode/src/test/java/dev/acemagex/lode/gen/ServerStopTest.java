package dev.acemagex.lode.gen;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.neoforged.bus.api.BusBuilder;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.junit.jupiter.api.Test;

/**
 * What the generator keeps of a server once it has stopped. The ores it compiled name their server, so while they are
 * kept a world left for the title screen, or for another player's server, stays in memory with its levels.
 */
class ServerStopTest {

    private static void letsGo(final Consumer<IEventBus> post) throws ReflectiveOperationException {
        final Generator generator = new Generator(() -> null);
        final IEventBus bus = BusBuilder.builder().build();
        generator.listen(bus);
        final Field ores = Generator.class.getDeclaredField("ores");
        ores.setAccessible(true);
        ores.set(generator, new Generator.Ores(null, List.of(), Map.of()));
        bus.post(new Event() { });
        assertNotNull(ores.get(generator), "kept while the server runs");
        post.accept(bus);
        assertNull(ores.get(generator), "the ores, and with them their server");
    }

    @Test
    void aStoppedServerIsLetGo() throws ReflectiveOperationException {
        letsGo(bus -> bus.post(new ServerStoppedEvent(null)));
    }

    @Test
    void aNewServerStartsWithNoneOfTheLastOnesOres() throws ReflectiveOperationException {
        letsGo(bus -> bus.post(new ServerAboutToStartEvent(null)));
    }
}
