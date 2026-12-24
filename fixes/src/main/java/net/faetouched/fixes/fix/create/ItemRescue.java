package net.faetouched.fixes.fix.create;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

/**
 * Fix {@code create_item_rescue}: says what is wrong with an entry the registry cannot find by its key, and puts it
 * right when the state is one it knows. Built only after an entry was found missing, so a healthy start never gets
 * here. What each fault means, and why each repair is safe, is in {@code fixes/docs/runtime-and-ui.md}.
 *
 * @param <T> what the registry holds
 */
public final class ItemRescue<T> {

    /** What is wrong with one missing entry. */
    public enum Fault {
        /** Registered under the very key it is looked up by, but the lookup by that key's hash fails. */
        HASH,
        /** Registered under a second key object of the same name. */
        SECOND_KEY,
        /** No trace of it in the registry, and no value waiting to be registered. */
        ABSENT,
        /** Anything else: left alone. */
        UNKNOWN
    }

    /** Runs the owner's own registration of an entry. */
    @FunctionalInterface
    public interface Registrar<T> {
        void register(ResourceKey<T> key) throws ReflectiveOperationException;
    }

    private final MappedRegistry<T> registry;
    private final Map<ResourceKey<T>, Holder.Reference<T>> byKey;
    private final Map<ResourceKey<T>, RegistrationInfo> infos;
    private final Map<?, ?> unregistered;

    @SuppressWarnings("unchecked")
    public ItemRescue(MappedRegistry<T> registry) throws ReflectiveOperationException {
        this.registry = registry;
        this.byKey = (Map<ResourceKey<T>, Holder.Reference<T>>) read(registry, "byKey");
        this.infos = (Map<ResourceKey<T>, RegistrationInfo>) read(registry, "registrationInfos");
        this.unregistered = (Map<?, ?>) read(registry, "unregisteredIntrusiveHolders");
    }

    private static Object read(MappedRegistry<?> registry, String name) throws ReflectiveOperationException {
        Field field = MappedRegistry.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(registry);
    }

    /** What is wrong with the entry of this key, which the registry did not find. */
    public Fault faultOf(ResourceKey<T> held) {
        ResourceLocation name = held.location();
        List<Map.Entry<ResourceKey<T>, Holder.Reference<T>>> entries = entriesNamed(name);
        Holder.Reference<T> named = registry.getHolder(name).orElse(null);
        if (named == null) {
            return !entries.isEmpty() || idsNamed(name) > 0 || waiting() > 0 ? Fault.UNKNOWN : Fault.ABSENT;
        }
        // An alias can answer a name with another entry: that is not this one.
        boolean consistent = named.isBound() && named.key().location().equals(name) && entries.size() == 1
                && entries.get(0).getKey() == named.key() && entries.get(0).getValue() == named;
        if (!consistent) {
            return Fault.UNKNOWN;
        }
        if (named.key() == held) {
            return Fault.HASH;
        }
        return byKey.get(named.key()) == named ? Fault.SECOND_KEY : Fault.UNKNOWN;
    }

    private List<Map.Entry<ResourceKey<T>, Holder.Reference<T>>> entriesNamed(ResourceLocation name) {
        return byKey.entrySet().stream().filter(entry -> entry.getKey().location().equals(name)).toList();
    }

    private long idsNamed(ResourceLocation name) {
        return registry.holders().filter(holder -> holder.key().location().equals(name)).count();
    }

    private int waiting() {
        return unregistered == null ? 0 : unregistered.size();
    }

    /** What the registry holds of this key's name, for the record of an entry that is left alone. */
    public String traces(ResourceKey<T> held) {
        ResourceLocation name = held.location();
        String answer = registry.getHolder(name)
                .map(holder -> holder.key().location() + (holder.isBound() ? "" : " without a value")).orElse("nothing");
        return name + ": the name gives " + answer + ", keys of that name " + entriesNamed(name).size()
                + ", ids of that name " + idsNamed(name) + ", values waiting to be registered " + waiting();
    }

    /**
     * What the registry holds of this key now, for the record of a lookup that just failed: each part can be read alone.
     * A fresh copy files every key by its hash of this moment, so if the copy finds the key and the map does not, it sits
     * in the wrong place there. Walk, names and ids are counted one by one: {@code size()} is only the key map's own count.
     */
    public List<Supplier<String>> evidence(ResourceKey<T> held) {
        ResourceLocation name = held.location();
        return List.of(
                () -> "asked again, the map of keys finds " + (byKey.get(held) == null ? "nothing" : "it"),
                () -> {
                    List<Map.Entry<ResourceKey<T>, Holder.Reference<T>>> entries = entriesNamed(name);
                    return "a walk of it meets " + entries.size() + " of this name"
                            + (entries.isEmpty() ? "" : entries.stream().anyMatch(entry -> entry.getKey() == held)
                                    ? ", under the same key object" : ", under another key object");
                },
                () -> "a fresh copy " + (new HashMap<>(byKey).get(held) == null ? "does not find it" : "finds it"),
                () -> "ids of this name " + idsNamed(name) + ", values waiting to be registered " + waiting(),
                // Not count(): it would only read the size again.
                () -> "keys " + byKey.size() + " by the map's count and " + byKey.entrySet().stream().mapToInt(entry -> 1).sum()
                        + " by a walk, names " + registry.keySet().stream().count() + ", ids " + registry.holders().count(),
                () -> "the map is a " + byKey.getClass().getName());
    }

    /**
     * Why these faults must be left alone, or null when they can be repaired.
     *
     * @param faults one for each missing entry, in list order
     * @param first  the first missing entry's place in the list, from 1
     * @param listed how many entries the list has
     */
    public static String refusal(List<Fault> faults, int first, int listed) {
        if (faults.contains(Fault.UNKNOWN)) {
            return "at least one item is in a state this fix does not know";
        }
        long absent = faults.stream().filter(fault -> fault == Fault.ABSENT).count();
        if (absent == 0) {
            return null;
        }
        if (absent != faults.size()) {
            return "some items were never registered and others are only not found";
        }
        if (absent == listed) {
            return "none of the items were registered";
        }
        boolean toTheEnd = absent == listed - first + 1;
        return absent == 1 || toTheEnd ? null : "several items were never registered, with registered ones between them";
    }

    /** Repairs one entry. The caller checks afterwards that the registry finds it. */
    public void repair(ResourceKey<T> held, Fault fault, Registrar<T> registrar) throws ReflectiveOperationException {
        switch (fault) {
            case HASH -> {
                refile(byKey);
                refile(infos);
            }
            case SECOND_KEY -> {
                Holder.Reference<T> holder = registry.getHolder(held.location()).orElseThrow();
                byKey.put(held, holder);
                infos.put(held, infos.get(holder.key()));
            }
            case ABSENT -> registrar.register(held);
            default -> throw new IllegalArgumentException("no repair for " + fault);
        }
    }

    /** Files every entry again by its key's hash now. Removing just the lost one can miss it, which lists it twice. */
    private static <K, V> void refile(Map<K, V> map) {
        List<Map.Entry<K, V>> entries = new ArrayList<>(map.size());
        map.forEach((key, value) -> entries.add(Map.entry(key, value)));
        map.clear();
        entries.forEach(entry -> map.put(entry.getKey(), entry.getValue()));
    }
}
