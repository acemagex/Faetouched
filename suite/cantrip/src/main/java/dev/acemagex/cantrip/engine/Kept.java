package dev.acemagex.cantrip.engine;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;

/**
 * What a battle keeps of one combatant when it leaves: its statuses, its wards and its break meter [contract 4]. Every time
 * is a number of ticks still to go (or gone by), never a moment, so what waits in an unloaded chunk waits there.
 *
 * @param wards how many it holds
 * @param meter its break meter, if there is anything in it: a fill, a break, or the pause after one
 */
public record Kept(Map<ResourceLocation, Status> statuses, int wards, Optional<Meter> meter) {

    public Kept {
        statuses = java.util.Collections.unmodifiableMap(new TreeMap<>(statuses));
    }

    /** One status: its stacks, oldest first, and the ticks to its next pulse (-1: it has none). */
    public record Status(List<Stack> stacks, int nextPulse) {
        public Status {
            stacks = List.copyOf(stacks);
        }
    }

    /** One application: the ticks it still has (empty: permanent), how long ago it was put on, and the record it was put on
     *  under. The record's IDs mean nothing outside the battle that gave them: taking up gives new ones. */
    public record Stack(OptionalInt left, int age, CastRecord record) { }

    /**
     * A break meter.
     *
     * @param step   the step its display last showed
     * @param idle   ticks since it was last filled
     * @param broken ticks its creature is still broken; 0 when it is not
     * @param pause  ticks in which it still does not fill after a break that is over
     * @param lockout the pause that will follow the break it is in
     * @param fired  the players whose break effect has fired on this break
     */
    public record Meter(int fill, int step, int idle, int broken, int pause, int lockout, Set<UUID> fired) {
        public Meter {
            fired = Set.copyOf(fired);
        }
    }
}
