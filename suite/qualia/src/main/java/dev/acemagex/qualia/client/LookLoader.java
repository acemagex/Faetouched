package dev.acemagex.qualia.client;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.qualia.look.LookFile;
import dev.acemagex.qualia.look.LookReader;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

/**
 * Reads {@code assets/<namespace>/qualia/look/*.json} at every resource reload, for its form only (suite/qualia/docs/look-tints.md):
 * no definitions or server registries exist at the first reload. Only the JSON of a file whose form passes is
 * kept; the client binds it to the definitions later, and only the bound result is ever planned with.
 */
final class LookLoader extends SimpleJsonResourceReloadListener {

    private static final Logger LOG = LogUtils.getLogger();

    LookLoader() {
        super(new Gson(), LookReader.FOLDER);
    }

    @Override
    protected void apply(final Map<ResourceLocation, JsonElement> found, final ResourceManager manager, final ProfilerFiller profiler) {
        final Map<ResourceLocation, JsonElement> accepted = new TreeMap<>();
        final Map<ResourceLocation, String> refused = new TreeMap<>();
        for (final Map.Entry<ResourceLocation, JsonElement> e : found.entrySet()) {
            final DataResult<LookFile> form = LookReader.read(e.getKey(), e.getValue(), null);
            if (form.error().isPresent()) {
                refused.put(e.getKey(), form.error().get().message());
                LOG.warn("Qualia: the look file is left out: {}", form.error().get().message());
            } else {
                accepted.put(e.getKey(), e.getValue());
            }
        }
        ClientLook.setResources(accepted, refused);
        LOG.info("Qualia: {} look files read, {} refused", accepted.size(), refused.size());
    }
}
