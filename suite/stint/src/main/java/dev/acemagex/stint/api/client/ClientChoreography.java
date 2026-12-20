package dev.acemagex.stint.api.client;

import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

/**
 * A choreography started on a record this client holds (Stint 0.2.0): one start message, its start in the world's game
 * time, its length in ticks and the step's params. A client that arrives after the start plays from the moment
 * reached. Read by accessor.
 */
public record ClientChoreography(ClientRecord record, ResourceLocation id, long start, int ticks, CompoundTag params) {

    public ClientChoreography {
        Objects.requireNonNull(record, "record");
        Objects.requireNonNull(id, "id");
        params = Objects.requireNonNull(params, "params").copy();
    }

    @Override
    public CompoundTag params() {
        return params.copy();
    }
}
