package dev.acemagex.stint.golem;

import dev.acemagex.stint.api.StintApi;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Golems that make a recorded stint's piece again (docs/golems.md): a part of Stint with a switch of its own ({@link Switch}). It stands on Stint's
 * api alone, as another mod would, and nothing else in Stint names it but the entry point, the config file and the client's entry point.
 */
public final class Golems {

    private Golems() {
    }

    /** The one line {@code Stint} calls. */
    public static void register(final IEventBus modBus) {
        GolemThings.register(modBus);
        modBus.addListener(EntityAttributeCreationEvent.class, e -> e.put(GolemThings.GOLEM.get(), Golem.attributes().build()));
        modBus.addListener(FMLCommonSetupEvent.class, e -> e.enqueueWork(() -> StintApi.recordings().record(CharmItem::remembers, CharmItem::made)));
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (!Switch.on()) return;
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(GolemThings.HEARTH_ITEM);
            if (e.getTabKey() != CreativeModeTabs.TOOLS_AND_UTILITIES) return;
            e.accept(GolemThings.CHARM);
            e.accept(GolemThings.BLANK);
            e.accept(GolemThings.BODY);
        });
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> GolemCommands.register(e.getDispatcher()));
        // an item is never in a save before the file it names
        NeoForge.EVENT_BUS.addListener(LevelEvent.Save.class, e -> Shelf.settle());
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> Shelf.close());
    }
}
