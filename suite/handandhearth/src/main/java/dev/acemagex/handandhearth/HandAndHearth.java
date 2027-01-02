package dev.acemagex.handandhearth;

import com.mojang.logging.LogUtils;
import dev.acemagex.handandhearth.api.StackHooks;
import dev.acemagex.handandhearth.board.Served;
import dev.acemagex.handandhearth.command.HearthCommands;
import dev.acemagex.handandhearth.data.HearthData;
import dev.acemagex.handandhearth.host.HostBlock;
import dev.acemagex.handandhearth.host.Pieces;
import dev.acemagex.handandhearth.host.StationRule;
import dev.acemagex.handandhearth.stack.Heaps;
import dev.acemagex.handandhearth.stack.OpenStacks;
import dev.acemagex.handandhearth.stack.StackBlock;
import dev.acemagex.handandhearth.stack.StackRows;
import dev.acemagex.handandhearth.test.Acts;
import dev.acemagex.handandhearth.test.Can;
import dev.acemagex.handandhearth.vessel.Lid;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.TestSwitch;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.slf4j.Logger;

/** Hand and Hearth's entry on both sides: its stations and processes, all from data, and the blocks they run in (docs/index.md). */
@Mod(HandAndHearth.MOD_ID)
public final class HandAndHearth {

    public static final String MOD_ID = "handandhearth";
    private static final Logger LOG = LogUtils.getLogger();

    public HandAndHearth(final IEventBus modBus, final ModContainer container) {
        StackHooks.install(new OpenStacks());
        modBus.addListener(RegisterHeddleEvent.class, HearthData::register);
        modBus.addListener(RegisterHeddleEvent.class, Lid::register);
        modBus.addListener(RegisterHeddleEvent.class, StationRule::register);
        Pieces.register(modBus);
        HearthBlocks.register(modBus);
        modBus.addListener(RegisterPayloadHandlersEvent.class, Served::register);
        NeoForge.EVENT_BUS.addListener(UseItemOnBlockEvent.class, Heaps::used);
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickBlock.class, HostBlock::usedSneaking);
        if (TestSwitch.on()) {
            modBus.addListener(RegisterHeddleEvent.class, Acts::register);
            modBus.addListener(RegisterCapabilitiesEvent.class, Can::register);
            StackRows.listen();
        }
        NeoForge.EVENT_BUS.addListener(AddReloadListenerEvent.class, HearthData::onReload);
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> HearthCommands.register(e.getDispatcher()));
        LOG.info("Hand and Hearth {} loaded", container.getModInfo().getVersion());
    }
}
