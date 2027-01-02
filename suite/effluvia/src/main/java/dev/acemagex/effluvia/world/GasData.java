package dev.acemagex.effluvia.world;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.logging.LogUtils;
import dev.acemagex.effluvia.data.DefinitionReader;
import dev.acemagex.effluvia.data.Definitions;
import dev.acemagex.effluvia.data.FileText;
import java.io.Reader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

/**
 * Reads {@code data/<namespace>/effluvia/<kind>/<path>.json} on every data load, tells the log what it left out and why, and
 * keeps the result, which {@code /effluvia data} shows.
 */
public final class GasData extends SimplePreparableReloadListener<GasData.Files> {

    private static final Logger LOG = LogUtils.getLogger();
    private static final String FOLDER = "effluvia";
    private static final String END = ".json";
    private static volatile DefinitionReader.Loaded loaded = new DefinitionReader.Loaded(Definitions.EMPTY, Map.of(), List.of());
    private static volatile String text = "{}";

    /** @param broken files that are no JSON, or in no folder this mod reads: "kind id" to what is wrong */
    record Files(Map<String, Map<String, JsonElement>> byKind, Map<String, String> broken) {
    }

    private final RegistryAccess registries;

    public GasData(final RegistryAccess registries) {
        this.registries = registries;
    }

    /** What the last data load gave. */
    public static DefinitionReader.Loaded loaded() {
        return loaded;
    }

    /** The files of the last data load that were not left out, as {@link FileText} writes them. */
    public static String text() {
        return text;
    }

    @Override
    protected Files prepare(final ResourceManager resources, final ProfilerFiller profiler) {
        final Files files = new Files(new HashMap<>(), new TreeMap<>());
        for (final Map.Entry<ResourceLocation, Resource> e : resources.listResources(FOLDER, p -> p.getPath().endsWith(END)).entrySet()) {
            final String path = e.getKey().getPath();
            final int slash = path.indexOf('/', FOLDER.length() + 1);
            final String kind = slash < 0 ? "" : path.substring(FOLDER.length() + 1, slash);
            if (!DefinitionReader.KINDS.contains(kind)) {
                files.broken.put(e.getKey().toString(), "is in no folder Effluvia reads (" + String.join(", ", DefinitionReader.KINDS) + ")");
                continue;
            }
            final String id = e.getKey().getNamespace() + ":" + path.substring(slash + 1, path.length() - END.length());
            try (Reader reader = e.getValue().openAsReader()) {
                files.byKind.computeIfAbsent(kind, k -> new HashMap<>()).put(id, JsonParser.parseReader(reader));
            } catch (final Exception x) {
                files.broken.put(kind + " " + id, "could not be read: " + x.getMessage());
            }
        }
        return files;
    }

    @Override
    protected void apply(final Files files, final ResourceManager resources, final ProfilerFiller profiler) {
        final DefinitionReader.Loaded now = DefinitionReader.read(files.byKind, files.broken, new RegistryNames(registries));
        now.refused().forEach((file, faults) -> LOG.error("Effluvia: {} is left out:\n  {}", file, String.join("\n  ", faults)));
        now.warnings().forEach(w -> LOG.warn("Effluvia: {}", w));
        LOG.info("Effluvia: {}", summary(now));
        text = FileText.write(files.byKind, now.refused().keySet());
        loaded = now;
    }

    private static String summary(final DefinitionReader.Loaded l) {
        final Definitions d = l.definitions();
        return d.gases().size() + " gases, " + d.reactions().size() + " reactions, " + d.intakes().size() + " intakes, " + d.sensors().size()
                + " sensors, " + d.masks().size() + " masks, " + d.detectors().size() + " detectors, " + d.bleaches().size() + " bleach entries, " + d.emissions().size() + " emissions; "
                + l.refused().size() + " files left out";
    }

    /** {@code /effluvia data}: what the last load gave, and every file it left out. */
    public static void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("effluvia").requires(s -> s.hasPermission(2)).then(Commands.literal("data").executes(c -> {
            final DefinitionReader.Loaded l = loaded;
            final StringBuilder text = new StringBuilder(summary(l));
            l.refused().forEach((file, faults) -> text.append("\n").append(file).append(": ").append(String.join("; ", faults)));
            l.warnings().forEach(w -> text.append("\n").append(w));
            c.getSource().sendSuccess(() -> Component.literal(text.toString()), false);
            return l.definitions().gases().size();
        })));
    }
}
