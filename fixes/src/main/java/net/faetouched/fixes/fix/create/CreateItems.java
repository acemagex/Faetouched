package net.faetouched.fixes.fix.create;

import com.google.common.collect.Table;
import com.sun.management.HotSpotDiagnosticMXBean;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

import net.faetouched.fixes.core.FixesMixinPlugin;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Fix {@code create_item_rescue}: compares Registrate's list of Create items with the item registry, logs what is
 * missing ({@link ItemAudit}) and repairs the states it knows ({@link ItemRescue}). Create and its nested Registrate
 * are read by reflection, so the build needs neither. The holders are never asked for their value: that would bind
 * them earlier than Create does.
 */
public final class CreateItems {

    private static final String CREATE = "com.simibubi.create.Create";
    private static final String TAG = "create_item_rescue: ";

    private static volatile Check lastCheck = new Check("not run", 0, Map.of());
    private static volatile List<ItemAudit.Listed> lastListed = List.of();

    private CreateItems() {
    }

    /** What the check found, and when: at which nano time, and after how many runs of each garbage collector. */
    private record Check(String result, long nanos, Map<String, Long> collections) {
        static Check now(String result) {
            return new Check(result, System.nanoTime(), collections());
        }
    }

    /** What the check found, for a record made after it. */
    static String lastCheck() {
        Check check = lastCheck;
        if (check.nanos() == 0) {
            return check.result();
        }
        StringBuilder line = new StringBuilder(check.result()).append(", ")
                .append((System.nanoTime() - check.nanos()) / 1_000_000).append(" ms before this line; collections since:");
        // Named one by one: only some of them move objects.
        collections().forEach((name, count) -> line.append(' ').append(name).append(' ')
                .append(count - check.collections().getOrDefault(name, 0L)).append(','));
        return line.toString();
    }

    /** Empty when Java does not say: a healthy start must not stop over it. */
    private static Map<String, Long> collections() {
        Map<String, Long> counts = new TreeMap<>();
        try {
            for (GarbageCollectorMXBean collector : ManagementFactory.getGarbageCollectorMXBeans()) {
                counts.put(collector.getName(), collector.getCollectionCount());
            }
        } catch (RuntimeException | LinkageError e) {
            counts.clear();
        }
        return counts;
    }

    /** The one line every start gets. An empty list would make "nothing missing" worthless, so it says how long it was. */
    static String summary(int missing, int listed) {
        return missing + " of " + listed + " Create items missing from the item registry"
                + (listed == 0 ? ": the list was EMPTY, so this check proves nothing" : "");
    }

    /** Whether the check looked this key up. */
    static boolean wasListed(Object key) {
        return lastListed.stream().anyMatch(item -> item.key() == key);
    }

