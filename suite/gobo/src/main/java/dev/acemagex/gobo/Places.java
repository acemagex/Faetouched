package dev.acemagex.gobo;

import com.mojang.serialization.DataResult;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;

/**
 * Where a spell file lies in a pack's assets folder, and the ID it answers to there:
 * {@code <assets>/<namespace>/<folder>/<path><ending>} is {@code <namespace>:<path>}. Pure but for looking at the disk.
 *
 * @param assets the assets folders the game reads, the first one first
 * @param folder the folder of a namespace that such files lie in
 * @param ending how their names end
 */
public record Places(List<Path> assets, String folder, String ending) {

    /** Said of a file in no such folder: the game never reads it. A translation key. */
    public static final String OUTSIDE = "gobo.file.outside";
    /** Said of a file whose name can be no ID. A translation key. */
    public static final String NAME = "gobo.file.name";

    public Places {
        assets = assets.stream().map(Places::plain).toList();
    }

    /** The ID a file answers to, or, as a translation key, why the game never finds it. */
    public DataResult<ResourceLocation> id(final Path file) {
        final Path at = plain(file);
        for (final Path root : assets) {
            if (!at.startsWith(root)) continue;
            final Path rel = root.relativize(at);
            if (rel.getNameCount() < 3 || !rel.getName(1).toString().equals(folder)) continue;
            final String path = rel.subpath(2, rel.getNameCount()).toString().replace('\\', '/');
            if (!path.endsWith(ending)) continue;
            final ResourceLocation id = ResourceLocation.tryBuild(rel.getName(0).toString(), path.substring(0, path.length() - ending.length()));
            return id == null || id.getPath().isEmpty() ? DataResult.error(() -> NAME) : DataResult.success(id);
        }
        return DataResult.error(() -> OUTSIDE);
    }

    /** The file of an ID: where it is, or, where there is none yet, where a new one goes. */
    public Path file(final ResourceLocation id) {
        for (final Path root : assets) if (Files.isRegularFile(in(root, id))) return in(root, id);
        return in(assets.getFirst(), id);
    }

    private Path in(final Path root, final ResourceLocation id) {
        return root.resolve(id.getNamespace()).resolve(folder).resolve(id.getPath() + ending);
    }

    /** Every spell file there is, by its ID. */
    public List<ResourceLocation> all() {
        final Set<ResourceLocation> out = new TreeSet<>();
        for (final Path root : assets) {
            for (final String namespace : namespaces(root)) {
                try (Stream<Path> files = Files.walk(root.resolve(namespace).resolve(folder))) {
                    files.filter(Files::isRegularFile).forEach(f -> id(f).result().ifPresent(out::add));
                } catch (final IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            }
        }
        return List.copyOf(out);
    }

    /** The namespaces of one assets folder that hold a folder of effects. */
    public Set<String> namespaces(final Path root) {
        if (!Files.isDirectory(root)) return Set.of();
        try (Stream<Path> in = Files.list(root)) {
            return in.filter(d -> Files.isDirectory(d.resolve(folder))).map(d -> d.getFileName().toString()).collect(Collectors.toCollection(TreeSet::new));
        } catch (final IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /**
     * Whether LDLib2 may be told that a folder is the whole of its namespace, which is so from then on in every editor of its: never
     * for the game's or a mod's, whose own files would be hidden, nor where a file already lies in LDLib2's folder of that name.
     */
    public static boolean mayBeHome(final String namespace, final Collection<String> mods, final Path ldlibs) {
        if (namespace.equals(ResourceLocation.DEFAULT_NAMESPACE) || mods.contains(namespace) || !ResourceLocation.isValidNamespace(namespace)) return false;
        final Path theirs = ldlibs.resolve(namespace);
        if (!Files.exists(theirs)) return true;
        final List<Path> held = new ArrayList<>();
        try (Stream<Path> in = Files.walk(theirs)) {
            in.filter(Files::isRegularFile).limit(1).forEach(held::add);
        } catch (final IOException e) {
            return false;
        }
        return held.isEmpty();
    }

    private static Path plain(final Path p) {
        return p.toAbsolutePath().normalize();
    }
}
