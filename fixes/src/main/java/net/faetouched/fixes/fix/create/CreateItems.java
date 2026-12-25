package net.faetouched.fixes.fix.create;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import net.faetouched.fixes.core.FixesMixinPlugin;
import net.faetouched.fixes.fix.registrate.RegistrateWrites;
import net.faetouched.fixes.fix.registrate.RegistrateWrites.Write;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Fix {@code create_item_rescue}: compares what Create's registrate was asked to take with what the block and item
 * registries hold, names what was lost and who was writing then, and registers a lost item after all. Once everything is
 * registered it looks up every kind of entry, since most losses crash nothing by themselves. The cause it looks for is
 * mended by {@code registrate_table_lock}; this shows when that did not hold.
 */
public final class CreateItems {

    private static final String TAG = "create_item_rescue: ";
    private static final String CREATE = "create";
    private static final int MAX_LINES = 10;

    private static volatile String lastCheck = "not run";

    private CreateItems() {
    }

    /** Has the owner register one of its entries. */
    @FunctionalInterface
    interface Registrar {
        void register(Write lost) throws ReflectiveOperationException;
    }

    /** What the check found, for a record made after it. */
    static String lastCheck() {
        return lastCheck;
    }

    /**
     * Just before Create's advancements. One line on a healthy start. A lost block, or a lost item that cannot be
     * registered, stops the start.
     */
    public static void check() {
        List<Write> writes = RegistrateWrites.to(CREATE);
        List<Write> blocks = missing(writes, Registries.BLOCK, BuiltInRegistries.BLOCK::containsKey);
        List<Write> items = missing(writes, Registries.ITEM, BuiltInRegistries.ITEM::containsKey);
        lastCheck = summary(items.size(), count(writes, Registries.ITEM), blocks.size(), count(writes, Registries.BLOCK),
                RegistrateWrites.writers(writes));
        if (writes.isEmpty()) {
            FixesMixinPlugin.LOG.warn(TAG + "{}", lastCheck);
        } else {
            FixesMixinPlugin.LOG.info(TAG + "{}", lastCheck);
        }
        describe(blocks, writes);
        describe(items, writes);
        stopFor(blocks);
        if (!items.isEmpty()) {
            repair(items, BuiltInRegistries.ITEM::containsKey, CreateItems::register);
            forgetAir();
            FixesMixinPlugin.LOG.warn(TAG + "REPAIRED {} lost Create item(s), so the start goes on. Something still loses "
                    + "entries: please keep this log", items.size());
        }
    }

    /** Before any world can be opened: a world opened without an entry drops every one it holds, for good. */
    public static void checkAll() {
        List<Write> writes = RegistrateWrites.to(CREATE);
        if (writes.isEmpty()) {
            FixesMixinPlugin.LOG.warn(TAG + "NOTHING was noted, so the check of every kind proves nothing");
            return;
        }
        List<Write> lost = latest(writes.stream().filter(write -> !registered(write)).toList());
        describe(lost, writes);
        stopFor(lost);
        FixesMixinPlugin.LOG.info(TAG + "all {} Create entries of {} kinds are in their registries", writes.size(),
                writes.stream().map(Write::type).distinct().count());
    }

    private static boolean registered(Write write) {
        Registry<?> registry = BuiltInRegistries.REGISTRY.get(write.type().location());
        return registry != null && registry.containsKey(id(write));
    }

    static void stopFor(List<Write> lost) {
        if (!lost.isEmpty()) {
            throw new IllegalStateException("Create lost " + lost.size() + " of its entries while the game started, among them "
                    + lost.get(0).type().location().getPath() + " " + id(lost.get(0)) + ". The start stops here because a "
                    + "world opened now would lose them for good. Nothing is damaged: start the game again, and please "
                    + "keep the log");
        }
    }

    static List<Write> missing(List<Write> writes, ResourceKey<?> type, Predicate<ResourceLocation> registered) {
        return latest(writes.stream().filter(write -> write.type() == type && !registered.test(id(write))).toList());
    }

    /**
     * Create asks for {@code weathered_iron_window} twice. The later one replaces the earlier in Registrate's table, and
     * only one can be registered.
     */
    private static List<Write> latest(List<Write> writes) {
        Map<String, Write> latest = new LinkedHashMap<>();
        for (Write write : writes) {
            latest.put(write.type().location() + " " + write.name(), write);
        }
        return List.copyOf(latest.values());
    }

    static String summary(int items, long itemsAsked, int blocks, long blocksAsked, String writers) {
        return items + " of " + itemsAsked + " Create items and " + blocks + " of " + blocksAsked
                + " Create blocks missing from their registries; "
                + (writers.isEmpty() ? "NOTHING was noted, so this check proves nothing" : "written by " + writers);
    }

    /** Registers each lost entry; throws unless the registry then has them all. */
    static void repair(List<Write> lost, Predicate<ResourceLocation> registered, Registrar registrar) {
        try {
            for (Write write : lost) {
                registrar.register(write);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            throw new IllegalStateException(TAG + "a lost item could not be registered, so the start stops", e);
        }
        List<ResourceLocation> left = lost.stream().map(CreateItems::id).filter(id -> !registered.test(id)).toList();
        if (!left.isEmpty()) {
            throw new IllegalStateException(TAG + "still missing after the repair, so the start stops: " + left);
        }
    }

    private static long count(List<Write> writes, ResourceKey<?> type) {
        return writes.stream().filter(write -> write.type() == type).count();
    }

    private static ResourceLocation id(Write write) {
        return ResourceLocation.fromNamespaceAndPath(write.owner(), write.name());
    }

    private static void describe(List<Write> lost, List<Write> writes) {
        for (Write write : lost.subList(0, Math.min(MAX_LINES, lost.size()))) {
            FixesMixinPlugin.LOG.error(TAG + "LOST {} {}: never registered; {}", write.type().location().getPath(),
                    id(write), RegistrateWrites.story(write, writes));
        }
    }

    /** Has Registrate register one of its items now, as it does in the item event, callbacks included. */
    private static void register(Write lost) throws ReflectiveOperationException {
        Constructor<RegisterEvent> event = RegisterEvent.class.getDeclaredConstructor(ResourceKey.class, Registry.class);
        event.setAccessible(true);
        Method register = lost.registration().getClass().getDeclaredMethod("register", RegisterEvent.class);
        register.setAccessible(true);
        try {
            register.invoke(lost.registration(), event.newInstance(Registries.ITEM, BuiltInRegistries.ITEM));
        } catch (InvocationTargetException e) {
            throw new IllegalStateException(id(lost).toString(), e.getCause());
        }
    }

    /**
     * A block asked for its item too early remembers air for good, and Create asks some of its blocks at the end of
     * the item event. Those that have an item by now are made to look it up again.
     */
    private static void forgetAir() {
        try {
            Field cached = Block.class.getDeclaredField("item");
            cached.setAccessible(true);
            for (Block block : BuiltInRegistries.BLOCK) {
                if (cached.get(block) == Items.AIR && Item.byBlock(block) != Items.AIR) {
                    cached.set(block, null);
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(TAG + "blocks may hand out air for a repaired item, so the start stops", e);
        }
    }
}
