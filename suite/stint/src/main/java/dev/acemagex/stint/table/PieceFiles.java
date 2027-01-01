package dev.acemagex.stint.table;

import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import dev.acemagex.stint.data.Readers;
import dev.acemagex.stint.pattern.PatternFile;
import dev.acemagex.stint.pattern.Patterns;
import java.io.IOException;
import java.io.Reader;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;

/** The piece files the running server knows, read on each data load. */
public final class PieceFiles extends SimplePreparableReloadListener<Map<ResourceLocation, PieceFile>> {

    public static final String FOLDER = "stint/piece";
    private static final Logger LOG = LogUtils.getLogger();
    private static volatile Map<ResourceLocation, PieceFile> known = Map.of();

    /** What an item looks like on a table: the first file, by ID, that is for it and whose shape is there. Empty for an item no table takes. */
    public static Optional<PieceShape> shape(final ItemStack stack) {
        if (stack.isEmpty()) return Optional.empty();
        final ResourceLocation item = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return known.values().stream().filter(f -> f.takes(item, stack::is)).flatMap(f -> f.shape(id -> Patterns.get(id).map(PatternFile::cells)).stream()).findFirst();
    }

    @Override
    protected Map<ResourceLocation, PieceFile> prepare(final ResourceManager resources, final ProfilerFiller profiler) {
        final FileToIdConverter files = FileToIdConverter.json(FOLDER);
        final Map<ResourceLocation, PieceFile> out = new TreeMap<>();
        for (final Map.Entry<ResourceLocation, Resource> e : files.listMatchingResources(resources).entrySet()) {
            final ResourceLocation id = files.fileToId(e.getKey());
            if (Readers.stintTestFile(id) && !Readers.stintTestFiles) continue;
            try (Reader r = e.getValue().openAsReader()) {
                out.put(id, PieceFile.read(JsonParser.parseReader(r), item -> BuiltInRegistries.ITEM.getOptional(item).filter(i -> i != Items.AIR).isPresent()));
            } catch (final IOException | RuntimeException ex) {
                LOG.error("Stint: refused piece {}: {}", id, ex.getMessage());
            }
        }
        return out;
    }

    @Override
    protected void apply(final Map<ResourceLocation, PieceFile> read, final ResourceManager resources, final ProfilerFiller profiler) {
        known = Collections.unmodifiableMap(read);
        LOG.info("Stint: {} piece file(s) loaded", read.size());
    }
}
