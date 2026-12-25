package dev.acemagex.cantrip.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.cantrip.TestEnv;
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

/** One data load from the files as they lie in a pack: each that is left out is among the refused, one that is not JSON too. */
class DefinitionsLoaderTest {

    /** A resource manager over these files (path under {@code data/mypack/cantrip/} to text); it answers listResources only. */
    private static ResourceManager pack(final Map<String, String> files) {
        return (ResourceManager) Proxy.newProxyInstance(DefinitionsLoaderTest.class.getClassLoader(), new Class<?>[] {ResourceManager.class}, (p, m, a) -> {
            if (!m.getName().equals("listResources")) throw new UnsupportedOperationException(m.getName());
            @SuppressWarnings("unchecked")
            final Predicate<ResourceLocation> wanted = (Predicate<ResourceLocation>) a[1];
            final Map<ResourceLocation, Resource> out = new TreeMap<>();
            files.forEach((path, text) -> {
                final ResourceLocation id = ResourceLocation.fromNamespaceAndPath("mypack", "cantrip/" + path);
                if (id.getPath().startsWith(a[0] + "/") && wanted.test(id)) out.put(id, new Resource(null, () -> new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8))));
            });
            return out;
        });
    }

    private static Definitions load(final Map<String, String> files) {
        final AtomicReference<Definitions> got = new AtomicReference<>();
        final DefinitionsLoader loader = new DefinitionsLoader(TestEnv::env, got::set);
        final ResourceManager resources = pack(files);
        loader.apply(loader.prepare(resources, null), resources, null);
        return got.get();
    }

    private static String line(final Definitions d, final String file) {
        final List<String> lines = d.refused().stream().filter(l -> l.startsWith("refused " + file + ": ")).toList();
        assertEquals(1, lines.size(), "lines for " + file + " among " + d.refused());
        return lines.get(0);
    }

    @Test
    void aFileThatIsNotJsonIsAmongTheRefused() {
        final Definitions d = load(Map.of(
                "tag/fine.json", "{ \"format\": 1, \"kind\": \"theme\" }",
                "tag/broken.json", "{ \"format\": 1,",
                "wood/broken.json", "{ \"format\": 1 \"bonuses\" }"));
        assertEquals(1, d.counts().get("tags"), "the rest load: " + d.refused());
        assertTrue(line(d, "tag mypack:broken").contains("line 1 column"), "where in the file: " + d.refused());
        line(d, "wood mypack:broken");
        assertEquals(2, d.refused().size(), "nothing else refused: " + d.refused());
    }

    /** It is there and cannot be read, so whoever names it is told that it was refused, not that there is no such file. */
    @Test
    void whoeverNamesAFileThatIsNotJsonIsToldThatItWasRefused() {
        final Definitions d = load(Map.of(
                "tag/ember.json", "{ \"format\": 1, \"kind\": \"element\", ",
                "element/ember.json", "{ \"format\": 1, \"damage_type\": \"mypack:ember\", \"colour\": \"#FF8800\", \"default_resistance\": 0 }"));
        assertTrue(line(d, "element mypack:ember").endsWith("which was refused"), "the element's reason: " + d.refused());
    }

    /** A folder whose files moved is only looked at to say so: what is in them does not matter. */
    @Test
    void aBrokenFileInAnOldFolderIsCountedThereAndNotRefused() {
        final String old = DataReader.OLD_KINDS.keySet().iterator().next();
        assertEquals(List.of(), load(Map.of(old + "/broken.json", "{")).refused());
    }
}
