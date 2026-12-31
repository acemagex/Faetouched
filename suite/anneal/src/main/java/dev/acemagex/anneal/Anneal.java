package dev.acemagex.anneal;

import com.mojang.logging.LogUtils;
import dev.acemagex.anneal.command.AnnealCommands;
import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.piece.AnnealItems;
import dev.acemagex.anneal.piece.PurityQuantity;
import dev.acemagex.anneal.piece.TemperQuantity;
import dev.acemagex.anneal.quench.PlungeLine;
import dev.acemagex.anneal.quench.Plunges;
import dev.acemagex.anneal.quench.QuenchStep;
import dev.acemagex.anneal.station.AnnealBlocks;
import dev.acemagex.anneal.station.AnnealSounds;
import dev.acemagex.anneal.station.StationBlock;
import dev.acemagex.anneal.station.TurnPlate;
import dev.acemagex.anneal.station.Visit;
import dev.acemagex.anneal.strike.PlatePicks;
import dev.acemagex.anneal.strike.StrikeStep;
import dev.acemagex.anneal.test.Rows;
import dev.acemagex.anneal.test.TagRows;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.TestSwitch;
import dev.acemagex.stint.api.RegisterStintEvent;
import dev.acemagex.stint.api.StepResolvedEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.slf4j.Logger;

/**
 * Anneal's entry on both sides: the bloomery, the forge hearth, the smith's anvil, the quench trough and the piece worked at them, all tuned by data
 * (docs/data-formats.md). Internal: other mods use {@code dev.acemagex.anneal.api} only. The client half is
 * {@code dev.acemagex.anneal.client.AnnealClient}.
 */
@Mod(Anneal.MOD_ID)
public final class Anneal {

    public static final String MOD_ID = "anneal";
    private static final Logger LOG = LogUtils.getLogger();

    public Anneal(final IEventBus modBus, final ModContainer container) {
        AnnealBlocks.register(modBus);
        AnnealItems.register(modBus);
        AnnealSounds.register(modBus);
        modBus.addListener(RegisterHeddleEvent.class, e -> {
            AnnealData.register(e);
            e.quantity(TemperQuantity.ID, new TemperQuantity());
            e.quantity(PurityQuantity.ID, new PurityQuantity());
            e.touchGuard(ResourceLocation.fromNamespaceAndPath(MOD_ID, "stroke"), Visit::guard);
            e.pickHandler(PlatePicks.ID, new PlatePicks());
            if (TestSwitch.on()) e.touchGuard(ResourceLocation.fromNamespaceAndPath(MOD_ID, "test"), Rows::guards);
        });
        modBus.addListener(RegisterPayloadHandlersEvent.class, TurnPlate::register);
        modBus.addListener(RegisterStintEvent.class, e -> {
            e.stepType(StrikeStep.ID, new StrikeStep());
            e.stepType(QuenchStep.ID, new QuenchStep());
            e.tracePath(PlungeLine.ID, new PlungeLine());
        });
        if (TestSwitch.on()) {
            modBus.addListener(AddPackFindersEvent.class, TagRows::onAddPackFinders);
            NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class, TagRows::started);
        }
        NeoForge.EVENT_BUS.addListener(StepResolvedEvent.class, Plunges::drawn);
        NeoForge.EVENT_BUS.addListener(AddReloadListenerEvent.class, AnnealData::onReload);
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> AnnealCommands.register(e.getDispatcher()));
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.LeftClickBlock.class, Anneal::struckInCreative);
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickBlock.class, StationBlock::usedSneaking);
        LOG.info("Anneal {} loaded", container.getModInfo().getVersion());
    }

    /** In creative a press breaks a block and never strikes it: a hammer leaves the anvil whole on both sides, and says why nothing happens. */
    private static void struckInCreative(final PlayerInteractEvent.LeftClickBlock e) {
        if (!e.getEntity().isCreative() || !e.getItemStack().is(AnnealItems.HAMMERS) || !e.getLevel().getBlockState(e.getPos()).is(AnnealBlocks.SMITHS_ANVIL)) return;
        e.setCanceled(true);
        if (e.getEntity() instanceof ServerPlayer player && e.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START) {
            StationBlock.say(player, Component.translatable("anneal.strike.creative"));
        }
    }
}
