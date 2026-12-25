package net.faetouched.fixes.fix.registrate;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.stream.Collectors;

import net.minecraft.resources.ResourceKey;
import net.neoforged.fml.ModLoadingContext;

/**
 * Every entry any registrate was asked to take, with the mod and thread that asked. A registrate's own table can lose
 * an entry when two threads write to it, and then agrees with the registry that nothing is missing; this list is
 * written before the table and safe for threads, so it can say what is.
 */
public final class RegistrateWrites {

    /**
     * @param owner        the registrate's mod ID
     * @param registration what the table was given, which can still register the entry
     * @param mod          the mod being constructed on this thread, not always the owner
     * @param thread       its number: all of FML's workers can bear one name
     */
    public record Write(String owner, ResourceKey<?> type, String name, Object registration, String mod, long thread,
            long nanos) {

        public String writer() {
            return mod + " on thread " + thread;
        }
    }

    private static final Queue<Write> WRITES = new ConcurrentLinkedQueue<>();

    private RegistrateWrites() {
    }

    public static void note(String owner, ResourceKey<?> type, String name, Object registration) {
        WRITES.add(new Write(owner, type, name, registration, ModLoadingContext.get().getActiveNamespace(),
                Thread.currentThread().threadId(), System.nanoTime()));
    }

    /** What this mod's registrate was asked to take, of every type. */
    public static List<Write> to(String owner) {
        return WRITES.stream().filter(write -> write.owner().equals(owner)).toList();
    }

    /** Who wrote how much, such as "create on thread 41: 700, createdeco on thread 43: 112". */
    public static String writers(List<Write> writes) {
        Map<String, Long> counts = writes.stream()
                .collect(Collectors.groupingBy(Write::writer, TreeMap::new, Collectors.counting()));
        return counts.entrySet().stream().map(entry -> entry.getKey() + ": " + entry.getValue())
                .collect(Collectors.joining(", "));
    }

    /** Who asked for an entry, and who else was writing to the same registrate closest to that moment. */
    public static String story(Write write, List<Write> writes) {
        Optional<Write> beside = writes.stream().filter(other -> other.thread() != write.thread())
                .min(Comparator.comparingLong(other -> Math.abs(other.nanos() - write.nanos())));
        return "asked for by " + write.writer() + "; " + beside.map(other -> other.writer() + " wrote "
                + other.type().location().getPath() + " " + other.name() + " "
                + Math.abs(other.nanos() - write.nanos()) / 1_000 + " microseconds "
                + (other.nanos() < write.nanos() ? "before" : "after") + " it")
                .orElse("no other thread wrote to this list");
    }
}
