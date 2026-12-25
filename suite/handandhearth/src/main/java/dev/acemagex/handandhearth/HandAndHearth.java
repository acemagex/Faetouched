package dev.acemagex.handandhearth;

import com.mojang.logging.LogUtils;
import dev.acemagex.handandhearth.command.HearthCommands;
import dev.acemagex.handandhearth.data.HearthData;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.slf4j.Logger;

/** Hand and Hearth's entry on both sides: its stations and processes, all from data (docs/index.md). It has no block of its own yet. */
@Mod(HandAndHearth.MOD_ID)
public final class HandAndHearth {

    public static final String MOD_ID = "handandhearth";
    private static final Logger LOG = LogUtils.getLogger();

    public HandAndHearth(final IEventBus modBus, final ModContainer container) {
        modBus.addListener(RegisterHeddleEvent.class, HearthData::register);
        NeoForge.EVENT_BUS.addListener(AddReloadListenerEvent.class, HearthData::onReload);
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> HearthCommands.register(e.getDispatcher()));
        LOG.info("Hand and Hearth {} loaded", container.getModInfo().getVersion());
    }
}
