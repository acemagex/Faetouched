package net.faetouched.faults;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.Map;

import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import sun.misc.Unsafe;

/** Breaks one entry of a registry on purpose. For tests only: never shipped, never installed. */
public final class Faults {

    private Faults() {
    }

    /** The entry stays under its own key object, but filed by another hash, so a lookup by the key fails. */
    public static <T> void hash(MappedRegistry<T> registry, ResourceKey<T> key) throws ReflectiveOperationException {
        Map<ResourceKey<T>, Holder.Reference<T>> byKey = map(registry, "byKey");
        Holder.Reference<T> holder = byKey.remove(key);
        ResourceKey<T> stand = secondKey(key);
        while (((stand.hashCode() ^ key.hashCode()) & 0xffff) == 0) {
            stand = secondKey(key);
        }
        byKey.put(stand, holder);
        for (Map.Entry<ResourceKey<T>, Holder.Reference<T>> node : byKey.entrySet()) {
            if (node.getKey() == stand) {
                Field field = Class.forName("java.util.HashMap$Node").getDeclaredField("key");
                Unsafe unsafe = unsafe();
                unsafe.putObject(node, unsafe.objectFieldOffset(field), key);
            }
        }
    }

    /** The entry moves to a second key object of the same name. */
    public static <T> void secondKey(MappedRegistry<T> registry, ResourceKey<T> key) throws ReflectiveOperationException {
        ResourceKey<T> second = secondKey(key);
        Map<ResourceKey<T>, Holder.Reference<T>> byKey = map(registry, "byKey");
        Holder.Reference<T> holder = byKey.remove(key);
        Field field = Holder.Reference.class.getDeclaredField("key");
        field.setAccessible(true);
        field.set(holder, second);
        byKey.put(second, holder);
        Map<ResourceKey<T>, Object> infos = map(registry, "registrationInfos");
        infos.put(second, infos.remove(key));
    }

    /** The entry loses its key and its name but keeps its id: a state the rescue does not know. */
    public static <T> void halfRemoved(MappedRegistry<T> registry, ResourceKey<T> key) throws ReflectiveOperationException {
        map(registry, "byKey").remove(key);
        map(registry, "byLocation").remove(key.location());
    }

    @SuppressWarnings("unchecked")
    private static <T> ResourceKey<T> secondKey(ResourceKey<T> key) throws ReflectiveOperationException {
        Constructor<?> constructor = ResourceKey.class.getDeclaredConstructor(ResourceLocation.class, ResourceLocation.class);
        constructor.setAccessible(true);
        return (ResourceKey<T>) constructor.newInstance(key.registry(), key.location());
    }

    @SuppressWarnings("unchecked")
    private static <K, V> Map<K, V> map(MappedRegistry<?> registry, String name) throws ReflectiveOperationException {
        Field field = MappedRegistry.class.getDeclaredField(name);
        field.setAccessible(true);
        return (Map<K, V>) field.get(registry);
    }

    private static Unsafe unsafe() throws ReflectiveOperationException {
        Field field = Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        return (Unsafe) field.get(null);
    }
}
