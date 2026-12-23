package net.faetouched.fixes.fix.create;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.faetouched.fixes.core.FixesMixinPlugin;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

/**
 * Fix {@code create_item_rescue}, second half: a Create entry whose own holder came up empty although the registry has
 * the entry. Called only where {@code DeferredHolder.value} is about to throw "Trying to access unbound value".
 */
public final class HolderRescue {

    private static final String TAG = "create_item_rescue: ";
    private static final int MAX_THREADS = 5;
    private static final int MAX_FRAMES = 12;

    private HolderRescue() {
    }

    /** The registry's own holder of this key when it has one with a value, else null: then the caller throws as before. */
    public static <R> Holder<R> retry(ResourceKey<R> key, Registry<R> registry, Holder<R> heldNow) {
        if (registry == null || !key.location().getNamespace().equals("create")) {
            return null;
        }
        Holder.Reference<R> found = registry.getHolder(key).orElse(null);
        if (found == null || !found.isBound()) {
            return null;
        }
        // Before the first log line: another thread at work here may be gone after it.
        Map<Thread, StackTraceElement[]> stacks = Thread.getAllStackTraces();
        FixesMixinPlugin.LOG.error(TAG + "{} was unbound to its own holder, but the registry has it. The holder's field "
                + "reads {} now; key hash {}, the registry's key is {}, {} entries, thread {}, Java {}, {}; the check before "
                + "this: {}, this entry {} its list; Java options {}", key.location(), heldNow == null ? "empty" : "filled",
                Integer.toHexString(System.identityHashCode(key)), found.key() == key ? "the same" : "another",
                registry.size(), Thread.currentThread().getName(), Runtime.version(),
                CreateItems.option("ReduceAllocationMerges"), CreateItems.lastCheck(),
                CreateItems.wasListed(key) ? "on" : "not on", CreateItems.compilerOptions());
        List<String> others = others(stacks, Thread.currentThread());
        if (others.isEmpty()) {
            FixesMixinPlugin.LOG.error(TAG + "no other thread is in registry or Create code at this moment");
        }
        for (String line : others) {
            FixesMixinPlugin.LOG.error(TAG + "{}", line);
        }
        FixesMixinPlugin.LOG.warn(TAG + "REPAIRED {} ([HOLDER]), so the start goes on. Something is still wrong "
                + "underneath: please keep this log", key.location());
        return found;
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
