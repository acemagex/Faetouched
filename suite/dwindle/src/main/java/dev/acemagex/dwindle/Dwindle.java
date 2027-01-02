package dev.acemagex.dwindle;

import com.mojang.logging.LogUtils;
import dev.acemagex.dwindle.api.DwindleApi;
import dev.acemagex.dwindle.body.Body;
import dev.acemagex.dwindle.body.Floor;
import dev.acemagex.dwindle.body.Settings;
import dev.acemagex.dwindle.body.Sizes;
import dev.acemagex.dwindle.body.Small;
import dev.acemagex.dwindle.cells.Keeper;
import dev.acemagex.dwindle.cells.TinyBlockEntity;
import dev.acemagex.dwindle.command.DwindleCommands;
import dev.acemagex.dwindle.hands.Hands;
import dev.acemagex.dwindle.net.ChooseMessage;
import dev.acemagex.dwindle.net.GrowMessage;
import dev.acemagex.dwindle.net.NumbersMessage;
import dev.acemagex.dwindle.net.TakeMessage;
import dev.acemagex.dwindle.tiny.Comforts;
import dev.acemagex.dwindle.tiny.Crossed;
import dev.acemagex.dwindle.tiny.Harmless;
import dev.acemagex.dwindle.tiny.Refused;
import dev.acemagex.dwindle.tiny.Unnoticed;
import dev.acemagex.dwindle.tiny.Voice;
import dev.acemagex.dwindle.tiny.WayIn;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.SmallBodies;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.slf4j.Logger;

/**
 * Dwindle's entry on both sides: a player's body follows its size (docs/body.md), shrinking and growing (docs/growing.md), what is
 * different for a tiny player (docs/tiny.md), and what tiny hands build (docs/tiny-hands.md). The client half, which is the camera and a key, is {@code dev.acemagex.dwindle.client}.
 */
@Mod(Dwindle.MOD_ID)
public final class Dwindle {

    public static final String MOD_ID = "dwindle";
    private static final Logger LOG = LogUtils.getLogger();

    public Dwindle(final IEventBus modBus, final ModContainer container) {
        Settings.register(container);
        modBus.addListener(ModConfigEvent.Loading.class, e -> Settings.read(e.getConfig()));
        modBus.addListener(ModConfigEvent.Reloading.class, e -> Settings.read(e.getConfig()));
        modBus.addListener(RegisterPayloadHandlersEvent.class, NumbersMessage::register);
        modBus.addListener(RegisterPayloadHandlersEvent.class, GrowMessage::register);
        modBus.addListener(RegisterPayloadHandlersEvent.class, TakeMessage::register);
        modBus.addListener(RegisterPayloadHandlersEvent.class, ChooseMessage::register);
        modBus.addListener(RegisterHeddleEvent.class, e -> e.touchGuard(id("not_while_tiny"), Refused::touches));
        // as work for later: done once every mod has had its say about the attributes' ranges
        modBus.addListener(FMLLoadCompleteEvent.class, e -> e.enqueueWork(Floor::lower));
        Small.ATTACHMENTS.register(modBus);

        Keeper.find(ModList.get()::isLoaded);
        final Sizes sizes = new Sizes();
        DwindleApi.install(sizes);
        final IEventBus game = NeoForge.EVENT_BUS;
        game.addListener(ServerStartingEvent.class, e -> Settings.take(e.getServer()));
        game.addListener(RegisterCommandsEvent.class, e -> DwindleCommands.register(e.getDispatcher()));
        game.addListener(PlayerTickEvent.Pre.class, e -> {
            if (e.getEntity() instanceof ServerPlayer player) {
                sizes.ticks(player);
                if (SmallBodies.tiny(player)) {
                    Unnoticed.tick(player);
                    Refused.letGo(player);
                    Comforts.tick(player);
                }
            } else if (e.getEntity().isLocalPlayer()) Body.follow(e.getEntity());
        });
        game.addListener(LivingEvent.LivingJumpEvent.class, e -> Body.jumped(e.getEntity()));
        game.addListener(LivingKnockBackEvent.class, e -> e.setStrength((float) (e.getStrength() * Body.push(e.getEntity()))));
        game.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer player) sizes.joined(player);
        });
        game.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer player) sizes.left(player);
        });
        // after NeoForge, which brings over what is kept of the old body
        game.addListener(EventPriority.LOW, PlayerEvent.Clone.class, e -> {
            if (e.getOriginal() instanceof ServerPlayer old && e.getEntity() instanceof ServerPlayer now) sizes.renewed(old, now, e.isWasDeath());
        });
        game.addListener(PlayerEvent.PlayerRespawnEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer player) sizes.stands(player);
        });
        TinyBlockEntity.register(modBus, game);
        Hands.register(modBus, game);
        WayIn.register(modBus, game);
        Unnoticed.register(game);
        Harmless.register(game);
        Refused.register(game);
        Comforts.register(game);
        Crossed.register(game);
        Voice.register(game);
        LOG.info("Dwindle {} loaded", container.getModInfo().getVersion());
    }

    public static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
