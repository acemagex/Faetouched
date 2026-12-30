package dev.acemagex.heddle.api.client;

import dev.acemagex.heddle.api.Beat;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

/**
 * What the client knows of a timed input of its player. Implemented by Heddle only. Client thread.
 *
 * <p>Since 0.7.0 (suite/heddle/docs/timed-input.md).
 */
public interface ClientTimedInput {

    /** Its handler's ID. */
    ResourceLocation kind();

    /** The owning activity's key (Knack: the knack's ID). */
    String ownerKey();

    Beat beat();

    /** A copy of the owner's data from its spec. */
    CompoundTag data();

    boolean paused();

    /**
     * The beat number plus the fraction towards the next, on the client's own clock for this run (which stands still
     * while the game is paused). The partial tick is accepted for {@link BeatCue}'s shape; the clock reads real time.
     */
    double phase(float partialTick);
}
