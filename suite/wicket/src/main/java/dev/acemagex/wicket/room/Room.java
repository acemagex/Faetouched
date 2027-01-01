package dev.acemagex.wicket.room;

import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.doorway.Frame;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.OptionalInt;
import dev.acemagex.wicket.start.Progress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.NeoForgeConfig;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.slf4j.Logger;

/** The castle's own server: for now one plain room, built anew at every start. Nothing here runs in a game or on another server. */
public final class Room {

    private static final Logger LOG = LogUtils.getLogger();
    private static final String READY = "ready.txt";
    /** The height the player stands at. */
    private static final int FLOOR = 101;
    /** Kinds of recipes that JEI registers in the game alone, though the game numbers them like any other. */
    private static final String[] JEI_ALONE = {"jei_shaped", "jei_smelting"};

    private Room() {
    }

    public static void listen(final IEventBus modBus, final Path castle) {
        Progress.reach(castle, Progress.Step.MODS);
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
        NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class, e -> {
            final MinecraftServer s = e.getServer();
            s.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, s);
            s.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, s);
            build(s.overworld());
            try {
                ready(castle, s.getPort());
            } catch (final IOException x) {
                throw new UncheckedIOException(x);
            }
            LOG.info("Wicket: the castle stands, port {}", s.getPort());
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (!(e.getEntity() instanceof ServerPlayer p)) return;
            p.teleportTo(p.server.overworld(), 0.5, FLOOR, 4.5, 180, 0);
            p.displayClientMessage(Component.translatable("wicket.castle.way_back"), true);
        });
        // nobody sees a bag here, so a mod's gift to a new player would only lie in the hand
        NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Post.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p && !p.getInventory().isEmpty()) p.getInventory().clearContent();
        });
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

    private static void build(final ServerLevel l) {
        // loaded for good, so that they are there when the player comes: a pack may have no spawn chunks (Ksyxis takes them away)
        for (int x = -2; x <= 1; x++) for (int z = -2; z <= 1; z++) l.setChunkForced(x, z, true);
        fill(l, -5, FLOOR - 1, -1, 5, FLOOR + 5, 10, Blocks.STONE_BRICKS);
        fill(l, -4, FLOOR, 0, 4, FLOOR + 4, 9, Blocks.AIR);
        fill(l, -4, FLOOR - 1, 0, 4, FLOOR - 1, 9, Blocks.DEEPSLATE_TILES);
        fill(l, -4, FLOOR + 5, 0, 4, FLOOR + 5, 9, Blocks.SPRUCE_PLANKS);
        for (final int x : new int[] {-4, 4}) for (final int z : new int[] {0, 4, 9}) fill(l, x, FLOOR + 4, z, x, FLOOR + 4, z, Blocks.SEA_LANTERN);
        Frame.build(l);
    }

    private static void fill(final ServerLevel l, final int x, final int y, final int z, final int u, final int v, final int w, final Block b) {
        for (final BlockPos p : BlockPos.betweenClosed(x, y, z, u, v, w)) l.setBlock(p, b.defaultBlockState(), Block.UPDATE_CLIENTS);
    }
}
