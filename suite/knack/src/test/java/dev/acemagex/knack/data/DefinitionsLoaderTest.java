package dev.acemagex.knack.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.knack.TestEnv;
import java.io.ByteArrayInputStream;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.fml.LogicalSide;
import org.junit.jupiter.api.Test;

/** One data load from the files as they lie in a pack: every file that is left out is named among the refused, which is
 *  what {@code /knack list} shows (docs/commands.md: "every refused file with its reason"). */
class DefinitionsLoaderTest {

    private static final String KNACK = "{ \"format\": 1, \"behaviour\": \"knack:test_flat\" }";

    /** A resource manager over these files (path under {@code data/mypack/} to text); it answers listResources only. */
    private static ResourceManager pack(final Map<String, String> files) {
        return (ResourceManager) Proxy.newProxyInstance(DefinitionsLoaderTest.class.getClassLoader(), new Class<?>[] {ResourceManager.class}, (p, m, a) -> {
            if (!m.getName().equals("listResources")) throw new UnsupportedOperationException(m.getName());
            @SuppressWarnings("unchecked")
            final Predicate<ResourceLocation> wanted = (Predicate<ResourceLocation>) a[1];
            final Map<ResourceLocation, Resource> out = new TreeMap<>();
            files.forEach((path, text) -> {
                final ResourceLocation id = ResourceLocation.fromNamespaceAndPath("mypack", path);
                if (path.startsWith(a[0] + "/") && wanted.test(id)) out.put(id, new Resource(null, () -> new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8))));
            });
            return out;
        });
    }

    private static KnackSet load(final Map<String, String> files) {
        final Definitions definitions = new Definitions();
        final DefinitionsLoader loader = new DefinitionsLoader(definitions, TestEnv::env, () -> { });
        final ResourceManager resources = pack(files);
        loader.apply(loader.prepare(resources, null), resources, null);
        return definitions.get(LogicalSide.SERVER);
    }

    private static boolean names(final Collection<String> reasons, final String start) {
        return reasons.stream().anyMatch(r -> r.startsWith(start));
    }

    @Test
    void aFileThatIsNotJsonIsNamedAmongTheRefused() {
        final KnackSet set = load(Map.of("knack/knack/fine.json", KNACK, "knack/knack/broken.json", "{ \"format\": 1,",
                "knack/tool_type/broken.json", "{ \"format\": 1 \"slots\" }"));
        assertTrue(set.knack(ResourceLocation.parse("mypack:fine")).isPresent(), "the rest load");
        assertTrue(names(set.refused().values(), "knack mypack:broken: "), "the broken knack file: " + set.refused());
        assertTrue(names(set.refused().values(), "tool type mypack:broken: "), "the broken tool type file: " + set.refused());
    }

    @Test
    void aKnackAndAToolTypeOfOneNameAreBothNamed() {
        final KnackSet set = load(Map.of("knack/knack/drill.json", "{ \"format\": 1 }", "knack/tool_type/drill.json", "{ \"format\": 1 }"));
        assertTrue(names(set.refused().values(), "knack mypack:drill: "), "the knack's refusal: " + set.refused());
        assertTrue(names(set.refused().values(), "tool type mypack:drill: "), "the tool type's refusal: " + set.refused());
        assertEquals(2, set.refused().size(), "two files refused");
    }
}
