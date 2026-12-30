package dev.acemagex.heddle.effect;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Stream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;

/**
 * An assets folder on disk ({@code <root>/<namespace>/...}) looked through for effect, layer and spell files written since the last
 * look, so that a file saved while the game runs is played without a resource reload. One thread. Internal.
 */
public final class LiveFolder {

    public static final String EFFECTS = "heddle_effects";
    public static final String LAYERS = "heddle_layers";

    /**
     * What a look found: files written since the last one, and those gone (empty).
     *
     * @param spells the projects of spell files ({@link SpellFile})
     * @param broken files that are not JSON or no project, or whose name no effect can have, with the reason, by their path
     */
    public record Change(Map<ResourceLocation, Optional<JsonElement>> effects, Map<ResourceLocation, Optional<JsonElement>> layers, Map<ResourceLocation, Optional<CompoundTag>> spells,
                         Map<String, String> broken) {
        public boolean none() {
            return effects.isEmpty() && layers.isEmpty() && spells.isEmpty() && broken.isEmpty();
        }
    }

    /** One kind of file: the folder it lies in, how its name ends, and how it is read; what can't be read is a JsonParseException. */
    private record Kind<T>(String folder, String ending, Function<String, T> read, Function<Change, Map<ResourceLocation, Optional<T>>> into) {
        boolean is(final Path file) {
            return file.getFileName().toString().endsWith(ending);
        }
    }

    private static final Kind<JsonElement> EFFECT = new Kind<>(EFFECTS, ".json", LiveFolder::object, Change::effects);
    private static final Kind<JsonElement> LAYER = new Kind<>(LAYERS, ".json", LiveFolder::object, Change::layers);
    private static final Kind<CompoundTag> SPELL = new Kind<>(EFFECTS, SpellFile.ENDING, t -> SpellFile.parse(t).getOrThrow(JsonParseException::new), Change::spells);
    private static final List<Kind<?>> KINDS = List.of(EFFECT, LAYER, SPELL);

    private record Stamp(long time, long size) { }

    /** Stands for a file told once for its name. */
    private static final Stamp NAMED = new Stamp(-1, -1);
    private static final Gson GSON = new Gson();

    private final Path root;
    private final Map<Path, Stamp> read = new HashMap<>();
    /** Files that were no JSON at the last look: an editor may still have been writing them. */
    private final Map<Path, Stamp> unsure = new HashMap<>();

    public LiveFolder(final Path root) {
        this.root = root;
    }

    /** What has changed since the last look; at the first, every file there is. */
    public Change look() throws IOException {
        final Change out = new Change(new TreeMap<>(), new TreeMap<>(), new TreeMap<>(), new TreeMap<>());
        final Set<Path> here = new HashSet<>();
        for (final Path namespace : folders(root)) {
            for (final Kind<?> k : KINDS) look(namespace, k, out, here);
        }
        for (final Path gone : List.copyOf(read.keySet())) {
            if (here.contains(gone)) continue;
            read.remove(gone);
            final Path namespace = root.resolve(root.relativize(gone).getName(0));
            final String folder = namespace.relativize(gone).getName(0).toString();
            for (final Kind<?> k : KINDS) if (k.folder().equals(folder) && k.is(gone)) id(namespace, k, gone).ifPresent(id -> k.into().apply(out).put(id, Optional.empty()));
        }
        unsure.keySet().retainAll(here);
        return out;
    }

    private <T> void look(final Path namespace, final Kind<T> kind, final Change out, final Set<Path> here) throws IOException {
        for (final Path file : files(namespace.resolve(kind.folder()), kind)) {
            final Optional<ResourceLocation> id = id(namespace, kind, file);
            if (id.isEmpty()) {
                here.add(file);
                if (read.put(file, NAMED) == null) out.broken().put(shown(file), "its name may hold only small letters, digits, _ - and .");
                continue;
            }
            final Stamp stamp;
            final String text;
            try {
                stamp = new Stamp(Files.getLastModifiedTime(file).toMillis(), Files.size(file));
                here.add(file);
                if (stamp.equals(read.get(file))) continue;
                text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);   // as the game reads it: a letter that is not UTF-8 is a mark, not a fault
            } catch (final IOException e) {
                here.add(file);   // being written, or just gone: the next look will tell
                continue;
            }
            try {
                kind.into().apply(out).put(id.get(), Optional.of(kind.read().apply(text.startsWith(String.valueOf((char) 0xFEFF)) ? text.substring(1) : text)));
                read.put(file, stamp);
                unsure.remove(file);
            } catch (final JsonParseException e) {
                if (!stamp.equals(unsure.put(file, stamp))) continue;   // told only when it is the same at two looks
                read.put(file, stamp);
                unsure.remove(file);
                out.broken().put(shown(file), String.valueOf(e.getMessage()));
            }
        }
    }

    private static JsonElement object(final String text) {
        final JsonElement json = strict(text);
        if (!json.isJsonObject()) throw new JsonParseException("the file is no object");
        return json;
    }

    /** Read as the game reads its packs, so that nothing plays here that a reload would refuse. */
    private static JsonElement strict(final String text) {
        if (text.isBlank()) throw new JsonParseException("the file is empty");
        try {
            return GsonHelper.fromJson(GSON, new StringReader(text), JsonElement.class);
        } catch (final JsonParseException e) {
            Throwable t = e;
            while (t.getCause() != null) t = t.getCause();
            final String why = String.valueOf(t.getMessage()).lines().findFirst().orElse("");
            final int at = why.indexOf(" at line ");
            throw new JsonParseException(why.startsWith("Use JsonReader.") ? "a remark, or a quote or comma missing or too many," + (at < 0 ? "" : why.substring(at)) : why);
        }
    }

    private String shown(final Path file) {
        return root.relativize(file).toString().replace('\\', '/');
    }

    private static Optional<ResourceLocation> id(final Path namespace, final Kind<?> kind, final Path file) {
        final String path = namespace.resolve(kind.folder()).relativize(file).toString().replace('\\', '/');
        return Optional.ofNullable(ResourceLocation.tryBuild(namespace.getFileName().toString(), path.substring(0, path.length() - kind.ending().length())));
    }

    private static List<Path> folders(final Path in) throws IOException {
        if (!Files.isDirectory(in)) return List.of();
        try (Stream<Path> s = Files.list(in)) {
            return s.filter(Files::isDirectory).toList();
        }
    }

    private static List<Path> files(final Path in, final Kind<?> kind) throws IOException {
        if (!Files.isDirectory(in)) return List.of();
        try (Stream<Path> s = Files.walk(in)) {
            return s.filter(p -> kind.is(p) && Files.isRegularFile(p)).toList();
        } catch (final UncheckedIOException e) {
            throw e.getCause();
        }
    }
}
