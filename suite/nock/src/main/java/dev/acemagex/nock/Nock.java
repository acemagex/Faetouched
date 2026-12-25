package dev.acemagex.nock;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.UnusedUseEvent;
import dev.acemagex.nock.arrow.Arrows;
import dev.acemagex.nock.command.NockCommands;
import dev.acemagex.nock.item.LongbowItem;
import dev.acemagex.nock.item.NockItems;
import dev.acemagex.nock.stave.Staves;
import dev.acemagex.nock.stick.NockBlocks;
import dev.acemagex.nock.stick.NockSounds;
import dev.acemagex.nock.stick.StickBlock;
import dev.acemagex.nock.stick.StickPicks;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.slf4j.Logger;

/**
 * Nock's entry on both sides: the stave a bow is carved from, the tillering stick it is made on, and the arrows made at the fletching table (docs/index.md). The client half is
 * {@code dev.acemagex.nock.client.NockClient}.
 */
@Mod(Nock.MOD_ID)
public final class Nock {

    public static final String MOD_ID = "nock";
    private static final Logger LOG = LogUtils.getLogger();

    public Nock(final IEventBus modBus, final ModContainer container) {
        NockBlocks.register(modBus);
        NockItems.register(modBus);
        NockSounds.register(modBus);
        Staves.register(modBus);
        Arrows.register(modBus);
        modBus.addListener(RegisterHeddleEvent.class, e -> e.pickHandler(StickPicks.SCENE, new StickPicks()));
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> NockCommands.register(e.getDispatcher()));
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickBlock.class, StickBlock::usedSneaking);
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.LeftClickBlock.class, StickBlock::scrapedPast);
        NeoForge.EVENT_BUS.addListener(AnvilUpdateEvent.class, LongbowItem::joined);
        // before Stint, which listens at HIGH
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, UnusedUseEvent.class, Staves::used);
        LOG.info("Nock {} loaded", container.getModInfo().getVersion());
    }

    public static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
