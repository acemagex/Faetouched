package dev.acemagex.wicket.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.client.door.Beyond;
import dev.acemagex.wicket.client.flight.Air;
import dev.acemagex.wicket.flight.Plan;
import dev.acemagex.wicket.room.Building;
import dev.acemagex.wicket.room.Room;
import dev.acemagex.wicket.room.Walk;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.slf4j.Logger;

/**
 * The castle to build on: {@code /wicket castle edit} makes an ordinary creative world of it, or opens the one made before, and
 * {@code /wicket castle save} in there makes it the player's castle from the next start on. Both are the game's own commands and
 * no server's, since they are about files on this computer.
 */
final class Works {

    private static final Logger LOG = LogUtils.getLogger();
    /** The world's folder among the player's worlds. A castle with a name has one of its own. */
    private static final String FOLDER = "wickets_castle";
    /** The castle of which a world was just made, as long as nobody has stood in it yet. */
    private static volatile Plan made;
    /** Whose world has its castle's sky. */
    private static volatile MinecraftServer seen;
    /** Where the player asked for the castle while something was still read or open behind its door. */
    private static Level asked;

    private Works() {
    }

    /**
     * @param door what lies behind the castle's door
     * @param anew ends the castle that rests meanwhile: it holds the land as it was
     */
    static void listen(final Beyond door, final Runnable anew) {
        Doorkeeper.listen(Works::isOne);
        NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class, e -> {
            if (!WicketConfig.on()) return;
            e.getDispatcher().register(Commands.literal("wicket").then(Commands.literal("castle")
                    .then(Commands.literal("edit").executes(c -> {
                        // once the command is through: it ends the world it was typed in
                        Minecraft.getInstance().tell(() -> edit(door));
                        return 1;
                    }))
                    .then(Commands.literal("save").executes(c -> save(anew)))));
        });
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            if (asked == null) return;
            final Minecraft mc = Minecraft.getInstance();
            // they may have gone elsewhere meanwhile
            if (mc.level != asked) asked = null;
            else if (door.closed()) {
                asked = null;
                mc.tell(Works::edit);
            }
        });
        // from the list of worlds it opens without asking anybody
        NeoForge.EVENT_BUS.addListener(ServerAboutToStartEvent.class, e -> {
            if (!isOne(e.getServer())) return;
            try {
                Building.opened(e.getServer().getWorldPath(LevelResource.ROOT), ModList.get()::isLoaded);
            } catch (final IOException | IllegalArgumentException x) {
                LOG.error("Wicket: nobody knows whether all of this castle's mods are here", x);
            }
            try {
                final Path world = e.getServer().getWorldPath(LevelResource.ROOT);
                final Plan castle = Building.plan(world);
                Air.build(castle, Vault.ofTheBuilder(castle, world));
                seen = e.getServer();
            } catch (final IOException | IllegalArgumentException x) {
                LOG.error("Wicket: the castle doesn't say what its sky is like", x);
            }
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> {
            // not by its files: they may be gone by now
            if (e.getServer() != seen) return;
            seen = null;
            Air.builtOn();
            Vault.builtOn();
        });
        NeoForge.EVENT_BUS.addListener(LevelEvent.CreateSpawnPosition.class, e -> {
            final MinecraftServer s = e.getLevel().getServer();
            if (made != null && s != null && isOne(s)) Room.begins(e, made);
        });
        // the game looks for the highest ground near the place to begin at: the roof
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (made == null || !(e.getEntity() instanceof ServerPlayer p) || !isOne(p.server)) return;
            Room.intoTheHall(p, made);
            made = null;
        });
    }

    /** Whether a world was made from the castle's file. */
    private static boolean isOne(final MinecraftServer s) {
        return Files.isRegularFile(s.getWorldPath(LevelResource.ROOT).resolve(Building.PLAN));
    }

    /**
     * Whatever was chosen at the door goes first. The game reads a world within one call, and the castle's ticks and commands go on in it:
     * another one opened from in there would get in its way. And the one behind the door may be this very world.
     */
    private static void edit(final Beyond door) {
        door.cancel();
        if (door.closed()) edit();
        else asked = Minecraft.getInstance().level;
    }

    private static void edit() {
        final Minecraft mc = Minecraft.getInstance();
        final String wanted = WicketConfig.WHICH.get(), folder = wanted.isEmpty() ? FOLDER : FOLDER + "_" + wanted;
        final Path world = mc.getLevelSource().getLevelPath(folder);
        Plan castle = null;
        final boolean there = Stream.of(LevelResource.LEVEL_DATA_FILE, LevelResource.OLD_LEVEL_DATA_FILE).anyMatch(r -> Files.isRegularFile(world.resolve(r.getId())));
        try {
            if (!there) {
                // a folder without these files is no world to the game: it neither opens nor lists it
                final Path left = Building.aside(world);
                if (left != null) LOG.warn("Wicket: {} holds no world that the game could open. It is kept as {}", world, left.getFileName());
                castle = Building.putToBuild(mc.gameDirectory.toPath(), wanted, ModList.get()::isLoaded, world);
            } else if (Files.exists(world.resolve(Building.PLAN))) Building.opens(world, ModList.get()::isLoaded);
        } catch (final IOException | IllegalArgumentException x) {
            LOG.error("Wicket: the castle can't be built on", x);
            say(Component.translatable(there ? "wicket.works.not_opened" : "wicket.works.not_made", String.valueOf(x.getMessage())).withStyle(ChatFormatting.RED));
            return;
        }
        if (mc.level != null) {
            mc.level.disconnect();
            // the game's own words, but not its own page: that one leads back into the castle, and this goes on to another world
            mc.disconnect(new GenericMessageScreen(Component.literal(I18n.get("menu.savingLevel"))));
        }
        if (there) {
            mc.createWorldOpenFlows().openWorld(folder, () -> mc.setScreen(new TitleScreen()));
            return;
        }
        made = castle;
        final GameRules rules = new GameRules();
        Room.stands(rules, null);
        final LevelSettings settings = new LevelSettings(Component.translatable("wicket.works.name").getString() + (wanted.isEmpty() ? "" : " (" + wanted + ")"), GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(folder, settings, new WorldOptions(0, false, false), Works::nothing, new TitleScreen());
    }

    /** An empty world about the castle, as in the castle's own server. */
    private static WorldDimensions nothing(final RegistryAccess r) {
        final Holder<Biome> none = r.registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.THE_VOID);
        final FlatLevelGeneratorSettings flat = new FlatLevelGeneratorSettings(Optional.of(HolderSet.direct()), none, List.of())
                .withBiomeAndLayers(List.of(new FlatLayerInfo(1, Blocks.AIR)), Optional.of(HolderSet.direct()), none);
        return WorldPresets.createNormalWorldDimensions(r).replaceOverworldGenerator(r, new FlatLevelSource(flat));
    }

    private static int save(final Runnable anew) {
        final Minecraft mc = Minecraft.getInstance();
        final IntegratedServer s = mc.getSingleplayerServer();
        if (s == null || !isOne(s) || mc.level == null || mc.level.dimension() != Level.OVERWORLD) {
            say(Component.translatable("wicket.works.not_here").withStyle(ChatFormatting.RED));
            return 0;
        }
        final Path game = mc.gameDirectory.toPath();
        s.execute(() -> {
            Component answer;
            String kept = "";
            boolean done = false, leads = true;
            Path work = null;
            try {
                Doorkeeper.mend(s.overworld());
                s.saveEverything(true, true, true);
                work = Files.createTempDirectory("wicket-castle");
                final Building.Saved saved = Building.save(game, s.getWorldPath(LevelResource.ROOT), ModList.get()::isLoaded, work);
                answer = Component.translatable("wicket.works.saved", saved.chunks(), saved.file());
                kept = saved.kept();
                done = true;
                LOG.info("Wicket: the castle is saved in {}, {} chunks, {} KB", saved.file(), saved.chunks(), Files.size(game.resolve(saved.file())) / 1024);
                leads = Walk.leadsToTheDoor(s.overworld(), Building.plan(s.getWorldPath(LevelResource.ROOT)).arrives());
            } catch (final IOException | RuntimeException x) {
                LOG.error("Wicket: the castle could not be saved, and the last one is as it was", x);
                answer = Component.translatable("wicket.works.not_saved", String.valueOf(x.getMessage())).withStyle(ChatFormatting.RED);
            } finally {
                if (work != null) Building.sweep(work);
            }
            final Component said = answer;
            final String beside = kept;
            final boolean written = done, warns = !leads;
            mc.execute(() -> {
                if (written) anew.run();
                say(said);
                if (!beside.isEmpty()) say(Component.translatable("wicket.works.kept", beside).withStyle(ChatFormatting.GOLD));
                if (warns) say(Component.translatable("wicket.works.no_way").withStyle(ChatFormatting.GOLD));
            });
        });
        return 1;
    }

    private static void say(final Component words) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.sendSystemMessage(words);
    }
}
