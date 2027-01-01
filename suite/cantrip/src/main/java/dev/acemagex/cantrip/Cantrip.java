package dev.acemagex.cantrip;

import com.mojang.logging.LogUtils;
import dev.acemagex.cantrip.api.RegisterCantripEvent;
import dev.acemagex.cantrip.data.DefinitionsLoader;
import dev.acemagex.cantrip.cast.Casting;
import dev.acemagex.cantrip.cast.Messages;
import dev.acemagex.cantrip.command.CantripCommands;
import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.cantrip.data.ReadEnv;
import dev.acemagex.cantrip.piece.Pieces;
import dev.acemagex.cantrip.staff.Asking;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.Making;
import dev.acemagex.cantrip.staff.Staves;
import dev.acemagex.cantrip.station.RechargeSites;
import dev.acemagex.cantrip.test.ChannelRows;
import dev.acemagex.cantrip.test.Rows;
import dev.acemagex.cantrip.test.ShownRows;
import dev.acemagex.cantrip.test.StandRows;
import dev.acemagex.cantrip.test.SlicePack;
import dev.acemagex.cantrip.world.CantripEntities;
import dev.acemagex.cantrip.world.DriverHook;
import dev.acemagex.cantrip.workshop.Workshop;
import dev.acemagex.cantrip.world.Worlds;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.WornChangeEvent;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.ModLoader;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.slf4j.Logger;

/**
 * Cantrip's entry: it registers its pieces (and other mods', in {@link RegisterCantripEvent}), its components, entities and
 * messages, reads its data files on each load into {@link Definitions}, holds its server config, and joins the staves, the levels'
 * battles and casting to the game's events. The client's half is {@code client.CantripClient}. Under {@code -Dcantrip.test=true}
 * the vertical slice's built-in datapack is added.
 */
@Mod(Cantrip.MOD_ID)
public final class Cantrip {

    public static final String MOD_ID = "cantrip";
    /** {@code -Dcantrip.test=true}: the vertical slice's built-in datapack is added (the sketch, section 8). */
    public static final boolean TEST = Boolean.getBoolean("cantrip.test");
    private static final Logger LOG = LogUtils.getLogger();

    private static final Pieces PIECES = new Pieces();
    private static final Staves STAVES = new Staves();
    private static final Worlds WORLDS = new Worlds(STAVES);
    private static final Casting CASTING = new Casting(STAVES, WORLDS);
    /** The server rows, only under the test switch. */
    private static final Rows rows = TEST ? new Rows(STAVES) : null;
    private static volatile Definitions definitions = Definitions.EMPTY;

    public Cantrip(final IEventBus modBus, final ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, CantripConfig.SPEC, CantripConfig.FILE);
        modBus.addListener(ModConfigEvent.Loading.class, CantripConfig::onLoad);
        modBus.addListener(ModConfigEvent.Reloading.class, CantripConfig::onLoad);
        CantripItems.register(modBus);
        CantripEntities.register(modBus);
        RechargeSites.register(NeoForge.EVENT_BUS);
        Workshop.register(modBus, NeoForge.EVENT_BUS);
        modBus.addListener(FMLCommonSetupEvent.class, e -> e.enqueueWork(Cantrip::postRegistration));
        if (TEST) {
            modBus.addListener(AddPackFindersEvent.class, SlicePack::onAddPackFinders);
            modBus.addListener(RegisterHeddleEvent.class, ChannelRows::registerHeddle);
            modBus.addListener(RegisterHeddleEvent.class, ShownRows::registerHeddle);
            modBus.addListener(RegisterHeddleEvent.class, StandRows::registerHeddle);
            LOG.warn("Cantrip: -Dcantrip.test=true: the vertical slice's datapack is added");
        }
        NeoForge.EVENT_BUS.addListener(AddReloadListenerEvent.class, e -> e.addListener(
                // At a server's first start the other lookup, e.getRegistryAccess(), has no tags yet, and a file that names one in a
                // predicate of its own would be refused.
                new DefinitionsLoader(generation -> env(e.getServerResources().getRegistryLookup(), generation), d -> definitions = d)));
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> { if (e.getEntity() instanceof ServerPlayer p) STAVES.arrive(p); });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerRespawnEvent.class, e -> { if (e.getEntity() instanceof ServerPlayer p) STAVES.arrive(p); });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> { if (e.getEntity() instanceof ServerPlayer p) STAVES.leave(p); });
        NeoForge.EVENT_BUS.addListener(WornChangeEvent.class, e -> { if (e.getEntity() instanceof ServerPlayer p) STAVES.worn(p); });
        WORLDS.driver(DriverHook.load(ModList.get()::isLoaded));
        WORLDS.register(NeoForge.EVENT_BUS);
        CASTING.register(NeoForge.EVENT_BUS);
        modBus.addListener(RegisterPayloadHandlersEvent.class, e -> Messages.register(e, CASTING));
        modBus.addListener(RegisterHeddleEvent.class, WORLDS::registerHeddle);
        modBus.addListener(RegisterHeddleEvent.class, Making::registerHeddle);
        modBus.addListener(RegisterHeddleEvent.class, Asking::registerHeddle);
        modBus.addListener(RegisterHeddleEvent.class, CASTING::registerHeddle);
        if (rows != null) NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> rows.tick());
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> STAVES.clear());
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> CantripCommands.register(e.getDispatcher(), STAVES, WORLDS, rows));
        LOG.info("Cantrip {} loaded", container.getModInfo().getVersion());
    }

    /** RegisterCantripEvent, to each mod with its container active; then pieces are fixed. */
    private static void postRegistration() {
        ModLoader.postEventWrapContainerInModOrder(new RegisterCantripEvent(PIECES));
        PIECES.freeze();
        LOG.info("Cantrip: {} piece(s) registered: {}", PIECES.all().size(), PIECES.all().keySet());
        LOG.info("Cantrip: {} species behaviour(s) registered: {}", PIECES.behaviours().size(), PIECES.behaviours().keySet());
    }

    /** The reader's environment for one load: Heddle's rules over its registries, and the game's items, blocks, entity
     *  types and mob effects as that load holds them. */
    private static ReadEnv env(final HolderLookup.Provider registries, final long generation) {
        return new ReadEnv(HeddleApi.rules(registries), PIECES.all(), PIECES.behaviours(),
                id -> registries.lookupOrThrow(Registries.ITEM).get(ResourceKey.create(Registries.ITEM, id)).isPresent(),
                id -> registries.lookupOrThrow(Registries.BLOCK).get(ResourceKey.create(Registries.BLOCK, id)).isPresent(),
                id -> registries.lookupOrThrow(Registries.ENTITY_TYPE).get(ResourceKey.create(Registries.ENTITY_TYPE, id)).isPresent(),
                id -> registries.lookupOrThrow(Registries.MOB_EFFECT).get(ResourceKey.create(Registries.MOB_EFFECT, id)).isPresent(),
                id -> registries.lookupOrThrow(Registries.DAMAGE_TYPE).get(ResourceKey.create(Registries.DAMAGE_TYPE, id)).isPresent(),
                generation);
    }

    /** Every level's magic. */
    public static Worlds worlds() {
        return WORLDS;
    }

    /** Each player's staff and what they wear. */
    public static Staves staves() {
        return STAVES;
    }

    public static Casting casting() {
        return CASTING;
    }

    public static Pieces pieces() {
        return PIECES;
    }

    /** What the last load read (empty before the first). */
    public static Definitions definitions() {
        return definitions;
    }

    public static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
