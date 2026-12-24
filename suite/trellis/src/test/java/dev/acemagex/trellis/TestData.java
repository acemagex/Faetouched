package dev.acemagex.trellis;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import dev.acemagex.trellis.core.data.TrellisReaders;
import dev.acemagex.trellis.core.rules.GardenData;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * The plain tests' data: the contract's starting data with the author's third round, from the jar's own
 * {@code data/trellis_test/trellis/} (src/main/resources; the game reads it only with -Dtrellis.test=true).
 */
public final class TestData {

    public static final String NS = "trellis_test:";
    private static TrellisReaders.Loaded loaded;

    private TestData() {
    }

    public static String id(final String path) {
        return NS + path;
    }

    public static List<String> ids(final String... paths) {
        return Stream.of(paths).map(TestData::id).toList();
    }

    public static synchronized TrellisReaders.Loaded loaded() {
        if (loaded == null) loaded = TrellisReaders.read(files());
        return loaded;
    }

    public static GardenData data() {
        return loaded().data();
    }

    /** The starting data's files, read fresh (a test may change them before reading). */
    public static TrellisReaders.Files files() {
        try {
            return files(Path.of(TestData.class.getResource("/data/trellis_test/trellis").toURI()), NS);
        } catch (final URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A namespace's {@code trellis} folder, each of its six kinds; {@code namespace} ends in its colon. */
    public static TrellisReaders.Files files(final Path root, final String namespace) {
        final TrellisReaders.Files f = TrellisReaders.Files.empty();
        read(root.resolve("species"), f.species(), namespace);
        read(root.resolve("pairs"), f.pairs(), namespace);
        read(root.resolve("pest"), f.pests(), namespace);
        read(root.resolve("weed"), f.weeds(), namespace);
        read(root.resolve("tier"), f.tiers(), namespace);
        read(root.resolve("settings"), f.settings(), namespace);
        return f;
    }

    /** The starting data with the server rows' quick species beside it, as the game reads both under the test switch. */
    public static TrellisReaders.Files withQuick() {
        try {
            final Path root = Path.of(TestData.class.getResource("/data/trellis_test_quick/trellis").toURI());
            final TrellisReaders.Files f = files();
            read(root.resolve("species"), f.species(), "trellis_test_quick:");
            read(root.resolve("pairs"), f.pairs(), "trellis_test_quick:");
            return f;
        } catch (final URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void read(final Path dir, final Map<String, JsonElement> into, final String namespace) {
        try (Stream<Path> s = Files.list(dir)) {
            for (final Path p : s.sorted().toList()) {
                final String name = p.getFileName().toString();
                into.put(namespace + name.substring(0, name.length() - 5), JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)));
            }
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
