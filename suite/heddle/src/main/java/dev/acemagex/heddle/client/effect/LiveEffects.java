package dev.acemagex.heddle.client.effect;

import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.effect.LiveFolder;
import dev.acemagex.heddle.effect.SpellFile;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Looks at the effect files on disk four times a second, on a thread of its own, while somebody is making effects, and
 * lays what it finds over what the resource packs gave. Internal.
 */
public final class LiveEffects {

    private static final Logger LOG = LogUtils.getLogger();
    private static final long EVERY_MS = 250;

    private final Consumer<LiveFolder.Change> changed;
    private final Map<ResourceLocation, Optional<JsonElement>> effects = new HashMap<>();
    private final Map<ResourceLocation, Optional<JsonElement>> layers = new HashMap<>();
    private final Map<ResourceLocation, Optional<DataResult<SpellFile>>> spells = new HashMap<>();
    private final Function<CompoundTag, DataResult<SpellFile>> project;
    private @Nullable ScheduledExecutorService looking;

    /**
     * @param project reads a spell file's project, on the client thread
     * @param changed told on the client thread, once what changed is laid over
     */
    public LiveEffects(final Function<CompoundTag, DataResult<SpellFile>> project, final Consumer<LiveFolder.Change> changed) {
        this.project = project;
        this.changed = changed;
    }

    public boolean on() {
        return looking != null;
    }

    public void start(final List<Path> roots) {
        if (looking != null) return;
        if (!effects.isEmpty() || !layers.isEmpty() || !spells.isEmpty()) {   // from the last time it was on: files may have gone since
            clear();
            changed.accept(new LiveFolder.Change(Map.of(), Map.of(), Map.of(), Map.of()));
        }
        final List<LiveFolder> folders = new ArrayList<>();
        for (final Path r : roots) folders.add(new LiveFolder(r));
        looking = Executors.newSingleThreadScheduledExecutor(r -> {
            final Thread t = new Thread(r, "Heddle effect files");
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY);
            return t;
        });
        final ScheduledExecutorService mine = looking;
        looking.scheduleWithFixedDelay(() -> folders.forEach(f -> look(f, mine)), 0, EVERY_MS, TimeUnit.MILLISECONDS);
        LOG.info("Heddle: effect files are read live from {}", roots);
    }

    public void stop() {
        if (looking == null) return;
        looking.shutdownNow();
        looking = null;
    }

    private void look(final LiveFolder folder, final ScheduledExecutorService mine) {
        try {
            final LiveFolder.Change c = folder.look();
            if (c.none()) return;
            Minecraft.getInstance().execute(() -> {
                if (looking != mine) return;
                effects.putAll(c.effects());
                layers.putAll(c.layers());
                c.spells().forEach((id, p) -> spells.put(id, p.map(project)));
                changed.accept(c);
            });
        } catch (final IOException | RuntimeException e) {
            LOG.warn("Heddle: looking at the effect files failed; tried again", e);   // an exception would end the looking for good
        }
    }

    /** After a resource reload the packs have what was on disk. While the files are looked at, what was laid over stays: it is what is there. */
    public void reloaded() {
        if (!on()) clear();
    }

    private void clear() {
        effects.clear();
        layers.clear();
        spells.clear();
    }

    public Map<ResourceLocation, JsonElement> effectsOver(final Map<ResourceLocation, JsonElement> packs) {
        return over(packs, effects);
    }

    public Map<ResourceLocation, JsonElement> layersOver(final Map<ResourceLocation, JsonElement> packs) {
        return over(packs, layers);
    }

    public Map<ResourceLocation, DataResult<SpellFile>> spellsOver(final Map<ResourceLocation, DataResult<SpellFile>> packs) {
        return over(packs, spells);
    }

    private static <T> Map<ResourceLocation, T> over(final Map<ResourceLocation, T> packs, final Map<ResourceLocation, Optional<T>> live) {
        final Map<ResourceLocation, T> out = new HashMap<>(packs);
        live.forEach((id, read) -> {
            if (read.isPresent()) out.put(id, read.get());
            else out.remove(id);
        });
        return out;
    }
}
