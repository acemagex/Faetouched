package net.faetouched.fixes.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

class MixinRemovalTest {

    /** The three lists as Mixin's own config class names them; a list the file leaves out is null. */
    @SuppressWarnings("unused")
    private static final class FakeConfig {
        private final List<String> mixinClasses = new ArrayList<>(List.of("a.One", "a.Two", "a.Three"));
        private final List<String> mixinClassesClient = new ArrayList<>(List.of("a.Four"));
        private final List<String> mixinClassesServer = null;
    }

    @Test
    void removesOnlyTheNamedEntriesFromEveryList() throws Exception {
        FakeConfig config = new FakeConfig();
        assertEquals(Set.of(), MixinRemoval.removeFrom(config, Set.of("a.Two", "a.Four")));
        assertEquals(List.of("a.One", "a.Three"), config.mixinClasses);
        assertEquals(List.of(), config.mixinClassesClient);
    }

    @Test
    void namesWhatWasNotThere() throws Exception {
        FakeConfig config = new FakeConfig();
        assertEquals(Set.of("a.Gone"), MixinRemoval.removeFrom(config, Set.of("a.One", "a.Gone")));
        assertEquals(List.of("a.Two", "a.Three"), config.mixinClasses);
    }

    @Test
    void keepsOnlyTheNamedEntriesAndNamesWhatIsNotThere() throws Exception {
        FakeConfig config = new FakeConfig();
        assertEquals(Set.of("a.Gone"), MixinRemoval.keepOnlyIn(config, Set.of("a.Two", "a.Four", "a.Gone")));
        assertEquals(List.of("a.Two"), config.mixinClasses);
        assertEquals(List.of("a.Four"), config.mixinClassesClient);
    }

    /** The fields the removal reads exist, with these types, in the Mixin this mod is built against. */
    @Test
    void mixinStillKeepsItsConfigsThisWay() throws Exception {
        ClassLoader loader = getClass().getClassLoader();
        Class<?> config = Class.forName("org.spongepowered.asm.mixin.transformer.Config", false, loader);
        assertEquals(Map.class, config.getDeclaredField("allConfigs").getType());
        Field wrapped = config.getDeclaredField("config");
        for (String list : List.of("mixinClasses", "mixinClassesClient", "mixinClassesServer")) {
            assertEquals(List.class, wrapped.getType().getDeclaredField(list).getType());
        }
        for (String list : List.of("mixins", "pendingMixins")) {
            assertEquals(List.class, wrapped.getType().getDeclaredField(list).getType());
        }
    }
}
