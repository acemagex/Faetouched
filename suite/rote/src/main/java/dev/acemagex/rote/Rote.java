package dev.acemagex.rote;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.TestSwitch;
import dev.acemagex.rote.command.RoteCommands;
import dev.acemagex.rote.golem.Golem;
import dev.acemagex.rote.recording.CharmItem;
import dev.acemagex.rote.recording.Shelf;
import dev.acemagex.stint.api.StintApi;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.slf4j.Logger;

/**
 * Rote's entry on both sides: a charm that remembers the last piece its wearer made, and a golem that makes that piece again beside a hearth
 * (suite/rote/docs/index.md). No recipe makes any of it yet. The client half is {@code dev.acemagex.rote.client.RoteClient}.
 */
@Mod(Rote.MOD_ID)
public final class Rote {

    public static final String MOD_ID = "rote";
    private static final Logger LOG = LogUtils.getLogger();

    public Rote(final IEventBus modBus, final ModContainer container) {
        RoteThings.register(modBus);
        modBus.addListener(EntityAttributeCreationEvent.class, e -> e.put(RoteThings.GOLEM.get(), Golem.attributes().build()));
        modBus.addListener(FMLCommonSetupEvent.class, e -> e.enqueueWork(() -> StintApi.recordings().record(CharmItem::remembers, CharmItem::made)));
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> RoteCommands.register(e.getDispatcher()));
        // an item is never in a save before the file it names
        NeoForge.EVENT_BUS.addListener(LevelEvent.Save.class, e -> Shelf.settle());
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> Shelf.close());
        LOG.info("Rote {} loaded", container.getModInfo().getVersion());
    }

    public static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    /** {@code -Drote.test=true}, or Heddle's test switch: its rows run with the first alone, where Heddle takes no stand-in but a worker. */
    public static boolean testing() {
        return Boolean.getBoolean("rote.test") || TestSwitch.on();
    }
}
