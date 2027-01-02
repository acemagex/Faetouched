package dev.acemagex.wicket.client.newworld;

import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.client.Apart;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executor;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.commands.Commands;
import net.minecraft.server.WorldLoader;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldGenSettings;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.resource.ResourcePackLoader;
import org.slf4j.Logger;

/**
 * All of the game's data, read as for its own page for a new world, while the castle goes on. The game stands still for it; here
 * it is read on a thread of Wicket's ({@link Apart}). With that switched off the reading runs behind too, and what mods do with the
 * data is done on the game's own thread in pieces, some for each picture. One piece may be long: all the recipes are one.
 *
 * <p>Many mods keep the data they read last once for the whole game. So no world may be open while this runs.
 */
final class Reading {

    private static final Logger LOG = LogUtils.getLogger();
    /** So much of a picture's time the pieces may take. One that is longer by itself is still done whole. */
    private static final long SHARE_NS = 3_000_000;

    private record Kept(WorldGenSettings settings, WorldDataConfiguration packs) {
    }

    private final Queue<Runnable> pieces = new ConcurrentLinkedQueue<>();
    private final CompletableFuture<WorldCreationContext> data;
    private volatile boolean gone;
    private long longest;

    Reading(final Minecraft mc) {
        data = Apart.isOn() ? Apart.read(() -> read(mc, r -> Apart.steps().execute(() -> { if (!gone) r.run(); })))
            : CompletableFuture.supplyAsync(() -> read(mc, pieces::add), Util.backgroundExecutor()).thenCompose(f -> f);
    }

    private static CompletableFuture<WorldCreationContext> read(final Minecraft mc, final Executor steps) {
        final PackRepository packs = new PackRepository(new ServerPacksSource(mc.directoryValidator()));
        ResourcePackLoader.populatePackRepository(packs, PackType.SERVER_DATA, false);
        final var how = new WorldLoader.InitConfig(new WorldLoader.PackConfig(packs, WorldDataConfiguration.DEFAULT, false, true), Commands.CommandSelection.INTEGRATED, 2);
        return WorldLoader.load(how, c -> new WorldLoader.DataLoadOutput<>(
            new Kept(new WorldGenSettings(WorldOptions.defaultWithRandomSeed(), WorldPresets.createNormalWorldDimensions(c.datapackWorldgen())), c.dataConfiguration()),
            c.datapackDimensions()), (files, resources, layers, kept) -> {
                files.close();
                return new WorldCreationContext(kept.settings(), layers, resources, kept.packs());
            }, Util.backgroundExecutor(), steps);
    }

    /** Before each picture. */
    void step() {
        final long from = System.nanoTime();
        for (Runnable r; System.nanoTime() - from < SHARE_NS && (r = pieces.poll()) != null; ) {
            final long at = System.nanoTime();
            try {
                r.run();
            } catch (final Exception e) {
                // the game's own loop goes on too
                LOG.error("Wicket: a piece of the reading failed", e);
            }
            longest = Math.max(longest, System.nanoTime() - at);
        }
    }

    /** Nobody waits for it any more: no step of it is begun from here on. */
    void giveUp() {
        gone = true;
    }

    boolean done() {
        return data.isDone();
    }

    /** Once it is done. Throws what went wrong. */
    WorldCreationContext get() {
        return data.join();
    }

    /** The longest that a picture had to wait for one piece. */
    long longestMs() {
        return longest / 1_000_000;
    }
}
