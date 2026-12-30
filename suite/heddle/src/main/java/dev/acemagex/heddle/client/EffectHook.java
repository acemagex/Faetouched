package dev.acemagex.heddle.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * What Heddle's Photon hook does (suite/heddle/docs/scenes-picking-and-effects.md): play a Photon effect file at a block, offset from the
 * block's centre, turned and scaled; or on an entity, offset from its eye. Implemented only by
 * {@code dev.acemagex.heddle.compat.photon.client.PhotonEffects}, loaded when Photon is present. Internal.
 */
public interface EffectHook {

    /** Whether Photon has this effect file. */
    boolean has(ResourceLocation fx);

    /** Plays at a block (the open block in front of a face), offset from its centre; false when it could not. */
    boolean playAt(ClientLevel level, BlockPos block, Vec3 offsetFromCentre, Quaternionf rotation, float scale, ResourceLocation fx);

    /** Plays on an entity, offset from its eye position; false when it could not. */
    boolean playOn(ClientLevel level, Entity entity, Vec3 offsetFromEye, Quaternionf rotation, float scale, ResourceLocation fx);

    // ---------- 0.11.0 (suite/heddle/docs/scenes-picking-and-effects.md): all unseen, behind the client switches ----------

    /**
     * Starts at a block as {@link #playAt} does and answers a handle to stop it (null when it could not); with {@code argb}
     * not 0 each particle emitter's start colour is set right after the start (the second trial's {@code start} way).
     */
    Object startAt(ClientLevel level, BlockPos block, Vec3 offsetFromCentre, Quaternionf rotation, float scale, ResourceLocation fx, int argb);

    /** Moves an effect started at a block to another place in the world (0.26.0). */
    void move(Object handle, Vec3 to);

    /** Lets an effect end by itself: nothing new, and what is there lives out its life (0.26.0). */
    void finish(Object handle);

    /** Starts on an entity as {@link #playOn} does; the same handle and colour. */
    Object startOn(ClientLevel level, Entity entity, Vec3 offsetFromEye, Quaternionf rotation, float scale, ResourceLocation fx, int argb);

    /** A beam built in code (the second trial's way), from {@code from} to {@code to}; a handle, or null when it could not. */
    Object beam(ClientLevel level, Vec3 from, Vec3 to, float width, int argb);

    /** Aims a beam again by its transform (each frame). */
    void aim(Object beam, Vec3 from, Vec3 to);

    /** What Photon does for spell files (0.28.0). */
    dev.acemagex.heddle.client.effect.SpellHook spells();

    /** Whether a handle's effect still plays. */
    boolean alive(Object handle);

    /** Ends a handle's effect. */
    void stop(Object handle);
}
