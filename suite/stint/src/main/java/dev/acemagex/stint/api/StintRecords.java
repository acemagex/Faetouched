package dev.acemagex.stint.api;

import dev.acemagex.heddle.api.TargetIdentity;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

/** The world's records, read only, server thread only. Only Stint implements it. */
public interface StintRecords {

    Optional<RecordView> get(TargetIdentity identity);

    /** The record a blob's member or a position inside a zone belongs to. */
    Optional<RecordView> at(ResourceKey<Level> dimension, BlockPos pos);

    Optional<RecordView> of(Entity entity);

    List<RecordView> inChunk(ResourceKey<Level> dimension, ChunkPos chunk);

    /** The record whose identity's {@code asKey()} is this (how a step type's own Heddle activity or timed input, keyed by it, finds its record). */
    Optional<RecordView> byKey(String identityKey);

    /**
     * A loaded live session's state in memory, for a mechanic's own world side to read (Stint 0.9.0). To read only: a
     * change made through it is not a call Stint knows of, and it must not be kept. Empty when the target has no live
     * session open, its zone is not wholly loaded, or its state is not of this type.
     */
    <C> Optional<C> live(TargetIdentity target, Class<C> type);

    /** How many records the world holds. */
    int size();
}
