package dev.acemagex.knack.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.Reader;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.fml.LogicalSide;
import org.slf4j.Logger;

/**
 * Reads both folders on each data load ({@code /reload} included), knack files first and then tool types (one listener,
 * so the order is certain), and hands the server's set over. A file that fails, one that is not JSON too, is refused
 * whole with one log line naming it, and kept in the set for {@code /knack list}; the rest load.
 */
public final class DefinitionsLoader extends SimplePreparableReloadListener<DefinitionsLoader.Files> {

    private static final Logger LOG = LogUtils.getLogger();

    /** The raw files of one load, and the refusals of those that could not be read, as {@link KnackSet#refused} keeps them. */
    public record Files(Map<ResourceLocation, JsonElement> knacks, Map<ResourceLocation, JsonElement> toolTypes, Map<String, String> unread) { }

    private final Definitions definitions;
    private final Function<LogicalSide, ReadEnv> env;
    private final Runnable afterLoad;

    /**
     * @param env the read environment for this load (made at apply time, from the load's registries)
     * @param afterLoad run after the server's set is replaced (the definitions channel's size check)
     */
    public DefinitionsLoader(final Definitions definitions, final Function<LogicalSide, ReadEnv> env, final Runnable afterLoad) {
        this.definitions = definitions;
        this.env = env;
        this.afterLoad = afterLoad;
    }

    @Override
    protected Files prepare(final ResourceManager resources, final ProfilerFiller profiler) {
        final Map<String, String> unread = new TreeMap<>();
        return new Files(scan(resources, KnackReader.FOLDER, "knack ", unread), scan(resources, ToolTypeReader.FOLDER, "tool type ", unread), unread);
    }

    private static Map<ResourceLocation, JsonElement> scan(final ResourceManager resources, final String folder, final String kind,
            final Map<String, String> unread) {
        final FileToIdConverter files = FileToIdConverter.json(folder);
        final Map<ResourceLocation, JsonElement> out = new TreeMap<>();
        for (final Map.Entry<ResourceLocation, Resource> e : files.listMatchingResources(resources).entrySet()) {
            final ResourceLocation id = files.fileToId(e.getKey());
            try (Reader reader = e.getValue().openAsReader()) {
                out.put(id, JsonParser.parseReader(reader));
            } catch (final Exception ex) {
                unread.put(kind + id, kind + id + ": the file could not be read (" + ex + ")");
            }
        }
        return out;
    }

    @Override
    protected void apply(final Files files, final ResourceManager resources, final ProfilerFiller profiler) {
        final KnackSet set = Definitions.readAll(files.knacks(), files.toolTypes(), files.unread(), env.apply(LogicalSide.SERVER), m -> {
            if (m.startsWith("refused ")) LOG.error("Knack: {}", m);
            else LOG.warn("Knack: {}", m);
        });
        definitions.set(LogicalSide.SERVER, set);
        LOG.info("Knack: {} knack(s) and {} tool type(s) loaded, {} file(s) refused", set.knacks().size(), set.toolTypes().size(), set.refused().size());
        afterLoad.run();
    }
}
