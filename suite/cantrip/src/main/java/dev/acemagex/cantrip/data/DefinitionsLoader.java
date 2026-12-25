package dev.acemagex.cantrip.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.Reader;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.LongFunction;
import java.util.stream.Collectors;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

/**
 * Reads every kind's folder ({@code data/<namespace>/cantrip/<kind>/}) on each data load, {@code /reload} included, and
 * hands the resulting {@link Definitions} over. One listener, so the whole set is read together and the fixed-point
 * refusal sees every file (sketch 7). A file that is refused, one that is not JSON too, gets one error line saying why, and
 * what the reader finds odd and lets stand one warning.
 */
public final class DefinitionsLoader extends SimplePreparableReloadListener<DefinitionsLoader.Files> {

    private static final Logger LOG = LogUtils.getLogger();

    /**
     * One load's files, by kind and ID.
     *
     * @param read   their contents
     * @param unread why, for each that could not be read
     */
    record Files(SortedMap<String, SortedMap<ResourceLocation, JsonElement>> read, SortedMap<String, SortedMap<ResourceLocation, String>> unread) { }

    /** The folder under each pack's {@code data/<namespace>/} that holds a kind's files. */
    public static String folder(final String kind) {
        return "cantrip/" + kind;
    }

    private final LongFunction<ReadEnv> env;
    private final Consumer<Definitions> sink;
    /** One count for the whole run: every {@code /reload} makes a new loader, and a count begun again would look like no change. */
    private static final AtomicLong GENERATION = new AtomicLong();

    /**
     * @param env  the read environment for one load, made at apply time from the load's registries; it is given the
     *             load's generation (1, 2, 3, ...), which the definitions carry
     * @param sink takes the definitions of each load
     */
    public DefinitionsLoader(final LongFunction<ReadEnv> env, final Consumer<Definitions> sink) {
        this.env = env;
        this.sink = sink;
    }

    @Override
    protected Files prepare(final ResourceManager resources, final ProfilerFiller profiler) {
        final SortedMap<String, SortedMap<ResourceLocation, JsonElement>> out = new TreeMap<>();
        final SortedMap<String, SortedMap<ResourceLocation, String>> unread = new TreeMap<>();
        final java.util.List<String> folders = new java.util.ArrayList<>(DataReader.KINDS);
        folders.addAll(DataReader.OLD_KINDS.keySet());                                    // looked at so the reader can say they moved
        for (final String kind : folders) {
            final FileToIdConverter files = FileToIdConverter.json(folder(kind));
            final SortedMap<ResourceLocation, JsonElement> m = new TreeMap<>();
            for (final Map.Entry<ResourceLocation, Resource> e : files.listMatchingResources(resources).entrySet()) {
                final ResourceLocation id = files.fileToId(e.getKey());
                if (DataReader.OLD_KINDS.containsKey(kind)) {
                    m.put(id, JsonNull.INSTANCE);                                          // that it is there is all that is told of it
                    continue;
                }
                try (Reader reader = e.getValue().openAsReader()) {
                    m.put(id, JsonParser.parseReader(reader));
                } catch (final Exception ex) {
                    unread.computeIfAbsent(kind, k -> new TreeMap<>()).put(id, "the file could not be read (" + ex + ")");
                }
            }
            out.put(kind, m);
        }
        return new Files(out, unread);
    }

    @Override
    protected void apply(final Files files, final ResourceManager resources, final ProfilerFiller profiler) {
        final DataReader.Result result = DataReader.read(files.read(), files.unread(), env.apply(GENERATION.incrementAndGet()));
        for (final String line : result.log()) {
            LOG.error("Cantrip: {}", line);
        }
        for (final String line : result.reports()) {
            LOG.warn("Cantrip: {}", line);
        }
        final Definitions defs = result.definitions();
        sink.accept(defs);
        LOG.info("Cantrip: loaded {}; {} file(s) refused",
                defs.counts().entrySet().stream().map(e -> e.getValue() + " " + e.getKey()).collect(Collectors.joining(", ")), defs.refused().size());
        Deepest.of(defs).ifPresent(w -> LOG.info("Cantrip: the deepest weakness these files can reach: {}", w));
    }
}
