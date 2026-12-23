package net.faetouched.fixes.core;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Takes named mixins out of another mod's mixin config before Mixin prepares it, for a fix that replaces them: a
 * required mixin that no longer matches its target stops the game, and nothing applied later can prevent that.
 *
 * <p>Mixin has no public way to do this. {@link FixesMixinPlugin#onLoad} runs while Mixin selects its configs, and
 * Mixin reads each config's list of class names only once all are selected ({@code MixinProcessor.checkSelect}:
 * selectConfigs, then prepareConfigs), so removing a name in between is enough. The configs are looked up in
 * {@code Config.allConfigs}, not {@code Mixins.getConfigs()}, which drops each one as it is selected.
 */
public final class MixinRemoval {

    private static final List<String> LISTS = List.of("mixinClasses", "mixinClassesClient", "mixinClassesServer");

    private MixinRemoval() {
    }

    /**
     * @param configName the config's file name, such as {@code imm_ptl_compat.mixins.json}
     * @param mixins     the entries to remove, as the config writes them (relative to its package)
     * @return the entries that were not there to remove; empty when all went
     * @throws ReflectiveOperationException if this Mixin keeps its configs another way, or the config is not registered
     */
    public static Set<String> remove(String configName, Set<String> mixins) throws ReflectiveOperationException {
        final Class<?> configClass = Class.forName("org.spongepowered.asm.mixin.transformer.Config");
        final Object wrapper = ((Map<?, ?>) read(configClass, "allConfigs", null)).get(configName);
        if (wrapper == null) {
            throw new NoSuchFieldException("no mixin config named " + configName + " is registered");
        }
        return removeFrom(read(configClass, "config", wrapper), mixins);
    }

    /** The removal itself, on any object with Mixin's three list fields (the tests pass their own). */
    static Set<String> removeFrom(Object mixinConfig, Set<String> mixins) throws ReflectiveOperationException {
        final Set<String> missing = new TreeSet<>(mixins);
        for (String name : LISTS) {
            final List<?> entries = (List<?>) read(mixinConfig.getClass(), name, mixinConfig);
            if (entries != null) {
                missing.removeAll(entries);
                entries.removeAll(mixins);
            }
        }
        return missing;
    }

    private static Object read(Class<?> owner, String field, Object instance) throws ReflectiveOperationException {
        final Field f = owner.getDeclaredField(field);
        f.setAccessible(true);
        return f.get(instance);
    }
}
