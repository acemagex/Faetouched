package lobbydoor;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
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
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The lobby's own server, a bare one of tools/headless-test.js: a stone room with a doorway in its back wall. The castle is the author's. */
final class LobbyRoom {
    private static final Logger LOG = LoggerFactory.getLogger("LOBBYROOM");
    /** The same number as in Door, which a server can't load. */
    private static final int F = 101;

    private LobbyRoom() {}

    static void listen(IEventBus bus) {
        // JEI registers two kinds of recipes in the game alone; a stand-in keeps their numbers
        if (LobbyDoor.pack()) bus.addListener(EventPriority.LOWEST, (RegisterEvent e) -> e.register(Registries.RECIPE_SERIALIZER, h -> {
            for (String n : new String[] {"jei_shaped", "jei_smelting"}) {
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath("jei", n);
                if (!BuiltInRegistries.RECIPE_SERIALIZER.containsKey(id)) h.register(id, new ShapedRecipe.Serializer());
            }
        }));
        // the test client has an offline name, and headless-test.js binds this server to 127.0.0.1
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent e) -> {
            e.getServer().setUsesAuthentication(false);
            try { if (LobbyDoor.pack()) Numbers.take(); } catch (Exception x) { throw new IllegalStateException("NUMBERS NOT TAKEN", x); }
        });
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> {
            MinecraftServer s = e.getServer();
            s.getPlayerList().setUsingWhiteList(false);
            GameRules g = s.getGameRules();
            g.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, s);
            g.getRule(GameRules.RULE_DAYLIGHT).set(false, s);
            g.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, s);
            build(s.overworld());
            try {
                Files.writeString(LobbyDoor.shared("pid.txt"), String.valueOf(ProcessHandle.current().pid()));
                Path p = LobbyDoor.shared("port.part");
                Files.writeString(p, String.valueOf(s.getPort()));
                Files.move(p, LobbyDoor.shared("port.txt"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException x) { throw new IllegalStateException(x); }
            LOG.info("LOBBY READY port {}", s.getPort());
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> { if (e.getEntity() instanceof ServerPlayer p) p.teleportTo(p.server.overworld(), 0, F, 6, 180, 0); });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            int t = e.getServer().getTickCount();
            if (t % 20 == 0 && Files.exists(LobbyDoor.shared("stop.txt"))) LOG.info("LOBBY OVER");
            Runtime r = Runtime.getRuntime();
            if (t % 200 == 0) LOG.info("LOBBY TICK {} players {} heap {} MB", t, e.getServer().getPlayerCount(), (r.totalMemory() - r.freeMemory()) >> 20);
        });
        // the trial's player is put somewhere by the server, never by the client
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(Commands.literal("lobbyspot")
                .then(Commands.argument("x", DoubleArgumentType.doubleArg(-4, 4)).then(Commands.argument("z", DoubleArgumentType.doubleArg(0, 9))
                        .then(Commands.argument("yaw", DoubleArgumentType.doubleArg()).then(Commands.argument("pitch", DoubleArgumentType.doubleArg(-90, 90)).executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            p.teleportTo(p.serverLevel(), DoubleArgumentType.getDouble(c, "x"), F, DoubleArgumentType.getDouble(c, "z"), (float) DoubleArgumentType.getDouble(c, "yaw"), (float) DoubleArgumentType.getDouble(c, "pitch"));
                            return 1;
                        })))))));
    }

    private static void build(ServerLevel l) {
        // without this the room never reached the player with the whole pack (Wicket's trial, 2026-12-30)
        for (int x = -2; x <= 1; x++) for (int z = -2; z <= 1; z++) l.setChunkForced(x, z, true);
        fill(l, -5, F - 1, -2, 4, F + 5, 10, Blocks.STONE_BRICKS);
        fill(l, -4, F, 1, 3, F + 4, 9, Blocks.AIR);
        fill(l, -4, F - 1, 1, 3, F - 1, 9, Blocks.DEEPSLATE_TILES);
        fill(l, -4, F + 5, 1, 3, F + 5, 9, Blocks.SPRUCE_PLANKS);
        fill(l, -2, F, 0, 1, F + 3, 0, Blocks.AMETHYST_BLOCK);
        fill(l, -1, F, 0, 0, F + 2, 0, Blocks.AIR);
        fill(l, -1, F - 1, 0, 0, F - 1, 0, Blocks.DEEPSLATE_TILES);
        fill(l, -1, F, -1, 0, F + 2, -1, Blocks.BLACK_CONCRETE);
        for (int x : new int[] {-4, 3}) for (int z : new int[] {1, 5, 9}) l.setBlock(new BlockPos(x, F + 4, z), Blocks.SEA_LANTERN.defaultBlockState(), 3);
    }

    private static void fill(ServerLevel l, int x, int y, int z, int u, int v, int w, Block b) { for (BlockPos p : BlockPos.betweenClosed(x, y, z, u, v, w)) l.setBlock(p, b.defaultBlockState(), 2); }
}