    /** A repair that began and failed. The start must stop: a world opened without some items would lose them. */
    private static final class RepairFailed extends IllegalStateException {
        RepairFailed(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /** One line when the registry finds every Create item, which it does on every healthy start. */
    public static void check() {
        try {
            Object registrate = registrate(Class.forName(CREATE));
            List<ItemAudit.Listed> listed = listed(registrate, Registries.ITEM);
            MappedRegistry<Item> registry = (MappedRegistry<Item>) BuiltInRegistries.ITEM;
            List<ItemAudit.Missing> missing = missing(listed, registry);
            lastListed = listed;
            String summary = summary(missing.size(), listed.size());
            lastCheck = Check.now(summary);
            if (listed.isEmpty()) {
                FixesMixinPlugin.LOG.warn(TAG + "{}", summary);
            } else {
                FixesMixinPlugin.LOG.info(TAG + "{}", summary);
            }
            if (!missing.isEmpty()) {
                record(missing, listed.size(), registry);
                rescue(missing, listed, registry, registrate);
            }
        } catch (RepairFailed e) {
            throw e;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            lastCheck = Check.now("stopped by " + e);
            FixesMixinPlugin.LOG.error(TAG + "stopped by an error before any repair; the start goes on without it", e);
        }
    }

    private static List<ItemAudit.Missing> missing(List<ItemAudit.Listed> listed, MappedRegistry<Item> registry) {
        return ItemAudit.missing(listed,
                key -> registry.getHolder(itemKey(key)).orElse(null),
                item -> registry.getHolder(itemKey(item.key()).location()).map(Holder.Reference::key).orElse(null));
    }

    private static void record(List<ItemAudit.Missing> missing, int listed, MappedRegistry<Item> registry) {
        for (String line : ItemAudit.report(missing, listed)) {
            FixesMixinPlugin.LOG.error(TAG + "{}", line);
        }
        FixesMixinPlugin.LOG.error(TAG + "{} items in the registry, thread {}, Java {}, {}; Java options {}",
                registry.size(), Thread.currentThread().getName(), Runtime.version(),
                option("ReduceAllocationMerges"), compilerOptions());
    }

    private static void rescue(List<ItemAudit.Missing> missing, List<ItemAudit.Listed> listed,
            MappedRegistry<Item> registry, Object registrate) throws ReflectiveOperationException {
        ItemRescue<Item> rescue = new ItemRescue<>(registry);
        List<ItemRescue.Fault> faults = new ArrayList<>(missing.size());
        for (ItemAudit.Missing item : missing) {
            faults.add(rescue.faultOf(itemKey(item.item().key())));
        }
        String refusal = ItemRescue.refusal(faults, missing.get(0).place(), listed.size());
        if (refusal != null) {
            FixesMixinPlugin.LOG.error(TAG + "not repaired ({}): {}. If Create needs one of these items now, the start stops",
                    new TreeSet<>(faults), refusal);
            for (int i = 0, logged = 0; i < faults.size() && logged < ItemAudit.MAX_LINES; i++) {
                if (faults.get(i) == ItemRescue.Fault.UNKNOWN) {
                    FixesMixinPlugin.LOG.error(TAG + "{}", rescue.traces(itemKey(missing.get(i).item().key())));
                    logged++;
                }
            }
            return;
        }
        int left;
        try {
            for (int i = 0; i < missing.size(); i++) {
                rescue.repair(itemKey(missing.get(i).item().key()), faults.get(i),
                        key -> register(registrate, key, registry));
            }
            forgetAir();
            left = missing(listed, registry).size();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            throw new RepairFailed(TAG + "the repair failed, so the start stops", e);
        }
        if (left > 0) {
            throw new RepairFailed(TAG + "the repair did not work, so the start stops; still missing: " + left, null);
        } else {
            FixesMixinPlugin.LOG.warn(TAG + "REPAIRED {} missing Create item(s) ({}), so the start goes on. "
                    + "Something is still wrong underneath: please keep this log", missing.size(), new TreeSet<>(faults));
        }
    }

    /** Has Registrate register one of its items now, as it does in the item event, callbacks included. */
    private static void register(Object registrate, ResourceKey<Item> key, MappedRegistry<Item> registry)
            throws ReflectiveOperationException {
        Object registration = ((Table<?, ?, ?>) field(registrate, "registrations").get(registrate))
                .get(Registries.ITEM, key.location().getPath());
        Constructor<RegisterEvent> event = RegisterEvent.class.getDeclaredConstructor(ResourceKey.class, Registry.class);
        event.setAccessible(true);
        Method register = registration.getClass().getDeclaredMethod("register", RegisterEvent.class);
        register.setAccessible(true);
        register.invoke(registration, event.newInstance(Registries.ITEM, registry));
    }

    /**
     * A block asked for its item too early remembers air for good, and Create asks some of its blocks at the end of
     * the item event. Those that have an item by now are made to look it up again.
     */
    private static void forgetAir() throws ReflectiveOperationException {
        Field cached = Block.class.getDeclaredField("item");
        cached.setAccessible(true);
        for (Block block : BuiltInRegistries.BLOCK) {
            if (cached.get(block) == Items.AIR && Item.byBlock(block) != Items.AIR) {
                cached.set(block, null);
            }
        }
    }

    static Object registrate(Class<?> create) throws ReflectiveOperationException {
        Field field = create.getDeclaredField("REGISTRATE");
        field.setAccessible(true);
        return field.get(null);
    }

    /** A field of the object's class or of one it extends: Create's registrate is a subclass of Registrate's. */
    private static Field field(Object owner, String name) throws NoSuchFieldException {
        for (Class<?> c = owner.getClass(); c != null; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                if (field.getName().equals(name)) {
                    field.setAccessible(true);
                    return field;
                }
            }
        }
        throw new NoSuchFieldException(name);
    }

    /** Registrate's entries of one kind, in the order it registers them. */
    static List<ItemAudit.Listed> listed(Object registrate, ResourceKey<?> kind) throws ReflectiveOperationException {
        Collection<?> entries = (Collection<?>) registrate.getClass().getMethod("getAll", ResourceKey.class)
                .invoke(registrate, kind);
        List<ItemAudit.Listed> listed = new ArrayList<>(entries.size());
        for (Object entry : entries) {
            ResourceKey<?> key = ((Holder<?>) entry).unwrapKey().orElseThrow();
            listed.add(new ItemAudit.Listed(key.location().toString(), key));
        }
        return listed;
    }

    /** What a Java option is really set to, whether or not the launch named it. Java hides a diagnostic one until unlocked. */
    static String option(String name) {
        try {
            HotSpotDiagnosticMXBean options = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
            return name + "=" + options.getVMOption(name).getValue();
        } catch (IllegalArgumentException e) {
            return name + " hidden (at its default) or not in this Java";
        } catch (RuntimeException | LinkageError e) {
            return name + " not readable (" + e + ")";
        }
    }

    /** The launch's -XX options, which hold every switch for the compiler and the object layout. */
    static List<String> compilerOptions() {
        return compilerOptions(ManagementFactory.getRuntimeMXBean().getInputArguments());
    }

    static List<String> compilerOptions(List<String> jvmArguments) {
        return jvmArguments.stream().filter(argument -> argument.startsWith("-XX:") && !argument.contains("Path="))
                .toList();
    }

    @SuppressWarnings("unchecked")
    private static ResourceKey<Item> itemKey(Object key) {
        return (ResourceKey<Item>) key;
    }
}
