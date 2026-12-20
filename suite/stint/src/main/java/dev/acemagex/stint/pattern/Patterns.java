package dev.acemagex.stint.pattern;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.CellMask;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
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

/**
 * The patterns the running server knows ({@code data/<ns>/stint/pattern/<path>.json}; docs/api-sketch-patterns.md, 7.2):
 * read on each data load, and added to by a save, which reads its own file back so a saved pattern is known at once. Set
 * on the server thread; read from any.
 */
public final class Patterns {

    private static final Logger LOG = LogUtils.getLogger();
    private static volatile Map<ResourceLocation, PatternFile> known = Map.of();

    private Patterns() {
    }

    public static Map<ResourceLocation, PatternFile> all() {
        return known;
    }

    public static Optional<PatternFile> get(final ResourceLocation id) {
        return Optional.ofNullable(known.get(id));
    }

    /** What a save did. */
    public record Saved(Path file, int pieces) { }

    /** Why a save did nothing: {@code exists}, when only the caller's word to overwrite is wanting. */
    public static final class Refused extends Exception {
        private static final long serialVersionUID = 1L;
        public final boolean exists;

        Refused(final String why, final boolean exists) {
            super(why);
            this.exists = exists;
        }
    }

    /**
     * Writes a pattern under a folder and makes it known. {@code others} are the other mods' keys to write when there is no
     * file of that name yet; a file already there keeps its own, so a school and slots added to it by hand outlive a save.
     *
     * @param mayReplace whether a pattern of that name may be replaced
     */
    public static Saved save(final Path folder, final ResourceLocation id, final CellMask cells, final Map<String, JsonElement> others, final boolean mayReplace) throws Refused {
        final Path file;
        try {
            file = PatternFolder.file(folder, id);
        } catch (final IllegalArgumentException ex) {
            throw new Refused(ex.getMessage(), false);
        }
        if (cells.count() == 0) throw new Refused("the pattern has no cell", false);
        final boolean there = Files.exists(file);
        if (!mayReplace && (there || known.containsKey(id))) throw new Refused(id + " is already a pattern", true);
        Map<String, JsonElement> keys = known.containsKey(id) ? known.get(id).others() : others;
        try {
            if (there) {
                try (Reader r = Files.newBufferedReader(file)) {
                    keys = PatternFile.read(JsonParser.parseReader(r)).others();
                } catch (final RuntimeException ex) {
                    // what another mod's keys said cannot be kept from a file that does not read: never written over in silence
                    throw new Refused("the file there does not read (" + ex.getMessage() + "): mend or remove " + file, false);
                }
            }
            PatternFolder.write(file, new PatternFile(cells, keys).text());
            final PatternFile back;
            try (Reader r = Files.newBufferedReader(file)) {
                back = PatternFile.read(JsonParser.parseReader(r));
            }
            if (!back.cells().equals(cells)) throw new Refused("the file written does not hold the pattern: " + file, false);
            final Map<ResourceLocation, PatternFile> next = new TreeMap<>(known);
            next.put(id, back);
            known = Collections.unmodifiableMap(next);
            return new Saved(file, PatternFile.pieces(cells));
        } catch (final IOException | RuntimeException ex) {
            LOG.error("Stint: could not save the pattern {}", id, ex);
            throw new Refused("it could not be written: " + ex, false);
        }
    }

    /** Reads every pattern file on each data load; one that fails is left out with a line naming it. */
    public static final class Loader extends SimplePreparableReloadListener<Map<ResourceLocation, PatternFile>> {

        @Override
        protected Map<ResourceLocation, PatternFile> prepare(final ResourceManager resources, final ProfilerFiller profiler) {
            final FileToIdConverter files = FileToIdConverter.json(PatternFolder.KIND);
            final Map<ResourceLocation, PatternFile> out = new TreeMap<>();
            for (final Map.Entry<ResourceLocation, Resource> e : files.listMatchingResources(resources).entrySet()) {
                try (Reader r = e.getValue().openAsReader()) {
                    out.put(files.fileToId(e.getKey()), PatternFile.read(JsonParser.parseReader(r)));
                } catch (final IOException | RuntimeException ex) {
                    LOG.error("Stint: refused pattern {}: {}", e.getKey(), ex.getMessage());
                }
            }
            return out;
        }

        @Override
        protected void apply(final Map<ResourceLocation, PatternFile> read, final ResourceManager resources, final ProfilerFiller profiler) {
            known = Collections.unmodifiableMap(read);
            LOG.info("Stint: {} pattern(s) loaded", read.size());
        }
    }
}
