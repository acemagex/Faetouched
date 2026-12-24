package net.faetouched.faults;

import java.lang.reflect.Field;
import java.util.Map;

import net.minecraft.core.MappedRegistry;
import net.minecraft.resources.ResourceKey;

/** Breaks one entry of a registry on purpose. For tests only: never shipped, never installed. */
public final class Faults {

    private Faults() {
    }

    /** Neither key nor name finds the entry any more, as if it had never been registered. */
    public static <T> void unfind(MappedRegistry<T> registry, ResourceKey<T> key) throws ReflectiveOperationException {
        map(registry, "byKey").remove(key);
        map(registry, "byLocation").remove(key.location());
    }

    private static Map<?, ?> map(MappedRegistry<?> registry, String name) throws ReflectiveOperationException {
        Field field = MappedRegistry.class.getDeclaredField(name);
        field.setAccessible(true);
        return (Map<?, ?>) field.get(registry);
    }
}
