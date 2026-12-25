package net.faetouched.faults;

import java.util.List;
import java.util.Queue;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicReference;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModLoadingContext;
import org.slf4j.Logger;

/**
 * Watches the race for Create's item list (Registrate's table, a plain map). Every entry the list is asked to take is
 * noted with the mod and thread that asked, and compared with the registry once items are registered. With the fault
 * "race" two threads about to write wait for each other first, up to a millisecond, so that their writes, which are left
 * exactly as they are, fall together often instead of rarely.
 */
public final class Race {

    private record Asked(ResourceKey<?> type, String name, String mod, long thread) {
        String writer() {
            return mod + " on thread " + thread;
        }
    }

    private static final class Meeting {
        private final Thread first = Thread.currentThread();
        private volatile boolean met;
    }

    private static final long PATIENCE = 1_000_000;
    private static final Queue<Asked> ASKED = new ConcurrentLinkedQueue<>();
    private static final AtomicReference<Meeting> WAITING = new AtomicReference<>();

    private Race() {
    }

    /** Just before Create's list takes an entry. */
    public static void beforeWrite(ResourceKey<?> type, String name, boolean meet) {
        ASKED.add(new Asked(type, name, ModLoadingContext.get().getActiveNamespace(), Thread.currentThread().threadId()));
        if (meet) {
            meet();
        }
    }

    private static void meet() {
        Meeting other = WAITING.getAndSet(null);
        if (other != null && other.first != Thread.currentThread()) {
            other.met = true;
            return;
        }
        Meeting mine = new Meeting();
        WAITING.set(mine);
        long end = System.nanoTime() + PATIENCE;
        while (!mine.met && System.nanoTime() < end) {
            Thread.onSpinWait();
        }
        WAITING.compareAndSet(mine, null);
    }

    /** After the item event. The count is the registry's own, not the list's. */
    static void report(Logger log) {
        report(log, "items", Registries.ITEM, BuiltInRegistries.ITEM);
        report(log, "blocks", Registries.BLOCK, BuiltInRegistries.BLOCK);
        TreeMap<String, Integer> writers = new TreeMap<>();
        ASKED.forEach(asked -> writers.merge(asked.writer(), 1, Integer::sum));
        log.info("RACE writers to Create's list: {}", writers);
    }

    private static void report(Logger log, String what, ResourceKey<?> type, Registry<?> registry) {
        List<Asked> asked = ASKED.stream().filter(one -> one.type() == type).toList();
        List<String> lost = asked.stream()
                .filter(one -> !registry.containsKey(ResourceLocation.fromNamespaceAndPath("create", one.name())))
                .map(one -> one.name() + " (asked by " + one.writer() + ")").toList();
        long inRegistry = registry.keySet().stream().filter(id -> id.getNamespace().equals("create")).count();
        log.info("RACE {}: {} in the registry, {} asked for, {} LOST {}", what, inRegistry, asked.size(), lost.size(), lost);
    }
}
