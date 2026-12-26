package net.faetouched.fixes.core;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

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
        return removeFrom(find(configName), mixins);
    }

    private static Object find(String configName) throws ReflectiveOperationException {
        final Class<?> configClass = Class.forName("org.spongepowered.asm.mixin.transformer.Config");
        final Object wrapper = ((Map<?, ?>) read(configClass, "allConfigs", null)).get(configName);
        if (wrapper == null) {
            throw new NoSuchFieldException("no mixin config named " + configName + " is registered");
        }
        return read(configClass, "config", wrapper);
    }

    /**
     * The other way round: leaves only the named entries in the config.
     *
     * @return the entries to keep that the config does not list; empty when it lists them all
     */
    public static Set<String> keepOnly(String configName, Set<String> mixins) throws ReflectiveOperationException {
        return keepOnlyIn(find(configName), mixins);
    }

    static Set<String> keepOnlyIn(Object mixinConfig, Set<String> mixins) throws ReflectiveOperationException {
        final Set<String> missing = new TreeSet<>(mixins);
        for (String name : LISTS) {
            final List<?> entries = (List<?>) read(mixinConfig.getClass(), name, mixinConfig);
            if (entries != null) {
                missing.removeAll(entries);
                entries.retainAll(mixins);
            }
        }
        return missing;
    }

    /** The simple names of the mixins Mixin has taken from a config, once {@code acceptTargets} is called. */
    public static Set<String> chosen(String configName) throws ReflectiveOperationException {
        final Object config = find(configName);
        final Set<String> names = new TreeSet<>();
        for (String list : List.of("mixins", "pendingMixins")) {
            for (Object mixin : List.copyOf((List<?>) read(config.getClass(), list, config))) {
                final String name = ((IMixinInfo) mixin).getName();
                names.add(name.substring(name.lastIndexOf('.') + 1));
            }
        }
        return names;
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
