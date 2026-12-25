package dev.acemagex.stint.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

/**
 * Reads both folders on each data load ({@code /reload} included), sequences first, then target files, and hands the
 * server's set over. A file that fails, one that is not JSON too, is refused with one log line naming it; the rest load.
 */
public final class StintLoader extends SimplePreparableReloadListener<StintLoader.Files> {

    private static final Logger LOG = LogUtils.getLogger();

    /** The raw files of one load, and a message for each that could not be read, as {@link StintData#refused} keeps them. */
    public record Files(Map<ResourceLocation, JsonElement> targets, Map<ResourceLocation, JsonElement> sequences, List<String> unread) { }

    private final Supplier<Readers.Env> env;
    private final Consumer<StintData> sink;

    public StintLoader(final Supplier<Readers.Env> env, final Consumer<StintData> sink) {
        this.env = env;
        this.sink = sink;
    }

    @Override
    protected Files prepare(final ResourceManager resources, final ProfilerFiller profiler) {
        final List<String> unread = new ArrayList<>();
        final Map<ResourceLocation, JsonElement> sequences = scan(resources, Readers.SEQUENCE_FOLDER, "sequence ", unread);
        return new Files(scan(resources, Readers.TARGET_FOLDER, "target ", unread), sequences, unread);
    }

    private static Map<ResourceLocation, JsonElement> scan(final ResourceManager resources, final String folder, final String kind,
                                                               final List<String> unread) {
        final FileToIdConverter files = FileToIdConverter.json(folder);
        final Map<ResourceLocation, JsonElement> out = new TreeMap<>();
        for (final Map.Entry<ResourceLocation, Resource> e : files.listMatchingResources(resources).entrySet()) {
            final ResourceLocation id = files.fileToId(e.getKey());
            // 0.7.0: Stint's own test files (in its jar) are left out unread without the test switch
            if (Readers.stintTestFile(id) && !Readers.stintTestFiles) continue;
            try (Reader reader = e.getValue().openAsReader()) {
                out.put(id, JsonParser.parseReader(reader));
            } catch (final Exception ex) {
                unread.add(kind + id + ": the file could not be read (" + ex + ")");
            }
        }
        return out;
    }

    /** Reads both folders now and applies them (the test command's stand-in for a /reload, which would cut off the test world's runner). */
    public void loadNow(final ResourceManager resources) {
        apply(prepare(resources, net.minecraft.util.profiling.InactiveProfiler.INSTANCE), resources, net.minecraft.util.profiling.InactiveProfiler.INSTANCE);
    }

    @Override
    protected void apply(final Files files, final ResourceManager resources, final ProfilerFiller profiler) {
        final StintData data = StintData.readAll(files.targets(), files.sequences(), files.unread(), env.get(), LOG::error);
        data.deprecated().forEach(m -> LOG.warn("Stint: {}", m));
        sink.accept(data);
        LOG.info("Stint: {} target file(s) and {} sequence(s) loaded, {} file(s) refused", data.targets().size(), data.sequences().size(), data.refused().size());
    }
}
