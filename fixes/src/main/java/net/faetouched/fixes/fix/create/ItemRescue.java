package net.faetouched.fixes.fix.create;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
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
    private final Map<?, ?> unregistered;

    @SuppressWarnings("unchecked")
    public ItemRescue(MappedRegistry<T> registry) throws ReflectiveOperationException {
        this.registry = registry;
        this.byKey = (Map<ResourceKey<T>, Holder.Reference<T>>) read(registry, "byKey");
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
        List<Map.Entry<ResourceKey<T>, Holder.Reference<T>>> entries = new ArrayList<>(1);
        for (Map.Entry<ResourceKey<T>, Holder.Reference<T>> entry : byKey.entrySet()) {
            if (entry.getKey().location().equals(name)) {
                entries.add(entry);
            }
        }
        Holder.Reference<T> named = registry.getHolder(name).orElse(null);
        if (named == null) {
            boolean trace = !entries.isEmpty() || registry.holders().anyMatch(holder -> holder.key().location().equals(name));
            boolean waiting = unregistered != null && !unregistered.isEmpty();
            return trace || waiting ? Fault.UNKNOWN : Fault.ABSENT;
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
                Holder.Reference<T> holder = registry.getHolder(held.location()).orElseThrow();
                // The iterator reaches the lost entry without its hash; left in, it would be listed twice.
                for (Iterator<ResourceKey<T>> keys = byKey.keySet().iterator(); keys.hasNext();) {
                    if (keys.next() == held) {
                        keys.remove();
                    }
                }
                byKey.put(held, holder);
            }
            case SECOND_KEY -> byKey.put(held, registry.getHolder(held.location()).orElseThrow());
            case ABSENT -> registrar.register(held);
            default -> throw new IllegalArgumentException("no repair for " + fault);
        }
    }
}
