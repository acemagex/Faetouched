package net.faetouched.faults;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.MappedRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Gives one Create item the fault named by {@code -Dfaetouched.fault}, just before Create builds its advancements, so
 * {@code create_item_rescue} can be proved on a real server: hash, key, absent, tail, broken or half, or, striking after
 * the early check, holder, late, gone or lost. For tests only.
 */
@Mod("faetouched_faults")
public final class FaultMod {

    private static final Logger LOG = LoggerFactory.getLogger("faetouched_faults");
    private static final String FAULT = System.getProperty("faetouched.fault", "none");
    private static final ResourceLocation ITEM =
            ResourceLocation.parse(System.getProperty("faetouched.fault.item", "create:chocolate_bucket"));
    private static final Set<ResourceLocation> SKIPPED = new HashSet<>();
    private static boolean reached;
    private static int retried;
    private static volatile boolean armed;

    public FaultMod(IEventBus bus) {
        bus.addListener(EventPriority.HIGHEST, FaultMod::beforeAdvancements);
        bus.addListener(FaultMod::afterRegistration);
    }

    /**
     * Whether Registrate must skip this entry now. Each is skipped once, so a later try goes through, but with the
     * fault "broken" (a tail) the last of them fails then.
     */
    public static boolean skip(ResourceKey<?> kind, ResourceLocation name) {
        if (kind != Registries.ITEM || !name.getNamespace().equals(ITEM.getNamespace())) {
            return false;
        }
        reached |= name.equals(ITEM);
        boolean chosen = FAULT.equals("absent") && name.equals(ITEM) || (FAULT.equals("tail") || FAULT.equals("broken")) && reached;
        if (!chosen || SKIPPED.add(name)) {
            return chosen;
        }
        if (FAULT.equals("broken") && ++retried == SKIPPED.size()) {
            throw new IllegalStateException("made to fail: " + name);
        }
        return false;
    }

    /**
     * Whether this holder must lose what it just looked up. Once, right after the check. With the fault "holder" the
     * registry stays whole; with the others it now lacks the entry too: by its key only ("late"), for a moment ("gone") or
     * for good ("lost").
     */
    public static boolean forget(ResourceKey<?> key) {
        if (!armed || !key.isFor(Registries.ITEM) || !key.location().equals(ITEM)) {
            return false;
        }
        armed = false;
        MappedRegistry<Item> items = (MappedRegistry<Item>) BuiltInRegistries.ITEM;
        ResourceKey<Item> item = ResourceKey.create(Registries.ITEM, ITEM);
        try {
            switch (FAULT) {
                case "late" -> Faults.hashOfHolder(items, item, false);
                case "gone" -> backLater(Faults.gone(items, item));
                case "lost" -> Faults.halfRemoved(items, item);
                default -> {
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("the fault could not be made", e);
        }
        return true;
    }

    /** From another thread, once the rescue waits between two looks: how long its record takes before that varies. */
    private static void backLater(Runnable back) {
        Thread asking = Thread.currentThread();
        Thread.ofPlatform().daemon().name("faetouched_faults").start(() -> {
            long end = System.nanoTime() + 5_000_000_000L;
            while (System.nanoTime() < end && !waits(asking.getStackTrace())) {
                Thread.onSpinWait();
            }
            back.run();
        });
    }

    private static boolean waits(StackTraceElement[] stack) {
        return Arrays.stream(stack).anyMatch(frame -> frame.getMethodName().equals("parkNanos"))
                && Arrays.stream(stack).anyMatch(frame -> frame.getClassName().endsWith(".HolderRescue"));
    }

    private static void beforeAdvancements(RegisterEvent event) {
        if (event.getRegistry() != BuiltInRegistries.TRIGGER_TYPES) {
            return;
        }
        MappedRegistry<Item> items = (MappedRegistry<Item>) BuiltInRegistries.ITEM;
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, ITEM);
        try {
            switch (FAULT) {
                case "hash" -> Faults.hash(items, key, false);
                case "key" -> Faults.secondKey(items, key);
                case "half" -> Faults.halfRemoved(items, key);
                case "holder", "late", "gone", "lost" -> armed = true;
                default -> {
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("the fault could not be made", e);
        }
        LOG.info("fault {} on {}: found by key {}, by name {}, skipped {}", FAULT, ITEM, items.containsKey(key),
                items.containsKey(ITEM), SKIPPED.size());
    }

    /** A block that was asked for its item before it had one hands out air for good. */
    private static void afterRegistration(FMLCommonSetupEvent event) {
        List<Block> wrong = BuiltInRegistries.BLOCK.stream()
                .filter(block -> block.asItem() == Items.AIR && Item.byBlock(block) != Items.AIR).toList();
        LOG.info("fault {} on {}: blocks that hand out air instead of their item: {} {}", FAULT, ITEM, wrong.size(), wrong);
    }
}
