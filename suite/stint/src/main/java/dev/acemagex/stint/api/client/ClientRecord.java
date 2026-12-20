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
 * A record as a client holds it, from its summary (docs/api-sketch-0.1.md, 8.1): replaced whole by each summary. Read
 * by accessor, never by a record pattern (a component may be added in a minor release).
 */
public record ClientRecord(TargetIdentity identity, ResourceLocation targetFile, boolean released, Optional<ResourceLocation> sequence,
                           List<ClientStep> steps, Map<String, Double> numbers, List<BlockPos> members, Set<UUID> holders) {

    public ClientRecord {
        steps = List.copyOf(steps);
        numbers = Map.copyOf(numbers);
        members = List.copyOf(members);
        holders = Set.copyOf(holders);
    }
}
