package dev.acemagex.wicket.room;

import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.doorway.Doorway;
import dev.acemagex.wicket.flight.Plan;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.OptionalInt;
import dev.acemagex.wicket.start.Progress;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.NeoForgeConfig;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.ClientInformationUpdatedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.slf4j.Logger;

/** The castle's own server: the castle of {@link Building}, new at every start, by night. Nothing here runs in a game or on another server. */
public final class Room {

    private static final Logger LOG = LogUtils.getLogger();
    private static final String READY = "ready.txt";
    /** The middle of the night. */
    private static final int MIDNIGHT = 18_000;
    /** So many ticks after coming back from a world the land beyond the castle follows: by then the short way in is flown. */
    private static final int LAND_FOLLOWS = 160;
    /** Kinds of recipes that JEI registers in the game alone, though the game numbers them like any other. */
    private static final String[] JEI_ALONE = {"jei_shaped", "jei_smelting"};

    /** How often somebody has come into this castle. */
    private static int visits;
    /** In this visit all of the land is sent. */
    private static boolean whole;

    private Room() {
    }

    /** @param wanted the name of the castle that the settings of the game ask for, or nothing */
    public static void listen(final IEventBus modBus, final Path castle, final String wanted) {
        Progress.reach(castle, Progress.Step.MODS);
        final Plan plan;
        try {
            // the server opens its world only after its mods are there. Its own folder is the castle's, save for one that a test lends
            final Path world = FMLPaths.GAMEDIR.get().resolve("world");
            final long begun = Util.getNanos();
            plan = Building.put(castle, wanted, ModList.get()::isLoaded, world);
            // for the game, which knows the castle's folder alone
            Files.copy(world.resolve(Building.PLAN), castle.resolve(Building.PLAN), StandardCopyOption.REPLACE_EXISTING);
            LOG.info("Wicket: the castle's land is laid out in {} ms", (Util.getNanos() - begun) / 1_000_000);
        } catch (final IOException x) {
            throw new UncheckedIOException(x);
        }
        Rest.listen();
        modBus.addListener(EventPriority.LOWEST, RegisterEvent.class, e -> e.register(Registries.RECIPE_SERIALIZER, h -> standIns(castle, h)));
        NeoForge.EVENT_BUS.addListener(ServerAboutToStartEvent.class, e -> {
            Progress.reach(castle, Progress.Step.ROOM);
            // or every computer in the house would see it in its list of worlds
            NeoForgeConfig.SERVER.advertiseDedicatedServerToLan.set(false);
            try {
                LOG.info("Wicket: the castle has the game's {} numbers", Numbers.take(castle));
            } catch (final IOException x) {
                throw new UncheckedIOException(x);
            }
        });
        NeoForge.EVENT_BUS.addListener(LevelEvent.CreateSpawnPosition.class, e -> begins(e, plan));
        NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class, e -> {
            final MinecraftServer s = e.getServer();
            stands(s.getGameRules(), s);
            s.overworld().setDayTime(MIDNIGHT);
            // loaded for good, so that they are there when the player comes: a pack may have no spawn chunks (Ksyxis takes them away)
            final ServerLevel l = s.overworld();
            for (int x = -2; x <= 1; x++) for (int z = -2; z <= 1; z++) l.setChunkForced(x, z, true);
            Leaf.open(l, plan.gate());
            s.getPlayerList().setViewDistance(plan.distance());
            try {
                ready(castle, s.getPort());
            } catch (final IOException x) {
                throw new UncheckedIOException(x);
            }
            LOG.info("Wicket: the castle stands, port {}", s.getPort());
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (!(e.getEntity() instanceof ServerPlayer p)) return;
            whole = ++visits == 1;
            see(p, plan);
            intoTheHall(p, plan);
            // nobody sees their hearts or their breath here, and there is a lake
            p.setInvulnerable(true);
        });
        // the options of the game say the player's own distance again: put right before any land is taken away for it
        NeoForge.EVENT_BUS.addListener(ClientInformationUpdatedEvent.class, e -> see(e.getEntity(), plan));
        // nobody punches the way out to pieces, or finds it gone after somebody stepped out on the lake
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, e -> {
            if (!(e.getEntity() instanceof Boat b) || e.getLevel().isClientSide) return;
            b.setInvulnerable(true);
            Mooring.keep(b);
        });
        NeoForge.EVENT_BUS.addListener(EntityTickEvent.Pre.class, e -> {
            if (e.getEntity() instanceof Boat b && !b.level().isClientSide) Mooring.pull(b);
        });
        // nobody sees a bag here, so a mod's gift to a new player would only lie in the hand
        NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Post.class, e -> {
            if (!(e.getEntity() instanceof ServerPlayer p)) return;
            if (!p.getInventory().isEmpty()) p.getInventory().clearContent();
            if (plan.roam() > 0 && plan.away(p.getX(), p.getZ()) > plan.roam()) {
                intoTheHall(p, plan);
                p.displayClientMessage(Component.translatable("wicket.lake.mist"), true);
            }
            if (p.getY() < plan.deep()) {
                intoTheHall(p, plan);
                p.displayClientMessage(Component.translatable("wicket.clouds.mist"), true);
            }
            // where no mist is, the land ends beyond the last hill
            if (p.getY() < p.level().getMinBuildHeight()) intoTheHall(p, plan);
            see(p, plan);
        });
    }

    /**
     * The whole castle, however near the player's own settings draw a world. Whoever comes back from one is sent what the short way in
     * shows, and the rest later; a castle that had to start anew sends all of it at once. Nothing more comes while they stand in the
     * open door: they have only just stepped into a world, and the castle is what lies behind them.
     */
    private static void see(final ServerPlayer p, final Plan plan) {
        if (!whole) whole = p.tickCount >= LAND_FOLLOWS && !Doorway.CASTLE.within(p.getEyePosition());
        final int far = whole ? plan.distance() : Plan.distance(plan.brief().needs());
        if (p.requestedViewDistance() != far) p.updateOptions(farther(p.clientInformation(), far));
    }

    /** The first place that needs the game's numbers: a castle that is quicker than the game waits here. */
    private static void standIns(final Path castle, final RegisterEvent.RegisterHelper<net.minecraft.world.item.crafting.RecipeSerializer<?>> h) {
        Progress.reach(castle, Progress.Step.NAMES);
        try {
            final var game = Numbers.read(castle).get(Registries.RECIPE_SERIALIZER.location());
            for (final String n : JEI_ALONE) {
                final ResourceLocation id = ResourceLocation.fromNamespaceAndPath("jei", n);
                if (game != null && game.containsValue(id) && !BuiltInRegistries.RECIPE_SERIALIZER.containsKey(id)) h.register(id, new ShapedRecipe.Serializer());
            }
        } catch (final IOException x) {
            throw new UncheckedIOException(x);
        }
    }

    private static void ready(final Path castle, final int port) throws IOException {
        final Path part = castle.resolve(READY + ".part");
        Files.writeString(part, String.valueOf(port));
        Files.move(part, castle.resolve(READY), StandardCopyOption.REPLACE_EXISTING);
    }

    /** In the game: the port, once the castle has written it. */
    public static OptionalInt ready(final Path castle) throws IOException {
        final Path f = castle.resolve(READY);
        return Files.exists(f) ? OptionalInt.of(Integer.parseInt(Files.readString(f).trim())) : OptionalInt.empty();
    }

    /** In the game, before a new castle: what the last one wrote doesn't count. */
    public static void notReady(final Path castle) throws IOException {
        Files.deleteIfExists(castle.resolve(READY));
    }

    public static void intoTheHall(final ServerPlayer p, final Plan castle) {
        final Vec3 at = castle.arrives();
        p.teleportTo(p.server.overworld(), at.x, at.y, at.z, 180, 0);
    }

    /** A new castle's players begin in its hall. The game would look for ground in every chunk around. */
    public static void begins(final LevelEvent.CreateSpawnPosition e, final Plan castle) {
        e.getSettings().setSpawn(BlockPos.containing(castle.arrives()), 180);
        e.setCanceled(true);
    }

    /** Rules under which a castle stays as it was built: always night, and nothing grows, burns, melts or moves in. {@code s} may be null. */
    public static void stands(final GameRules rules, final MinecraftServer s) {
        for (final var r : List.of(GameRules.RULE_DAYLIGHT, GameRules.RULE_WEATHER_CYCLE, GameRules.RULE_DOMOBSPAWNING, GameRules.RULE_DOFIRETICK, GameRules.RULE_MOBGRIEFING)) rules.getRule(r).set(false, s);
        rules.getRule(GameRules.RULE_RANDOMTICKING).set(0, s);
    }

    private static ClientInformation farther(final ClientInformation i, final int distance) {
        return new ClientInformation(i.language(), distance, i.chatVisibility(), i.chatColors(), i.modelCustomisation(), i.mainHand(), i.textFilteringEnabled(), i.allowsListing());
    }
}
