package dev.acemagex.trellis.core.world;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import dev.acemagex.trellis.Trellis;
import dev.acemagex.trellis.core.data.TrellisReaders;
import dev.acemagex.trellis.core.rules.GardenData;
import java.io.Reader;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;

/**
 * Reads Trellis's six kinds from {@code data/<namespace>/trellis/<kind>/<path>.json} on each data load, through the plain
 * readers of {@code core.data}, and keeps the result for the sessions begun after it. A refused file is logged and left
 * out; a warning is logged.
 */
public final class TrellisData extends SimplePreparableReloadListener<TrellisReaders.Files> {

    private static final Logger LOG = LogUtils.getLogger();
    /** The namespace of the data Trellis's jar carries for its tests: the contract's starting data, read only with -Dtrellis.test=true. */
    public static final String TEST_NAMESPACE = "trellis_test";
    /** Beside it, the server rows' own: species that grow in a second, so a row plays a whole garden. */
    public static final String QUICK_NAMESPACE = "trellis_test_quick";
    private static volatile GardenData data = GardenData.EMPTY;

    public static GardenData get() {
        return data;
    }

    /** The rows' only: other data in place of what was read, as after a broken reload; gives back what was there. */
    public static GardenData swapForTest(final GardenData other) {
        final GardenData was = data;
        if (Trellis.TEST) data = other;
        return was;
    }

    @Override
    protected TrellisReaders.Files prepare(final ResourceManager rm, final ProfilerFiller profiler) {
        final TrellisReaders.Files f = TrellisReaders.Files.empty();
        final Map<ResourceLocation, Resource> found = new TreeMap<>(rm.listResources("trellis", rl -> rl.getPath().endsWith(".json")));
        for (final Map.Entry<ResourceLocation, Resource> e : found.entrySet()) {
            final String path = e.getKey().getPath();   // trellis/<kind>/<name>.json
            final int slash = path.indexOf('/', "trellis/".length());
            if (slash < 0) continue;
            final String kind = path.substring("trellis/".length(), slash);
            // the jar's own test data (the contract's starting data) loads only under the test switch
            if (!Trellis.TEST && (TEST_NAMESPACE.equals(e.getKey().getNamespace()) || QUICK_NAMESPACE.equals(e.getKey().getNamespace()))) continue;
            final String id = e.getKey().getNamespace() + ":" + path.substring(slash + 1, path.length() - ".json".length());
            final Map<String, JsonElement> into = switch (kind) {
                case "species" -> f.species();
                case "pairs" -> f.pairs();
                case "pest" -> f.pests();
                case "weed" -> f.weeds();
                case "tier" -> f.tiers();
                case "settings" -> f.settings();
                default -> null;
            };
            if (into == null) {
                LOG.warn("Trellis: {} is in no kind Trellis reads (species, pairs, pest, weed, tier, settings)", e.getKey());
                continue;
            }
            try (Reader r = e.getValue().openAsReader()) {
                into.put(id, JsonParser.parseReader(r));
            } catch (final Exception ex) {
                LOG.error("Trellis: {} is not JSON: {}", e.getKey(), ex.toString());
            }
        }
        return f;
    }

    /** Air is what the registry answers for an ID it does not have, and is nothing to leave either. */
    private static boolean isItem(final String id) {
        final ResourceLocation item = ResourceLocation.tryParse(id);
        return item != null && BuiltInRegistries.ITEM.get(item) != Items.AIR;
    }

    @Override
    protected void apply(final TrellisReaders.Files files, final ResourceManager rm, final ProfilerFiller profiler) {
        final TrellisReaders.Loaded l = TrellisReaders.read(files, TrellisData::isItem);
        for (final String r : l.refused()) LOG.error("Trellis: refused {}", r);
        for (final String w : l.warnings()) LOG.warn("Trellis: {}", w);
        data = l.data();
        LOG.info("Trellis: {} species, {} pairs, {} pest and {} weed types, {} tiers", data.species().size(), data.pairs().all().size(),
                data.pests().size(), data.weeds().size(), data.tiers().size());
    }
}
