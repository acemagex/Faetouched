package dev.acemagex.effluvia.test;

import dev.acemagex.effluvia.api.CloudLook;
import dev.acemagex.effluvia.cloud.CloudBlock;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The clouds the server rows use, registered only under {@code -Deffluvia.test=true}. */
public final class TestClouds {

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("effluvia");
    static final DeferredBlock<CloudBlock> RISING = BLOCKS.register("test_rising", () -> new CloudBlock(new CloudLook(true, 0xE8EEF2, 7)));
    static final DeferredBlock<CloudBlock> SINKING = BLOCKS.register("test_sinking", () -> new CloudBlock(new CloudLook(false, 0x6B8F3A, 0)));

    private TestClouds() {
    }

    public static void register(final IEventBus modBus) {
        BLOCKS.register(modBus);
        modBus.addListener(AddPackFindersEvent.class, TestData::onAddPackFinders);
        final TestCommand command = new TestCommand();
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> command.register(e.getDispatcher()));
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> command.tick(e.getServer()));
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> command.stopped());
    }
}
