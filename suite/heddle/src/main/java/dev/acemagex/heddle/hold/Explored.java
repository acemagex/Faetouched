package dev.acemagex.heddle.hold;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongPredicate;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.Optional;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.LongFunction;

/**
 * Which chunks of a level have been generated whole, asked without loading or making any (0.22.0): one that is loaded
 * now, or one the save holds as full, read on the game's own storage thread. An unknown chunk counts as missing until
 * its answer is in; a missing one is looked up again after {@link #RECHECK} ticks, since a player may have walked there.
 * One that exists is remembered. Server thread only, except the answers.
 */
final class Explored {

    /** How long a chunk found missing is taken as missing. */
    static final int RECHECK = 200;
    /** Its lookup is out: not asked again until the answer is in. */
    private static final long ASKED = Long.MAX_VALUE;

    /** {@code full} is empty when the save could not be read, which says nothing about the chunk. */
    private record Answer(long chunk, Optional<Boolean> full) { }

    private final LongPredicate loaded;
    private final LongFunction<CompletableFuture<Boolean>> saved;
    private final LongSet full = new LongOpenHashSet();
    /** Chunks the save answered about and does not hold as full. */
    private final LongSet nowhere = new LongOpenHashSet();
    /** A chunk not known to exist, and the tick from which it may be looked up again. */
    private final Long2LongOpenHashMap again = new Long2LongOpenHashMap();
    private final Queue<Answer> answers = new ConcurrentLinkedQueue<>();
    private long tick;

    /**
     * @param loaded whether a chunk is loaded as a full chunk now
     * @param saved  whether the save holds it as a full chunk; may answer on another thread, or fail
     */
    Explored(final LongPredicate loaded, final LongFunction<CompletableFuture<Boolean>> saved) {
        this.loaded = loaded;
        this.saved = saved;
    }

    /** Takes in the answers that came; true if there were any. A chunk that was loaded meanwhile stays known whatever they say. */
    boolean tick(final long now) {
        tick = now;
        boolean any = false;
        for (Answer a = answers.poll(); a != null; a = answers.poll()) {
            any = true;
            if (a.full().orElse(false) || full.contains(a.chunk())) {
                found(a.chunk());
                continue;
            }
            again.put(a.chunk(), now + RECHECK);
            if (a.full().isPresent()) nowhere.add(a.chunk());
            else nowhere.remove(a.chunk());
        }
        return any;
    }

    /** Whether it exists as far as is known; an unknown one is looked up. */
    boolean exists(final long chunk) {
        if (full.contains(chunk)) return true;
        if (loaded.test(chunk)) {
            found(chunk);
            return true;
        }
        if (again.getOrDefault(chunk, 0L) <= tick) {
            again.put(chunk, ASKED);
            saved.apply(chunk).whenComplete((yes, failed) -> answers.add(new Answer(chunk, failed == null ? Optional.of(yes) : Optional.empty())));
        }
        return false;
    }

    /** Whether the save was read and does not hold it: false while the answer is out, and when the save could not be read. */
    boolean absent(final long chunk) {
        return !exists(chunk) && nowhere.contains(chunk);
    }

    /** Whether some chunk that was asked about is not known to exist, so asking again later may give another answer. */
    boolean unsure() {
        return !again.isEmpty();
    }

    private void found(final long chunk) {
        full.add(chunk);
        nowhere.remove(chunk);
        again.remove(chunk);
    }
}
