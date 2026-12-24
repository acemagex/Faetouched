package net.faetouched.fixes.fix.create;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.faetouched.fixes.core.FixesMixinPlugin;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

/**
 * Fix {@code create_item_rescue}, second half: a Create entry that came up empty at its own holder. Called only where
 * {@code DeferredHolder.value} is about to throw "Trying to access unbound value". It always writes down what the
 * registry holds, asks by key and by name, and asks both again for a moment. The cause is unknown, so the record matters
 * as much as the repair.
 */
public final class HolderRescue {

    private static final String TAG = "create_item_rescue: ";
    private static final int MAX_THREADS = 5;
    private static final int MAX_FRAMES = 12;
    /** Code that asks too early and catches the error could come here often: then the records and the waiting end. */
    private static final int MAX_RECORDS = 20;
    private static final int MAX_RECORDS_OF_ONE = 2;
    private static final int MAX_LINES_OF_ONE = 10;
    private static final long WAIT_NANOS = 50_000_000L;
    private static final long PAUSE_NANOS = 2_000_000L;

    private static final AtomicInteger THROWS = new AtomicInteger();
    private static final Map<ResourceKey<?>, Integer> THROWS_OF_ONE = new ConcurrentHashMap<>();

    private HolderRescue() {
    }

    /** One question to each of the registry's two maps. An error is an answer too, and must not replace the crash's own. */
    private record Look<R>(ResourceKey<R> key, Holder.Reference<R> byKey, Holder.Reference<R> byName, String errors) {

        static <R> Look<R> at(ResourceKey<R> key, Registry<R> registry) {
            StringBuilder errors = new StringBuilder();
            return new Look<>(key, ask(() -> registry.getHolder(key), "key", errors),
                    ask(() -> registry.getHolder(key.location()), "name", errors), errors.toString());
        }

        private static <R> Holder.Reference<R> ask(Supplier<Optional<Holder.Reference<R>>> question, String by,
                StringBuilder errors) {
            try {
                return question.get().orElse(null);
            } catch (RuntimeException | LinkageError e) {
                errors.append(" Asking by ").append(by).append(" failed: ").append(e).append('.');
                return null;
            }
        }

        /** An entry with a value and exactly this name (an alias answers with another one), else null. */
        Holder.Reference<R> usable() {
            return usable(byKey) ? byKey : usable(byName) ? byName : null;
        }

        private boolean usable(Holder.Reference<R> found) {
            return found != null && found.isBound() && found.key().location().equals(key.location());
        }

        boolean byNameOnly() {
            return !usable(byKey) && usable(byName);
        }
    }

    /** The registry's own holder of this entry when it has one with a value, else null: then the caller throws as before. */
    public static <R> Holder<R> retry(ResourceKey<R> key, Registry<R> registry, Holder<R> heldNow) {
        if (!key.location().getNamespace().equals("create")) {
            return null;
        }
        int inAll = THROWS.incrementAndGet();
        int ofThis = THROWS_OF_ONE.merge(key, 1, Integer::sum);
        if (fullRecord(ofThis, inAll)) {
            return rescue(key, registry, heldNow, line -> FixesMixinPlugin.LOG.error(TAG + "{}", line));
        }
        Holder<R> found = registry == null ? null : handOut(Look.at(key, registry));
        if (found == null && ofThis <= MAX_LINES_OF_ONE) {
            FixesMixinPlugin.LOG.error(TAG + "NOT REPAIRED: {} is unbound (time {} for it, {} in all; no full record any more)",
                    key.location(), ofThis, inAll);
        }
        return found;
    }

    static boolean fullRecord(int ofThis, int inAll) {
        return ofThis <= MAX_RECORDS_OF_ONE && inAll <= MAX_RECORDS;
    }

    static <R> Holder<R> rescue(ResourceKey<R> key, Registry<R> registry, Holder<R> heldNow, Consumer<String> log) {
        long thrown = System.nanoTime();
        if (registry == null) {
            log.accept("NOT REPAIRED: " + key.location() + " is unbound, and its registry " + key.registry() + " is not there");
            return null;
        }
        // The two answers first, then the threads: both may have changed by the first log line.
        Look<R> look = Look.at(key, registry);
        try {
            record(look, registry, heldNow, log);
        } catch (RuntimeException | LinkageError e) {
            log.accept("the record failed: " + e);
        }
        int tries = 1;
        if (look.usable() == null) {
            // Counted from here: the record above can take as long as the wait.
            long waitFrom = System.nanoTime();
            do {
                LockSupport.parkNanos(PAUSE_NANOS);
                look = Look.at(key, registry);
                tries++;
            } while (look.usable() == null && System.nanoTime() - waitFrom < WAIT_NANOS);
        }
        String when = " at try " + tries + ", " + (System.nanoTime() - thrown) / 1_000_000 + " ms after the first";
        if (look.usable() == null) {
            log.accept("NOT REPAIRED: neither key nor name gave a usable entry of " + key.location() + "; gave up" + when
                    + ", so the error goes on as without this fix." + look.errors());
            return null;
        }
        log.accept(key.location() + " was found by its " + (look.byNameOnly() ? "name only" : "key") + when);
        return handOut(look);
    }

