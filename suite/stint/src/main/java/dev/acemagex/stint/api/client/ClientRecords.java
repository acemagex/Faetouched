package dev.acemagex.stint.api.client;

import dev.acemagex.heddle.api.TargetIdentity;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;

/** The records this client holds, filled and emptied by the server's summaries and forgets. Client thread only; only Stint implements it. */
public interface ClientRecords {

    Optional<ClientRecord> get(TargetIdentity identity);

    /** The record a blob's member belongs to, or the zone whose box holds the position, in the client's level. */
    Optional<ClientRecord> at(BlockPos pos);

    Optional<ClientRecord> of(Entity entity);

    /** Told each record as it arrives or changes. */
    void onUpdate(Consumer<ClientRecord> listener);

    /** Told each record the client drops. */
    void onRemoved(Consumer<TargetIdentity> listener);
}
