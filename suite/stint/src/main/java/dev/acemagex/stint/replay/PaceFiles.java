package dev.acemagex.stint.replay;

import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import dev.acemagex.stint.data.Readers;
import java.io.IOException;
import java.io.Reader;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

/** The pace files the running server knows, read on each data load. Internal. */
public final class PaceFiles extends SimplePreparableReloadListener<Map<ResourceLocation, Pace>> {

    public static final String FOLDER = "stint/pace";
    private static final Logger LOG = LogUtils.getLogger();
    private static volatile List<Pace> known = List.of();

    /** How fast a craft's steps of this type are done. */
    static Pace of(final ResourceLocation step, final ResourceLocation sequence) {
        return among(known, step, sequence);
    }

    /** The first that names the craft, else the first for the step type alone, else the plain one. */
    static Pace among(final Collection<Pace> files, final ResourceLocation step, final ResourceLocation sequence) {
        final List<Pace> fit = files.stream().filter(p -> p.step().equals(step)).toList();
        return fit.stream().filter(p -> p.sequence().equals(Optional.of(sequence))).findFirst()
                .or(() -> fit.stream().filter(p -> p.sequence().isEmpty()).findFirst()).orElseGet(() -> Pace.plain(step));
    }

    @Override
    protected Map<ResourceLocation, Pace> prepare(final ResourceManager resources, final ProfilerFiller profiler) {
        final FileToIdConverter files = FileToIdConverter.json(FOLDER);
        final Map<ResourceLocation, Pace> out = new TreeMap<>();
        for (final Map.Entry<ResourceLocation, Resource> e : files.listMatchingResources(resources).entrySet()) {
            final ResourceLocation id = files.fileToId(e.getKey());
            if (Readers.stintTestFile(id) && !Readers.stintTestFiles) continue;
            try (Reader r = e.getValue().openAsReader()) {
                out.put(id, Pace.read(JsonParser.parseReader(r)));
            } catch (final IOException | RuntimeException ex) {
                LOG.error("Stint: refused pace {}: {}", id, ex.getMessage());
            }
        }
        return out;
    }

    @Override
    protected void apply(final Map<ResourceLocation, Pace> read, final ResourceManager resources, final ProfilerFiller profiler) {
        known = List.copyOf(read.values());
        LOG.info("Stint: {} pace file(s) loaded", read.size());
    }
}
