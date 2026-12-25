package dev.acemagex.cantrip.engine;

import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.heddle.api.Condition;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

/** Which of a creature's behaviours answers what is done to it, and when each may again (0.11.0). Names no world. */
public final class Answers {

    /**
     * What hurt a creature in one tick.
     *
     * @param by    who struck first
     * @param pulse whether all of it was a status's, a zone's or a pool's
     */
    public record Blow(Set<ResourceLocation> elements, UUID by, double dealt, boolean pulse) {

        /** Two of one tick are one: a spell of two elements hurts twice, and is answered once. */
        public Blow and(final Blow next) {
            final Set<ResourceLocation> both = new HashSet<>(elements);
            both.addAll(next.elements);
            return new Blow(Set.copyOf(both), by, dealt + next.dealt, pulse && next.pulse);
        }
    }

    /** When each of a creature's may answer again, by its place in the file. Never saved: a creature that comes back is rested. */
    private final Map<UUID, Map<Integer, Long>> rests = new HashMap<>();

    /**
     * Asks them in the file's order; the first that does something is the answer, and those after it are not asked.
     *
     * @param of    the elements it is done with
     * @param holds whether a condition is true of the creature now
     * @param does  asks the behaviour itself: whether it did anything
     */
    public Optional<Defs.Behaviour> ask(final UUID who, final List<Defs.Behaviour> all, final Set<ResourceLocation> of, final long now, final RandomSource random,
            final Predicate<Condition> holds, final Predicate<Defs.Behaviour> does) {
        for (int i = 0; i < all.size(); i++) {
            final Defs.Behaviour b = all.get(i);
            if (rests.getOrDefault(who, Map.of()).getOrDefault(i, now) > now) continue;
            if (!b.elements().isEmpty() && b.elements().stream().noneMatch(of::contains)) continue;
            if (b.when().isPresent() && !holds.test(b.when().get())) continue;
            if (b.chance() < 100 && random.nextInt(100) >= b.chance()) continue;
            if (!does.test(b)) continue;                                                  // it had no way to: it rests no longer for that
            if (b.cooldown() > 0) rests.computeIfAbsent(who, k -> new HashMap<>()).put(i, now + b.cooldown());
            return Optional.of(b);
        }
        return Optional.empty();
    }

    public void gone(final UUID who) {
        rests.remove(who);
    }

    /** The files were read again: a place in one may be another behaviour's now. */
    public void clear() {
        rests.clear();
    }
}