    private static <R> Holder<R> handOut(Look<R> look) {
        Holder.Reference<R> found = look.usable();
        if (found != null) {
            FixesMixinPlugin.LOG.warn(TAG + "REPAIRED {} ([HOLDER], found by its {}), so the start goes on. {}: please keep "
                    + "this log", look.key().location(), look.byNameOnly() ? "name only" : "key", look.byNameOnly()
                            ? "The registry still does not find it by its key, so tags, recipes or a world can fail later"
                            : "Something is still wrong underneath");
        }
        return found;
    }

    /** What was found, what the maps hold, when the check ran and who else was at work. */
    private static <R> void record(Look<R> look, Registry<R> registry, Holder<R> heldNow, Consumer<String> log) {
        Map<Thread, StackTraceElement[]> stacks = Thread.getAllStackTraces();
        ResourceKey<R> key = look.key();
        log.accept(key.location() + " is unbound to its own holder. The registry finds by its key: "
                + answer(look.byKey(), key) + "; by its name: " + answer(look.byName(), key) + ". The holder's field reads "
                + (heldNow == null ? "empty" : "filled") + " now; key hash " + hash(key)
                + (key.hashCode() == System.identityHashCode(key) ? "." : " (but hashCode gives another).") + look.errors());
        maps(key, registry, log);
        log.accept("thread " + Thread.currentThread().getName() + ", Java " + Runtime.version() + ", "
                + CreateItems.option("ReduceAllocationMerges") + "; the check before this: " + CreateItems.lastCheck()
                + ", this entry " + (CreateItems.wasListed(key) ? "on" : "not on") + " its list; Java options "
                + CreateItems.compilerOptions());
        List<String> others = others(stacks, Thread.currentThread());
        if (others.isEmpty()) {
            log.accept("no other thread was in registry or Create code at this moment");
        }
        others.forEach(log);
    }

    private static <R> String answer(Holder.Reference<R> found, ResourceKey<R> key) {
        if (found == null) {
            return "nothing";
        }
        String under = found.key() == key ? "the same key object"
                : "another key object, " + found.key().location() + " (hash " + hash(found.key()) + ")";
        return "an entry " + (found.isBound() ? "with" : "without") + " a value, under " + under;
    }

    /** What the registry's maps hold, or why one could not be read: an error in one hides none of the others. */
    private static <R> void maps(ResourceKey<R> key, Registry<R> registry, Consumer<String> log) {
        if (!(registry instanceof MappedRegistry<R> mapped)) {
            log.accept("the registry is a " + registry.getClass().getName() + ", so its maps are not read");
            return;
        }
        List<String> parts = new ArrayList<>();
        try {
            for (Supplier<String> part : new ItemRescue<>(mapped).evidence(key)) {
                try {
                    parts.add(part.get());
                } catch (RuntimeException | LinkageError e) {
                    // A ConcurrentModificationException here means another thread is changing the map right now.
                    parts.add("NOT READABLE: " + e);
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            parts.add("the registry's maps are out of reach: " + e);
        }
        log.accept(String.join("; ", parts));
    }

    private static String hash(Object key) {
        return Integer.toHexString(System.identityHashCode(key));
    }

    /** The other threads that are in registry or Create code: one of them may have emptied the holder. */
    static List<String> others(Map<Thread, StackTraceElement[]> stacks, Thread self) {
        List<String> lines = new ArrayList<>();
        stacks.forEach((thread, stack) -> {
            if (thread == self || lines.size() == MAX_THREADS) {
                return;
            }
            StringBuilder frames = new StringBuilder();
            boolean suspect = false;
            for (int i = 0; i < stack.length; i++) {
                String type = stack[i].getClassName();
                suspect |= type.contains(".registries.") || type.contains("MappedRegistry") || type.contains("registrate")
                        || type.startsWith("com.simibubi.create.");
                if (i < MAX_FRAMES) {
                    frames.append(i == 0 ? "" : " < ").append(type).append('.').append(stack[i].getMethodName());
                }
            }
            if (suspect) {
                lines.add("thread " + thread.getName() + " is in " + frames);
            }
        });
        return lines;
    }
}
