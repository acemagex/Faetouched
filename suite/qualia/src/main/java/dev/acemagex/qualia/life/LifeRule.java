package dev.acemagex.qualia.life;

import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.qualia.api.Combining;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.carry.CarryRule;
import dev.acemagex.qualia.carry.Through;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * One accepted breeding or spawn file (suite/qualia/docs/breeding.md and spawning.md): the entity types it is for, and what it
 * does. A breeding rule runs its entries, then its outcome, when a child of a matching type is born; a spawn rule runs
 * its outcome when a matching mob first spawns by one of its spawn types.
 *
 * @param id the file's ID ({@code <namespace>:<path>} under {@code qualia/breeding/} or {@code qualia/spawn/})
 * @param kind breeding or spawn
 * @param types entity type IDs
 * @param tags entity type tag IDs
 * @param spawnTypes spawn types as data writes them (spawn rules); empty for every covered type
 * @param playerWithin how far the nearest player is looked for (spawn rules), in blocks
 * @param entries breeding entries: {@code inherit} expanded, then {@code carry}, in order
 * @param outcome a Heddle outcome run after the entries, if any
 * @param readsPlayer whether the outcome may read a player (names {@code "player"}, or uses a type of another mod or a
 *        script), so a spawn with no matching rule that reads one never searches for a player
 */
public record LifeRule(ResourceLocation id, Kind kind, Set<ResourceLocation> types, Set<ResourceLocation> tags, Set<String> spawnTypes, int playerWithin,
        List<Entry> entries, Optional<Outcome> outcome, boolean readsPlayer) {

    /** The two kinds of file. */
    public enum Kind {
        BREEDING("breeding"), SPAWN("spawn");

        private final String folder;

        Kind(final String name) {
            this.folder = "qualia/" + name;
        }

        /** Where the files sit in a data pack: {@code data/<namespace>/qualia/breeding/} or {@code .../spawn/}. */
        public String folder() {
            return folder;
        }
    }

    public LifeRule {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(kind, "kind");
        types = Set.copyOf(types);
        tags = Set.copyOf(tags);
        spawnTypes = Set.copyOf(spawnTypes);
        entries = List.copyOf(entries);
        Objects.requireNonNull(outcome, "outcome");
    }

    /**
     * One quale written on the offspring (or another named entity) from the parents. Exactly one of {@code from} (with
     * its combine or pick), {@code value} and {@code number} is used. Every entity counts as amount 1.
     *
     * @param from subject names read ({@code parent_a}, {@code parent_b})
     * @param to subject names written ({@code offspring} by default)
     */
    public record Entry(Quale quale, List<String> from, Optional<Combining> combining, CarryRule.Pick pick, Optional<Through> through,
            OptionalInt value, Optional<Quantity> number, List<String> to) {
        public Entry {
            Objects.requireNonNull(quale, "quale");
            from = List.copyOf(from);
            to = List.copyOf(to);
            final int kinds = (from.isEmpty() ? 0 : 1) + (value.isPresent() ? 1 : 0) + (number.isPresent() ? 1 : 0);
            if (kinds != 1) throw new IllegalArgumentException("an entry has exactly one of from, value and number");
            if (!from.isEmpty() && pick == CarryRule.Pick.NONE && combining.isEmpty()) throw new IllegalArgumentException("an entry with from has a combine or a pick");
        }
    }
}
