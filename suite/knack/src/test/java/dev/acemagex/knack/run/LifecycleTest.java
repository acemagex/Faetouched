package dev.acemagex.knack.run;

import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.knack.TestEnv;
import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.data.Definitions;
import dev.acemagex.knack.data.KnackReader;
import dev.acemagex.knack.data.KnackSet;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.BusBuilder;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.junit.jupiter.api.Test;

/** What the server's events do to the definitions, over a bus of the test's own. */
class LifecycleTest {

    private static KnackSet world(final String knack) {
        final ResourceLocation id = ResourceLocation.parse(knack);
        final KnackDefinition<?> d = KnackReader.read(id, TestEnv.json("{ \"format\": 1, \"behaviour\": \"knack:test_flat\" }"), TestEnv.env(LogicalSide.SERVER)).getOrThrow();
        return new KnackSet(Map.of(id, d), List.of(), Map.of(), List.of());
    }

    @Test
    void oneWorldsSetIsNeverTheNextWorldsFallback() {
        final Definitions definitions = new Definitions();
        final IEventBus bus = BusBuilder.builder().build();
        new Lifecycle(new RunningImpl(() -> null, () -> null), definitions, p -> true).register(bus);
        definitions.set(LogicalSide.SERVER, world("mypack:first"));
        bus.post(new ServerStoppedEvent(null));
        // a second world, opened in the same game: its first load
        definitions.set(LogicalSide.SERVER, world("mypack:second"));
        final ResourceLocation first = ResourceLocation.parse("mypack:first");
        assertTrue(definitions.previousServer().flatMap(p -> p.knack(first)).isEmpty(), "the first world's knack is still the second's fallback");
    }

    @Test
    void aReloadStillFallsBackOnTheSetBeforeIt() {
        final Definitions definitions = new Definitions();
        definitions.set(LogicalSide.SERVER, world("mypack:first"));
        definitions.set(LogicalSide.SERVER, world("mypack:second"));
        final ResourceLocation first = ResourceLocation.parse("mypack:first");
        assertTrue(definitions.previousServer().flatMap(p -> p.knack(first)).isPresent(), "a run whose file a reload removed still ends through its behaviour");
    }
}
