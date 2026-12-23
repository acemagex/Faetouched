package net.faetouched.fixes.fix.create;

import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import net.faetouched.fixes.core.FixesMixinPlugin;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

/**
 * Fix {@code create_item_audit}: reads Registrate's list of Create items and runs {@link ItemAudit} on it.
 * Create and its nested Registrate are read by reflection, so the build needs neither. The holders are never
 * asked for their value: that would bind them earlier than Create does.
 */
public final class CreateItems {

    private static final String CREATE = "com.simibubi.create.Create";

    private CreateItems() {
    }

    /** Logs the Create items the item registry cannot find; silent when there are none. */
    public static void audit() {
        try {
            List<ItemAudit.Listed> listed = listed(Class.forName(CREATE), Registries.ITEM);
            Registry<Item> registry = BuiltInRegistries.ITEM;
            List<ItemAudit.Missing> missing = ItemAudit.missing(listed,
                    key -> registry.getHolder(itemKey(key)).orElse(null),
                    item -> registry.getHolder(itemKey(item.key()).location()).map(Holder.Reference::key).orElse(null));
            if (!missing.isEmpty()) {
                for (String line : ItemAudit.report(missing, listed.size())) {
                    FixesMixinPlugin.LOG.error("create_item_audit: {}", line);
                }
                FixesMixinPlugin.LOG.error("create_item_audit: {} items in the registry, thread {}, Java {}, "
                        + "compact object headers {}", registry.size(), Thread.currentThread().getName(),
                        Runtime.version(), compactHeaders(ManagementFactory.getRuntimeMXBean().getInputArguments()));
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            FixesMixinPlugin.LOG.warn("create_item_audit: could not compare Create's items with the registry", e);
        }
    }

    /** Registrate's entries of one kind, in the order it registers them. */
    static List<ItemAudit.Listed> listed(Class<?> create, ResourceKey<?> kind) throws ReflectiveOperationException {
        Field field = create.getDeclaredField("REGISTRATE");
        field.setAccessible(true);
        Object registrate = field.get(null);
        Collection<?> entries = (Collection<?>) registrate.getClass().getMethod("getAll", ResourceKey.class)
                .invoke(registrate, kind);
        List<ItemAudit.Listed> listed = new ArrayList<>(entries.size());
        for (Object entry : entries) {
            ResourceKey<?> key = ((Holder<?>) entry).unwrapKey().orElseThrow();
            listed.add(new ItemAudit.Listed(key.location().toString(), key));
        }
        return listed;
    }

    /** "on" or "off" as the launch arguments say, else "not set". */
    static String compactHeaders(List<String> jvmArguments) {
        String state = "not set";
        for (String argument : jvmArguments) {
            if (argument.equals("-XX:+UseCompactObjectHeaders")) {
                state = "on";
            } else if (argument.equals("-XX:-UseCompactObjectHeaders")) {
                state = "off";
            }
        }
        return state;
    }

    @SuppressWarnings("unchecked")
    private static ResourceKey<Item> itemKey(Object key) {
        return (ResourceKey<Item>) key;
    }
}
