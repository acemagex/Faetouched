package dev.acemagex.stint.api.client;

import dev.acemagex.heddle.api.TargetIdentity;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/**
 * A record as a client holds it, from its summary (docs/architecture.md): replaced whole by each summary. Read
 * by accessor, never by a record pattern (a component may be added in a minor release).
 *
 * @param replayed whether a worker plays a recording there (0.27.0). A view that writes a word beside an act writes none then: words are for
 *     what a player does. It is false again with the first act of anybody else, in the same summary as what that act changed
 */
public record ClientRecord(TargetIdentity identity, ResourceLocation targetFile, boolean released, Optional<ResourceLocation> sequence,
                           List<ClientStep> steps, Map<String, Double> numbers, List<BlockPos> members, Set<UUID> holders,
                           boolean replayed) {

    public ClientRecord {
        steps = List.copyOf(steps);
        numbers = Map.copyOf(numbers);
        members = List.copyOf(members);
        holders = Set.copyOf(holders);
    }

    /** A record that nobody replays (as before 0.27.0). */
    public ClientRecord(final TargetIdentity identity, final ResourceLocation targetFile, final boolean released, final Optional<ResourceLocation> sequence,
                        final List<ClientStep> steps, final Map<String, Double> numbers, final List<BlockPos> members, final Set<UUID> holders) {
        this(identity, targetFile, released, sequence, steps, numbers, members, holders, false);
    }
}
