package dev.acemagex.haftandhelm.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.Reader;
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

/** Reads the seven folders at each data load, {@code /reload} included. One bad file costs that file and one line in the log. */
public final class CatalogLoader extends SimplePreparableReloadListener<Catalog.Files> {

    private static final Logger LOG = LogUtils.getLogger();

    private final Supplier<ReadEnv> env;
    private final Consumer<Catalog> done;

    /** @param env made when the files are read, from this load's registries */
    public CatalogLoader(final Supplier<ReadEnv> env, final Consumer<Catalog> done) {
        this.env = env;
        this.done = done;
    }

    @Override
    protected Catalog.Files prepare(final ResourceManager resources, final ProfilerFiller profiler) {
        final Map<String, String> unread = new TreeMap<>();
        return new Catalog.Files(scan(resources, "part", unread), scan(resources, "tool", unread), scan(resources, "piece", unread),
                scan(resources, "trait", unread), scan(resources, "build", unread), scan(resources, "mend", unread), scan(resources, "cause", unread), unread);
    }

    private static Map<ResourceLocation, JsonElement> scan(final ResourceManager resources, final String kind, final Map<String, String> unread) {
        final FileToIdConverter files = FileToIdConverter.json("haftandhelm/" + kind);
        final Map<ResourceLocation, JsonElement> out = new TreeMap<>();
        for (final Map.Entry<ResourceLocation, Resource> e : files.listMatchingResources(resources).entrySet()) {
            try (Reader reader = e.getValue().openAsReader()) {
                out.put(files.fileToId(e.getKey()), JsonParser.parseReader(reader));
            } catch (final IOException | RuntimeException x) {
                unread.put(kind + " " + files.fileToId(e.getKey()), "it is no JSON (" + x.getMessage() + ")");
            }
        }
        return out;
    }

    @Override
    protected void apply(final Catalog.Files files, final ResourceManager resources, final ProfilerFiller profiler) {
        final Catalog catalog = Catalog.read(files, env.get(), line -> {
            if (line.startsWith("refused ")) LOG.error("Haft and Helm: {}", line);
            else LOG.warn("Haft and Helm: {}", line);
        });
        done.accept(catalog);
        LOG.info("Haft and Helm: {} part(s), {} tool(s), {} piece(s), {} trait(s), {} build(s), {} mend(s) and {} cause file(s) read, {} refused", catalog.parts().size(),
                catalog.tools().size(), catalog.pieces().size(), catalog.traits().size(), catalog.builds().size(), catalog.mends().size(), catalog.causes(), catalog.refused().size());
    }
}
