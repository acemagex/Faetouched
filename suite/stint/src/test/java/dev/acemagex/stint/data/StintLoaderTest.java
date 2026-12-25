package dev.acemagex.stint.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.stint.TestEnv;
import java.io.ByteArrayInputStream;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.junit.jupiter.api.Test;

/** One data load from the files as they lie in a pack: a file that is not JSON is refused like any other. */
class StintLoaderTest {

    private static final String SEQUENCE = "{ \"format\": 1, \"steps\": [ { \"id\": \"a\", \"type\": \"test:plain\" } ] }";

    private static String target(final String sequence) {
        return "{ \"format\": 1, \"kind\": \"block_blob\", \"floor\": \"none\", \"sequence\": \"mypack:" + sequence + "\" }";
    }

    /** A resource manager over these files (path under {@code data/mypack/} to text); it answers listResources only. */
    private static ResourceManager pack(final Map<String, String> files) {
        return (ResourceManager) Proxy.newProxyInstance(StintLoaderTest.class.getClassLoader(), new Class<?>[] {ResourceManager.class}, (p, m, a) -> {
            if (!m.getName().equals("listResources")) throw new UnsupportedOperationException(m.getName());
            @SuppressWarnings("unchecked")
            final Predicate<ResourceLocation> wanted = (Predicate<ResourceLocation>) a[1];
            final Map<ResourceLocation, Resource> out = new TreeMap<>();
            files.forEach((path, text) -> {
                final ResourceLocation id = ResourceLocation.fromNamespaceAndPath("mypack", path);
                if (path.startsWith(a[0] + "/") && wanted.test(id)) {
                    out.put(id, new Resource(null, () -> new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8))));
                }
            });
            return out;
        });
    }

    private static StintData load(final Map<String, String> files) {
        final AtomicReference<StintData> got = new AtomicReference<>();
        new StintLoader(() -> TestEnv.ENV, got::set).loadNow(pack(files));
        return got.get();
    }

    private static long named(final List<String> refused, final String start) {
        return refused.stream().filter(m -> m.startsWith(start)).count();
    }

    @Test
    void aFileThatIsNotJsonIsNamedAmongTheRefused() {
        final StintData d = load(Map.of(
                "stint/sequence/fine.json", SEQUENCE,
                "stint/sequence/broken.json", "{ \"format\": 1,",
                "stint/target/fine.json", target("fine"),
                "stint/target/broken.json", "{ \"format\": 1 \"kind\" }",
                "stint/target/left.json", target("broken")));
        assertTrue(d.target(ResourceLocation.parse("mypack:fine")).isPresent(), "the rest load: " + d.refused());
        assertEquals(1, named(d.refused(), "sequence mypack:broken: "), "the broken sequence file: " + d.refused());
        assertEquals(1, named(d.refused(), "target mypack:broken: "), "the broken target file: " + d.refused());
        assertEquals(1, named(d.refused(), "target mypack:left: its sequence mypack:broken did not load"), "the target it leaves with none: " + d.refused());
        assertEquals(3, d.refused().size(), d.refused().toString());
    }
}
