package net.faetouched.faults;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.IdentityHashMap;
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

    /**
     * The entry stays under its own key object, but filed by another hash, so a lookup by the key fails.
     *
     * @param onlyPlace the entry then notes the right hash, and only its place in the map is wrong
     */
    public static <T> void hash(MappedRegistry<T> registry, ResourceKey<T> key, boolean onlyPlace)
            throws ReflectiveOperationException {
        hashOfHolder(registry, key, onlyPlace);
        misfile(map(registry, "registrationInfos"), key);
    }

    /** The same, only in the map that hands out the holders. Works beside ModernFix, which replaces the other one. */
    public static <T> void hashOfHolder(MappedRegistry<T> registry, ResourceKey<T> key, boolean onlyPlace)
            throws ReflectiveOperationException {
        Map<ResourceKey<T>, Holder.Reference<T>> byKey = map(registry, "byKey");
        Holder.Reference<T> holder = byKey.remove(key);
        ResourceKey<T> stand = secondKey(key);
        while (((spread(stand) ^ spread(key)) & 0x1ff) == 0) {
            stand = secondKey(key);
        }
        byKey.put(stand, holder);
        for (Map.Entry<ResourceKey<T>, Holder.Reference<T>> node : byKey.entrySet()) {
            if (node.getKey() == stand) {
                Class<?> type = Class.forName("java.util.HashMap$Node");
                Unsafe unsafe = unsafe();
                unsafe.putObject(node, unsafe.objectFieldOffset(type.getDeclaredField("key")), key);
                if (onlyPlace) {
                    unsafe.putInt(node, unsafe.objectFieldOffset(type.getDeclaredField("hash")), spread(key));
                }
            }
        }
    }

    /** HashMap's own mix of a hash code. */
    private static int spread(Object key) {
        return key.hashCode() ^ key.hashCode() >>> 16;
    }

    /** The same for the registry's second map by key, which is an IdentityHashMap: one array of keys and values. */
    private static <T> void misfile(Map<ResourceKey<T>, Object> infos, ResourceKey<T> key)
            throws ReflectiveOperationException {
        if (infos.getClass() != IdentityHashMap.class) {
            throw new IllegalStateException("not for the full pack: another mod replaced this map with " + infos.getClass());
        }
        Unsafe unsafe = unsafe();
        long offset = unsafe.objectFieldOffset(IdentityHashMap.class.getDeclaredField("table"));
        Object info = infos.remove(key);
        while (true) {
            ResourceKey<T> stand = secondKey(key);
            infos.put(stand, info);
            Object[] table = (Object[]) unsafe.getObject(infos, offset);
            int at = 0;
            while (table[at] != stand) {
                at += 2;
            }
            table[at] = key;
            if (!infos.containsKey(key)) {
                return;
            }
            table[at] = stand;
            infos.remove(stand);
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

    /** The entry is gone from both maps, and another thread puts it back after this many milliseconds. */
    public static <T> void gone(MappedRegistry<T> registry, ResourceKey<T> key, long millis)
            throws ReflectiveOperationException {
        Map<ResourceKey<T>, Object> byKey = map(registry, "byKey");
        Map<ResourceLocation, Object> byLocation = map(registry, "byLocation");
        Object holder = byKey.remove(key);
        byLocation.remove(key.location());
        Thread.ofPlatform().daemon().name("faetouched_faults").start(() -> {
            try {
                Thread.sleep(millis);
            } catch (InterruptedException e) {
                return;
            }
            byLocation.put(key.location(), holder);
            byKey.put(key, holder);
        });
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
