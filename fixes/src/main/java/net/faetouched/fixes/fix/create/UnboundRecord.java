package net.faetouched.fixes.fix.create;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.faetouched.fixes.core.FixesMixinPlugin;
import net.faetouched.fixes.fix.registrate.RegistrateWrites;
import net.faetouched.fixes.fix.registrate.RegistrateWrites.Write;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

/**
 * Fix {@code create_item_rescue}, second half: called where {@code DeferredHolder.value} is about to throw "Trying to
 * access unbound value" for a Create entry. It only writes down whether the entry was ever asked for, by whom, and what
 * the registry says of it. Nothing can be handed out here: a lost entry was never registered under any key or name.
 */
public final class UnboundRecord {

    private static final String TAG = "create_item_rescue: ";
    private static final int MAX_THREADS = 5;
    private static final int MAX_FRAMES = 12;
    /** Code that asks too early and catches the error could come here often. */
    private static final int MAX_RECORDS = 20;
    private static final int MAX_RECORDS_OF_ONE = 2;

    private static final AtomicInteger THROWS = new AtomicInteger();
    private static final Map<ResourceKey<?>, Integer> THROWS_OF_ONE = new ConcurrentHashMap<>();

    private UnboundRecord() {
    }

    public static <R> void write(ResourceKey<R> key, Registry<R> registry, Holder<R> heldNow) {
        if (key.location().getNamespace().equals("create")
                && due(THROWS_OF_ONE.merge(key, 1, Integer::sum), THROWS.incrementAndGet())) {
            write(key, registry, heldNow, line -> FixesMixinPlugin.LOG.error(TAG + "{}", line));
        }
    }

    static boolean due(int ofThis, int inAll) {
        return ofThis <= MAX_RECORDS_OF_ONE && inAll <= MAX_RECORDS;
    }

    /** An error in here must not replace the one about to be thrown. */
    static <R> void write(ResourceKey<R> key, Registry<R> registry, Holder<R> heldNow, Consumer<String> log) {
        try {
            Map<Thread, StackTraceElement[]> stacks = Thread.getAllStackTraces();
            log.accept(key.location() + " is unbound. The registry finds "
                    + (registry == null ? "nothing: there is no registry " + key.registry()
                            : answer(() -> registry.getHolder(key), key) + " by its key and "
                                    + answer(() -> registry.getHolder(key.location()), key) + " by its name")
                    + "; the holder's field reads " + (heldNow == null ? "empty" : "filled") + " now");
            log.accept(asked(key, RegistrateWrites.to(key.location().getNamespace())));
            log.accept("thread " + Thread.currentThread().getName() + ", Java " + Runtime.version()
                    + "; the check before this: " + CreateItems.lastCheck());
            others(stacks, Thread.currentThread()).forEach(log);
        } catch (RuntimeException | LinkageError e) {
            log.accept("the record failed: " + e);
        }
    }

    static String asked(ResourceKey<?> key, List<Write> writes) {
        return writes.stream()
                .filter(write -> write.type().location().equals(key.registry())
                        && write.name().equals(key.location().getPath()))
                .findFirst().map(write -> "it was " + RegistrateWrites.story(write, writes))
                .orElse("no registrate was ever asked to take it");
    }

    private static <R> String answer(Supplier<Optional<Holder.Reference<R>>> question, ResourceKey<R> key) {
        try {
            return question.get().map(found -> (found.isBound() ? "an entry" : "an entry without a value")
                    + (found.key() == key ? "" : " under another key object, " + found.key().location()))
                    .orElse("nothing");
        } catch (RuntimeException | LinkageError e) {
            return "an error (" + e + ")";
        }
    }

    /** The other threads that are in registry or Create code at this moment. */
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
